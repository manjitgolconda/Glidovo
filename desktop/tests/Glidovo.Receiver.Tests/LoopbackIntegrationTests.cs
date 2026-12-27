using System.Buffers.Binary;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using Glidovo.Receiver.Core;
using Glidovo.Receiver.Network;
using Glidovo.Receiver.Protocol;
using Glidovo.Receiver.Security;
using Xunit;

namespace Glidovo.Receiver.Tests;

public class LoopbackIntegrationTests
{
    private sealed class FakePlatformInputController : IPlatformInputController
    {
        public int TotalDx, TotalDy, TotalWheel, HeldButtons;
        public byte[] LastKeyReport = new byte[8];
        public List<ushort> ConsumerUsages = [];
        public List<string> UnicodeTexts = [];
        public List<SystemActionCode> SystemActions = [];
        public int ReleaseAllCalls;

        public void MoveRelative(int dx, int dy, int wheelTicks, int panTicks)
        {
            Interlocked.Add(ref TotalDx, dx);
            Interlocked.Add(ref TotalDy, dy);
            Interlocked.Add(ref TotalWheel, wheelTicks);
        }

        public void SetMouseButtons(int buttonMask) => Volatile.Write(ref HeldButtons, buttonMask);
        public void ApplyHidKeyboardReport(ReadOnlySpan<byte> report8Bytes) => LastKeyReport = report8Bytes.ToArray();
        public void SendUnicodeText(string text) => UnicodeTexts.Add(text);
        public void SendConsumerUsage(ushort usage) => ConsumerUsages.Add(usage);
        public void ExecuteSystemAction(SystemActionCode action) => SystemActions.Add(action);
        public void ReleaseAllInputs()
        {
            Volatile.Write(ref HeldButtons, 0);
            Array.Clear(LastKeyReport);
            Interlocked.Increment(ref ReleaseAllCalls);
        }
    }

    [Fact]
    public async Task FullLoopback_QrPair_MouseUdp_Buttons_Keyboard_DisconnectFailsafe_And_TrustedReconnect()
    {
        var tmpFile = Path.Combine(Path.GetTempPath(), $"glidovo-trust-{Guid.NewGuid():N}.dat");
        var input = new FakePlatformInputController();
        var store = new TrustedDeviceStore(tmpFile, useDpapi: false);
        var pairing = new PairingManager();
        using var server = new HybridReceiverServer(input, store, pairing, (_, _, _) => true, _ => { });
        server.Start(port: 0, enableDiscovery: false); // ephemeral port

        var qrToken = pairing.GetQrAuthKeyIfValid()!;
        byte[]? issuedTrustKey;

        // ---- 1. First-time QR pairing + full input suite ----
        using (var tcp = new TcpClient())
        {
            await tcp.ConnectAsync(IPAddress.Loopback, server.Port);
            var stream = tcp.GetStream();

            using var clientEcdh = Glv2Crypto.CreateEphemeralKeyPair();
            var cpk = Glv2Crypto.ExportPublicKeySpki(clientEcdh);
            var cnonce = Glv2Crypto.RandomBytes(16);

            await SendJsonAsync(stream, new
            {
                t = "hello",
                v = 2,
                cid = "phone-test-01",
                cn = "Nothing Phone (2)",
                cpk = Convert.ToBase64String(cpk),
                cnonce = Convert.ToBase64String(cnonce),
                mode = "qr"
            });

            var helloOkBytes = await Glv2Codec.ReadTcpFrameAsync(stream, CancellationToken.None);
            using var helloOk = JsonDocument.Parse(helloOkBytes!);
            var spk = Convert.FromBase64String(helloOk.RootElement.GetProperty("spk").GetString()!);
            var snonce = Convert.FromBase64String(helloOk.RootElement.GetProperty("snonce").GetString()!);
            var sessBytes = Convert.FromBase64String(helloOk.RootElement.GetProperty("sess").GetString()!);
            var sessId = BinaryPrimitives.ReadUInt64BigEndian(sessBytes);

            var shared = Glv2Crypto.DeriveEcdhSharedSecret(clientEcdh, spk);
            var keys = Glv2Crypto.DeriveSessionKeys(shared, cnonce, snonce);
            var transcript = Glv2Crypto.ComputeTranscriptHash(cpk, spk, cnonce, snonce, sessBytes);
            var mac = Glv2Crypto.ComputeHmac(qrToken, transcript);
            var aad = Glv2Codec.EncodeTcpAad(sessBytes);

            await SendJsonAsync(stream, new { t = "auth", mac = Convert.ToBase64String(mac) });

            // Receive encrypted CAPABILITIES with issued trustKey
            var capsFrame = await Glv2Codec.ReadTcpFrameAsync(stream, CancellationToken.None);
            Assert.NotNull(capsFrame);
            var sNonce = Glv2Crypto.BuildTcpNonce(Glv2Crypto.DirServerToClient, 0);
            Assert.True(Glv2Crypto.TryAesGcmDecrypt(keys.TcpServerToClientKey, sNonce, capsFrame!.AsSpan(8), aad, out var capsPlain));
            Assert.True(Glv2Codec.TryDecodeInnerMessage(capsPlain, out var capsMsg));
            using var capsDoc = JsonDocument.Parse(capsMsg!.Payload);
            issuedTrustKey = Convert.FromBase64String(capsDoc.RootElement.GetProperty("trustKey").GetString()!);
            Assert.Equal(32, issuedTrustKey.Length);

            // Send UDP pointer motion packet
            using var udp = new UdpClient();
            var wire = Glv2Codec.EncodeUdpMotion(new Glv2UdpMotion(sessId, 1, 1000, 15, -7, 1, 0), keys.UdpSessionKey);
            await udp.SendAsync(wire, wire.Length, new IPEndPoint(IPAddress.Loopback, server.Port));

            // Send reliable TCP mouse button down (drag start)
            ulong cCounter = 0;
            await SendEncAsync(stream, keys.TcpClientToServerKey, aad, cCounter++, new Glv2Message(Glv2MessageType.MouseButton, 0, 1, [0x01]));
            // Send HID keyboard report (Ctrl+C)
            await SendEncAsync(stream, keys.TcpClientToServerKey, aad, cCounter++, new Glv2Message(Glv2MessageType.KeyReport, 0, 2, [0x01, 0, 0x06, 0, 0, 0, 0, 0]));
            // Send consumer Play/Pause
            await SendEncAsync(stream, keys.TcpClientToServerKey, aad, cCounter++, new Glv2Message(Glv2MessageType.ConsumerKey, 0, 3, [0x00, 0xCD]));
            // Send Unicode text
            await SendEncAsync(stream, keys.TcpClientToServerKey, aad, cCounter++, new Glv2Message(Glv2MessageType.UnicodeText, 0, 4, Encoding.UTF8.GetBytes("Glidovo")));
            // Heartbeat Ping -> Pong RTT check
            var pingPayload = new byte[8];
            BinaryPrimitives.WriteInt64BigEndian(pingPayload, 123456L);
            await SendEncAsync(stream, keys.TcpClientToServerKey, aad, cCounter++, new Glv2Message(Glv2MessageType.HeartbeatPing, 0, 5, pingPayload));

            var pongFrame = await Glv2Codec.ReadTcpFrameAsync(stream, CancellationToken.None);
            Assert.NotNull(pongFrame);
            Assert.True(Glv2Crypto.TryAesGcmDecrypt(keys.TcpServerToClientKey, Glv2Crypto.BuildTcpNonce(Glv2Crypto.DirServerToClient, 1), pongFrame!.AsSpan(8), aad, out var pongPlain));
            Assert.True(Glv2Codec.TryDecodeInnerMessage(pongPlain, out var pongMsg));
            Assert.Equal(Glv2MessageType.HeartbeatPong, pongMsg!.Type);

            Assert.Equal(15, input.TotalDx);
            Assert.Equal(-7, input.TotalDy);
            Assert.Equal(1, input.HeldButtons);
            Assert.Contains((ushort)0x00CD, input.ConsumerUsages);
            Assert.Contains("Glidovo", input.UnicodeTexts);

            // Disconnect gracefully -> held buttons/keys MUST be released!
            await SendEncAsync(stream, keys.TcpClientToServerKey, aad, cCounter, new Glv2Message(Glv2MessageType.Disconnect, 0, 6, []));
            await Task.Delay(150);
            Assert.Equal(0, input.HeldButtons);
            Assert.True(input.ReleaseAllCalls > 0);
        }

        // ---- 2. Trusted reconnect with stored trustKey (no approval prompt needed) ----
        using (var tcp2 = new TcpClient())
        {
            await tcp2.ConnectAsync(IPAddress.Loopback, server.Port);
            var stream = tcp2.GetStream();
            using var clientEcdh = Glv2Crypto.CreateEphemeralKeyPair();
            var cpk = Glv2Crypto.ExportPublicKeySpki(clientEcdh);
            var cnonce = Glv2Crypto.RandomBytes(16);

            await SendJsonAsync(stream, new
            {
                t = "hello",
                v = 2,
                cid = "phone-test-01",
                cn = "Nothing Phone (2)",
                cpk = Convert.ToBase64String(cpk),
                cnonce = Convert.ToBase64String(cnonce),
                mode = "trusted"
            });

            var helloOkBytes = await Glv2Codec.ReadTcpFrameAsync(stream, CancellationToken.None);
            using var helloOk = JsonDocument.Parse(helloOkBytes!);
            var spk = Convert.FromBase64String(helloOk.RootElement.GetProperty("spk").GetString()!);
            var snonce = Convert.FromBase64String(helloOk.RootElement.GetProperty("snonce").GetString()!);
            var sessBytes = Convert.FromBase64String(helloOk.RootElement.GetProperty("sess").GetString()!);

            var shared = Glv2Crypto.DeriveEcdhSharedSecret(clientEcdh, spk);
            var keys = Glv2Crypto.DeriveSessionKeys(shared, cnonce, snonce);
            var transcript = Glv2Crypto.ComputeTranscriptHash(cpk, spk, cnonce, snonce, sessBytes);
            var mac = Glv2Crypto.ComputeHmac(issuedTrustKey!, transcript);
            var aad = Glv2Codec.EncodeTcpAad(sessBytes);

            await SendJsonAsync(stream, new { t = "auth", mac = Convert.ToBase64String(mac) });
            var capsFrame = await Glv2Codec.ReadTcpFrameAsync(stream, CancellationToken.None);
            Assert.NotNull(capsFrame);
            Assert.True(Glv2Crypto.TryAesGcmDecrypt(keys.TcpServerToClientKey, Glv2Crypto.BuildTcpNonce(Glv2Crypto.DirServerToClient, 0), capsFrame!.AsSpan(8), aad, out _));
        }

        // Clean up
        try { File.Delete(tmpFile); } catch { }
    }

    private static async Task SendJsonAsync(NetworkStream stream, object obj)
    {
        var framed = Glv2Codec.EncodeTcpFrame(JsonSerializer.SerializeToUtf8Bytes(obj));
        await stream.WriteAsync(framed);
        await stream.FlushAsync();
    }

    private static async Task SendEncAsync(NetworkStream stream, byte[] key, byte[] aad, ulong counter, Glv2Message msg)
    {
        var nonce = Glv2Crypto.BuildTcpNonce(Glv2Crypto.DirClientToServer, counter);
        var sealedBytes = Glv2Crypto.AesGcmEncrypt(key, nonce, Glv2Codec.EncodeInnerMessage(msg), aad);
        var payload = new byte[8 + sealedBytes.Length];
        BinaryPrimitives.WriteUInt64BigEndian(payload.AsSpan(0, 8), counter);
        sealedBytes.CopyTo(payload, 8);
        var framed = Glv2Codec.EncodeTcpFrame(payload);
        await stream.WriteAsync(framed);
        await stream.FlushAsync();
    }
}

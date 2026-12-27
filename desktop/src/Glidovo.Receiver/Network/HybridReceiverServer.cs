using System.Buffers.Binary;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using Glidovo.Receiver.Core;
using Glidovo.Receiver.Protocol;
using Glidovo.Receiver.Security;

namespace Glidovo.Receiver.Network;

public sealed record ConnectionStatsSnapshot(
    bool IsRunning,
    bool IsConnected,
    string? ConnectedDeviceName,
    string? ConnectedDeviceId,
    string? ConnectedIp,
    long ConnectedDurationSeconds,
    long TcpMessagesReceived,
    long UdpPacketsReceived,
    long UdpDroppedOrStale);

/// <summary>
/// High-performance hybrid GLV2 desktop server:
/// - TCP (port 48720): ECDH P-256 + HKDF-SHA256 handshake, QR/PIN/Trusted auth, reliable buttons/keys/media/system.
/// - UDP (port 48720): AES-256-GCM encrypted high-frequency pointer motion with SequenceTracker.
/// - Dead-man watchdog: automatically calls ReleaseAllInputs() after 3000 ms silence or disconnect.
/// </summary>
public sealed class HybridReceiverServer : IDisposable
{
    public const int DefaultPort = 48720;
    public const int WatchdogTimeoutMs = 3_000;

    private readonly IPlatformInputController _input;
    private readonly TrustedDeviceStore _trustStore;
    private readonly PairingManager _pairing;
    private readonly Func<string, string, string, bool> _approvePairing;
    private readonly Action<string> _log;

    private TcpListener? _tcpListener;
    private UdpClient? _udpSocket;
    private MdnsDiscoveryAdvertiser? _discovery;
    private CancellationTokenSource? _cts;

    private readonly object _sessionLock = new();
    private ActiveSession? _session;
    private long _tcpMessagesReceived;

    public int Port { get; private set; } = DefaultPort;
    public bool IsRunning => _tcpListener != null;

    public event Action? StateChanged;

    private sealed class ActiveSession
    {
        public required TcpClient Client { get; init; }
        public required NetworkStream Stream { get; init; }
        public required string DeviceId { get; init; }
        public required string DeviceName { get; init; }
        public required string RemoteIp { get; init; }
        public required byte[] SessionIdBytes { get; init; }
        public required ulong SessionIdUlong { get; init; }
        public required byte[] TcpAad { get; init; }
        public required Glv2SessionKeys Keys { get; init; }
        public required DateTimeOffset ConnectedAt { get; init; }
        public readonly SequenceTracker UdpSeq = new();
        public readonly SemaphoreSlim SendLock = new(1, 1);
        public ulong RecvCounter;
        public ulong SendCounter;
        public long LastPacketTick = Environment.TickCount64;
    }

    public HybridReceiverServer(
        IPlatformInputController input,
        TrustedDeviceStore trustStore,
        PairingManager pairing,
        Func<string, string, string, bool> approvePairing,
        Action<string> log)
    {
        _input = input;
        _trustStore = trustStore;
        _pairing = pairing;
        _approvePairing = approvePairing;
        _log = log;
    }

    public void Start(int port = DefaultPort, bool enableDiscovery = true)
    {
        Stop();
        Port = port;
        _cts = new CancellationTokenSource();

        _tcpListener = new TcpListener(IPAddress.Any, port);
        _tcpListener.Start();
        Port = ((IPEndPoint)_tcpListener.LocalEndpoint).Port;

        _udpSocket = new UdpClient(new IPEndPoint(IPAddress.Any, Port));

        if (enableDiscovery)
        {
            _discovery = new MdnsDiscoveryAdvertiser(
                _trustStore.ServerId,
                NetworkInterfaceHelper.GetDisplayDeviceName(),
                Port,
                _log);
            _discovery.Start();
        }

        _log($"Receiver started on TCP/UDP :{Port}");
        _ = Task.Run(() => AcceptLoopAsync(_cts.Token));
        _ = Task.Run(() => UdpLoopAsync(_cts.Token));
        _ = Task.Run(() => WatchdogLoopAsync(_cts.Token));
        StateChanged?.Invoke();
    }

    public void Stop()
    {
        _cts?.Cancel();
        DisconnectActive("Receiver stopped");
        _discovery?.Dispose();
        _discovery = null;
        _tcpListener?.Stop();
        _tcpListener = null;
        _udpSocket?.Dispose();
        _udpSocket = null;
        StateChanged?.Invoke();
    }

    public void DisconnectActive(string reason = "Disconnected by user")
    {
        ActiveSession? s;
        lock (_sessionLock)
        {
            s = _session;
            _session = null;
        }
        if (s != null)
        {
            try { s.Client.Close(); } catch { /* ignore */ }
            _input.ReleaseAllInputs();
            _log($"Session closed ({s.DeviceName}): {reason}");
            StateChanged?.Invoke();
        }
        else
        {
            _input.ReleaseAllInputs();
        }
    }

    public void RevokeAndDisconnect(string deviceId)
    {
        _trustStore.Revoke(deviceId);
        ActiveSession? current;
        lock (_sessionLock) current = _session;
        if (current?.DeviceId == deviceId)
        {
            DisconnectActive("Device authorization revoked");
        }
        StateChanged?.Invoke();
    }

    public ConnectionStatsSnapshot GetStats()
    {
        ActiveSession? s;
        lock (_sessionLock) s = _session;
        return new ConnectionStatsSnapshot(
            IsRunning: IsRunning,
            IsConnected: s != null,
            ConnectedDeviceName: s?.DeviceName,
            ConnectedDeviceId: s?.DeviceId,
            ConnectedIp: s?.RemoteIp,
            ConnectedDurationSeconds: s == null ? 0 : (long)(DateTimeOffset.UtcNow - s.ConnectedAt).TotalSeconds,
            TcpMessagesReceived: Interlocked.Read(ref _tcpMessagesReceived),
            UdpPacketsReceived: s?.UdpSeq.ReceivedCount ?? 0,
            UdpDroppedOrStale: s?.UdpSeq.DroppedOrStaleCount ?? 0);
    }

    private async Task AcceptLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested && _tcpListener != null)
        {
            try
            {
                var client = await _tcpListener.AcceptTcpClientAsync(ct).ConfigureAwait(false);
                client.NoDelay = true;
                _ = Task.Run(() => HandleClientAsync(client, ct), ct);
            }
            catch (OperationCanceledException) { break; }
            catch (ObjectDisposedException) { break; }
            catch (Exception ex)
            {
                _log($"Accept error: {ex.Message}");
            }
        }
    }

    private async Task HandleClientAsync(TcpClient client, CancellationToken ct)
    {
        var remoteIp = (client.Client.RemoteEndPoint as IPEndPoint)?.Address.ToString() ?? "unknown";
        ActiveSession? session = null;
        try
        {
            using var _ = client;
            await using var stream = client.GetStream();

            // 1. Read ClientHello
            var helloBytes = await Glv2Codec.ReadTcpFrameAsync(stream, ct).ConfigureAwait(false);
            if (helloBytes == null) return;
            using var helloDoc = JsonDocument.Parse(helloBytes);
            var h = helloDoc.RootElement;
            if (h.GetProperty("t").GetString() != "hello" || h.GetProperty("v").GetInt32() != Glv2Codec.ProtocolVersion)
            {
                await SendPlainJsonAsync(stream, new { t = "err", code = "proto", msg = "Unsupported protocol version" }, ct).ConfigureAwait(false);
                return;
            }

            var clientId = h.GetProperty("cid").GetString() ?? "";
            var clientName = h.GetProperty("cn").GetString() ?? "Android Phone";
            var clientPubBytes = Convert.FromBase64String(h.GetProperty("cpk").GetString() ?? "");
            var clientNonce = Convert.FromBase64String(h.GetProperty("cnonce").GetString() ?? "");
            var mode = h.GetProperty("mode").GetString() ?? "";

            if (mode is "qr" or "pin" && _pairing.IsLockedOut(out var lockoutSec))
            {
                await SendPlainJsonAsync(stream, new { t = "err", code = "locked", msg = $"Too many failed attempts. Retry in {lockoutSec}s." }, ct).ConfigureAwait(false);
                return;
            }

            if (clientNonce.Length != 16 || clientPubBytes.Length < 32 || string.IsNullOrWhiteSpace(clientId))
            {
                await SendPlainJsonAsync(stream, new { t = "err", code = "bad_hello", msg = "Invalid handshake fields" }, ct).ConfigureAwait(false);
                return;
            }

            // Determine authKey before sending ServerHello
            byte[]? authKey = mode switch
            {
                "qr" => _pairing.GetQrAuthKeyIfValid(),
                "pin" => _pairing.DerivePinAuthKey(),
                "trusted" => _trustStore.GetTrustKey(clientId),
                _ => null
            };
            if (authKey == null)
            {
                var errCode = mode == "trusted" ? "untrusted" : "expired";
                var errMsg = mode == "trusted" ? "Device is not paired or was revoked" : "Pairing token expired — refresh QR/PIN";
                await SendPlainJsonAsync(stream, new { t = "err", code = errCode, msg = errMsg }, ct).ConfigureAwait(false);
                return;
            }

            // 2. Generate ephemeral ECDH P-256 & send ServerHello
            using var serverEcdh = Glv2Crypto.CreateEphemeralKeyPair();
            var serverPubBytes = Glv2Crypto.ExportPublicKeySpki(serverEcdh);
            var serverNonce = Glv2Crypto.RandomBytes(16);
            var sessionIdBytes = Glv2Crypto.RandomBytes(8);
            var sessionIdUlong = BinaryPrimitives.ReadUInt64BigEndian(sessionIdBytes);

            byte[] sharedSecret;
            try
            {
                sharedSecret = Glv2Crypto.DeriveEcdhSharedSecret(serverEcdh, clientPubBytes);
            }
            catch
            {
                await SendPlainJsonAsync(stream, new { t = "err", code = "bad_key", msg = "Invalid ECDH public key" }, ct).ConfigureAwait(false);
                return;
            }

            var keys = Glv2Crypto.DeriveSessionKeys(sharedSecret, clientNonce, serverNonce);
            var transcript = Glv2Crypto.ComputeTranscriptHash(clientPubBytes, serverPubBytes, clientNonce, serverNonce, sessionIdBytes);

            await SendPlainJsonAsync(stream, new
            {
                t = "hello_ok",
                v = 2,
                sid = _trustStore.ServerId,
                sn = NetworkInterfaceHelper.GetDisplayDeviceName(),
                os = NetworkInterfaceHelper.GetOsLabel(),
                ver = Program.AppVersion,
                spk = Convert.ToBase64String(serverPubBytes),
                snonce = Convert.ToBase64String(serverNonce),
                salt = Convert.ToBase64String(_pairing.CurrentPinSalt),
                sess = Convert.ToBase64String(sessionIdBytes),
                caps = Glv2Codec.CapabilitiesString
            }, ct).ConfigureAwait(false);

            // 3. Read ClientAuth and verify HMAC-SHA256
            var authBytes = await Glv2Codec.ReadTcpFrameAsync(stream, ct).ConfigureAwait(false);
            if (authBytes == null) return;
            using var authDoc = JsonDocument.Parse(authBytes);
            var macStr = authDoc.RootElement.GetProperty("mac").GetString() ?? "";
            var clientMac = Convert.FromBase64String(macStr);
            var expectedMac = Glv2Crypto.ComputeHmac(authKey, transcript);

            if (!Glv2Crypto.FixedTimeEquals(clientMac, expectedMac))
            {
                if (mode is "qr" or "pin") _pairing.RecordFailure();
                _log($"Authentication failed from {remoteIp} ({clientName}, mode={mode})");
                await SendPlainJsonAsync(stream, new { t = "err", code = "auth_fail", msg = "Authentication failed" }, ct).ConfigureAwait(false);
                return;
            }

            string? newTrustKeyB64 = null;
            if (mode is "qr" or "pin")
            {
                if (!_approvePairing(clientId, clientName, remoteIp))
                {
                    await SendPlainJsonAsync(stream, new { t = "err", code = "denied", msg = "Pairing declined on desktop" }, ct).ConfigureAwait(false);
                    return;
                }
                var newTrustKey = Glv2Crypto.RandomBytes(32);
                _trustStore.SaveDevice(clientId, clientName, newTrustKey);
                newTrustKeyB64 = Convert.ToBase64String(newTrustKey);
                _pairing.RecordSuccess();
            }
            else
            {
                _trustStore.TouchLastSeen(clientId);
            }

            session = new ActiveSession
            {
                Client = client,
                Stream = stream,
                DeviceId = clientId,
                DeviceName = clientName,
                RemoteIp = remoteIp,
                SessionIdBytes = sessionIdBytes,
                SessionIdUlong = sessionIdUlong,
                TcpAad = Glv2Codec.EncodeTcpAad(sessionIdBytes),
                Keys = keys,
                ConnectedAt = DateTimeOffset.UtcNow
            };

            // Replace any previous active session cleanly (releases held inputs)
            DisconnectActive("Replaced by new connection");
            lock (_sessionLock) _session = session;
            _log($"Connected: {clientName} ({remoteIp}) via {mode}");
            StateChanged?.Invoke();

            // 4. Send initial encrypted CAPABILITIES frame (carrying new trustKey if freshly paired)
            var capsJson = JsonSerializer.Serialize(new
            {
                trustKey = newTrustKeyB64,
                udpPort = Port,
                caps = Glv2Codec.CapabilitiesString,
                ver = Program.AppVersion,
                sid = _trustStore.ServerId,
                sn = NetworkInterfaceHelper.GetDisplayDeviceName()
            });
            await SendEncryptedTcpAsync(session, new Glv2Message(Glv2MessageType.Capabilities, 0, 0, Encoding.UTF8.GetBytes(capsJson)), ct).ConfigureAwait(false);

            // 5. Encrypted message loop
            while (!ct.IsCancellationRequested)
            {
                var frame = await Glv2Codec.ReadTcpFrameAsync(stream, ct).ConfigureAwait(false);
                if (frame == null || frame.Length < 8 + Glv2Crypto.TagBytes) break;

                var counter = BinaryPrimitives.ReadUInt64BigEndian(frame.AsSpan(0, 8));
                if (counter != session.RecvCounter) break; // Strict monotonic anti-replay
                session.RecvCounter++;

                var nonce = Glv2Crypto.BuildTcpNonce(Glv2Crypto.DirClientToServer, counter);
                if (!Glv2Crypto.TryAesGcmDecrypt(session.Keys.TcpClientToServerKey, nonce, frame.AsSpan(8), session.TcpAad, out var innerPlain))
                    break;
                if (!Glv2Codec.TryDecodeInnerMessage(innerPlain, out var msg) || msg == null)
                    break;

                Interlocked.Exchange(ref session.LastPacketTick, Environment.TickCount64);
                Interlocked.Increment(ref _tcpMessagesReceived);

                if (msg.Type == Glv2MessageType.Disconnect) break;
                await DispatchTcpAsync(session, msg, ct).ConfigureAwait(false);
            }
        }
        catch (OperationCanceledException) { }
        catch (Exception ex)
        {
            _log($"Client error ({remoteIp}): {ex.Message}");
        }
        finally
        {
            if (session != null)
            {
                bool wasActive;
                lock (_sessionLock)
                {
                    wasActive = ReferenceEquals(_session, session);
                    if (wasActive) _session = null;
                }
                if (wasActive)
                {
                    _input.ReleaseAllInputs();
                    _log($"Disconnected: {session.DeviceName}");
                    StateChanged?.Invoke();
                }
            }
        }
    }

    private async Task DispatchTcpAsync(ActiveSession s, Glv2Message msg, CancellationToken ct)
    {
        switch (msg.Type)
        {
            case Glv2MessageType.MouseMove when msg.Payload.Length >= 8:
                var dx = BinaryPrimitives.ReadInt16BigEndian(msg.Payload.AsSpan(0, 2));
                var dy = BinaryPrimitives.ReadInt16BigEndian(msg.Payload.AsSpan(2, 2));
                var wh = BinaryPrimitives.ReadInt16BigEndian(msg.Payload.AsSpan(4, 2));
                var pn = BinaryPrimitives.ReadInt16BigEndian(msg.Payload.AsSpan(6, 2));
                _input.MoveRelative(dx, dy, wh, pn);
                break;

            case Glv2MessageType.MouseButton when msg.Payload.Length >= 1:
                _input.SetMouseButtons(msg.Payload[0] & 0x1F);
                break;

            case Glv2MessageType.KeyReport when msg.Payload.Length >= 8:
                _input.ApplyHidKeyboardReport(msg.Payload.AsSpan(0, 8));
                break;

            case Glv2MessageType.ConsumerKey when msg.Payload.Length >= 2:
                var usage = BinaryPrimitives.ReadUInt16BigEndian(msg.Payload.AsSpan(0, 2));
                _input.SendConsumerUsage(usage);
                break;

            case Glv2MessageType.UnicodeText when msg.Payload.Length is > 0 and <= 4096:
                _input.SendUnicodeText(Encoding.UTF8.GetString(msg.Payload));
                break;

            case Glv2MessageType.SystemAction when msg.Payload.Length >= 1 && Enum.IsDefined(typeof(SystemActionCode), msg.Payload[0]):
                _input.ExecuteSystemAction((SystemActionCode)msg.Payload[0]);
                break;

            case Glv2MessageType.HeartbeatPing when msg.Payload.Length >= 8:
                var pongPayload = new byte[16];
                msg.Payload.AsSpan(0, 8).CopyTo(pongPayload.AsSpan(0, 8));
                BinaryPrimitives.WriteUInt32BigEndian(pongPayload.AsSpan(8, 4), (uint)Math.Min(s.UdpSeq.ReceivedCount, uint.MaxValue));
                BinaryPrimitives.WriteUInt32BigEndian(pongPayload.AsSpan(12, 4), (uint)Math.Min(s.UdpSeq.DroppedOrStaleCount, uint.MaxValue));
                await SendEncryptedTcpAsync(s, new Glv2Message(Glv2MessageType.HeartbeatPong, 0, msg.Sequence, pongPayload), ct).ConfigureAwait(false);
                break;

            case Glv2MessageType.ReleaseAll:
                _input.ReleaseAllInputs();
                break;
        }
    }

    private async Task UdpLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested && _udpSocket != null)
        {
            try
            {
                var result = await _udpSocket.ReceiveAsync(ct).ConfigureAwait(false);
                ActiveSession? s;
                lock (_sessionLock) s = _session;
                if (s == null) continue;

                if (!Glv2Codec.TryDecodeUdpHeader(result.Buffer, out var sessId, out _)) continue;
                if (sessId != s.SessionIdUlong) continue;
                if (!Glv2Codec.TryDecryptUdpMotion(result.Buffer, s.Keys.UdpSessionKey, out var motion) || motion == null) continue;
                if (!s.UdpSeq.AcceptMotion(motion.Sequence)) continue;

                Interlocked.Exchange(ref s.LastPacketTick, Environment.TickCount64);
                _input.MoveRelative(motion.Dx, motion.Dy, motion.Wheel, motion.Pan);
            }
            catch (OperationCanceledException) { break; }
            catch (ObjectDisposedException) { break; }
            catch { /* drop malformed datagrams silently */ }
        }
    }

    private async Task WatchdogLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            try { await Task.Delay(500, ct).ConfigureAwait(false); }
            catch (OperationCanceledException) { break; }

            ActiveSession? s;
            lock (_sessionLock) s = _session;
            if (s != null && Environment.TickCount64 - Interlocked.Read(ref s.LastPacketTick) > WatchdogTimeoutMs)
            {
                DisconnectActive("Heartbeat timeout — all inputs released");
            }
        }
    }

    private static async Task SendPlainJsonAsync(NetworkStream stream, object payload, CancellationToken ct)
    {
        var body = JsonSerializer.SerializeToUtf8Bytes(payload);
        var framed = Glv2Codec.EncodeTcpFrame(body);
        await stream.WriteAsync(framed, ct).ConfigureAwait(false);
        await stream.FlushAsync(ct).ConfigureAwait(false);
    }

    private static async Task SendEncryptedTcpAsync(ActiveSession s, Glv2Message msg, CancellationToken ct)
    {
        await s.SendLock.WaitAsync(ct).ConfigureAwait(false);
        try
        {
            var counter = s.SendCounter++;
            var nonce = Glv2Crypto.BuildTcpNonce(Glv2Crypto.DirServerToClient, counter);
            var inner = Glv2Codec.EncodeInnerMessage(msg);
            var sealedBytes = Glv2Crypto.AesGcmEncrypt(s.Keys.TcpServerToClientKey, nonce, inner, s.TcpAad);
            var payload = new byte[8 + sealedBytes.Length];
            BinaryPrimitives.WriteUInt64BigEndian(payload.AsSpan(0, 8), counter);
            sealedBytes.CopyTo(payload, 8);
            var framed = Glv2Codec.EncodeTcpFrame(payload);
            await s.Stream.WriteAsync(framed, ct).ConfigureAwait(false);
            await s.Stream.FlushAsync(ct).ConfigureAwait(false);
        }
        finally
        {
            s.SendLock.Release();
        }
    }

    public void Dispose() => Stop();
}

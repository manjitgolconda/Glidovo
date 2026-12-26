using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using AirLinkReceiver.Input;
using AirLinkReceiver.Protocol;

namespace AirLinkReceiver.Network;

/// <summary>
/// Local-network UDP receiver requiring pre-shared AES-256-GCM session key and explicit approval.
/// Never executes shell commands. Automatically releases all held inputs after 1500 ms silence.
/// </summary>
public sealed class UdpReceiverServer : IDisposable
{
    public const int DefaultPort = 48720;
    private const int HeartbeatTimeoutMs = 1500;

    private readonly Win32SendInput _input = new();
    private readonly SequenceTracker _seq = new();
    private readonly Func<IPEndPoint, bool> _approveDevice;
    private readonly Action<string> _onStatus;

    private UdpClient? _udp;
    private AesGcmCipher? _cipher;
    private CancellationTokenSource? _cts;
    private IPEndPoint? _approvedPeer;
    private long _lastPacketTick;

    public bool IsRunning => _udp != null;

    public UdpReceiverServer(Func<IPEndPoint, bool> approveDevice, Action<string> onStatus)
    {
        _approveDevice = approveDevice;
        _onStatus = onStatus;
    }

    public void Start(byte[] sessionKey, int port = DefaultPort)
    {
        Stop();
        _cipher = new AesGcmCipher(sessionKey);
        _udp = new UdpClient(new IPEndPoint(IPAddress.Any, port));
        _cts = new CancellationTokenSource();
        _onStatus($"Listening on UDP :{port} (awaiting approved peer)");
        _ = Task.Run(() => ReceiveLoopAsync(_cts.Token));
        _ = Task.Run(() => WatchdogLoopAsync(_cts.Token));
    }

    public void DisconnectPeer()
    {
        _approvedPeer = null;
        _seq.Reset();
        _input.ReleaseAllInputs();
        _onStatus("Peer disconnected; all inputs released.");
    }

    public void Stop()
    {
        _cts?.Cancel();
        _approvedPeer = null;
        _input.ReleaseAllInputs();
        _seq.Reset();
        _udp?.Dispose();
        _udp = null;
        _cipher?.Dispose();
        _cipher = null;
        _onStatus("Stopped");
    }

    private async Task ReceiveLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested && _udp != null && _cipher != null)
        {
            try
            {
                var result = await _udp.ReceiveAsync(ct);
                if (_approvedPeer == null)
                {
                    if (!_approveDevice(result.RemoteEndPoint)) continue;
                    _approvedPeer = result.RemoteEndPoint;
                    _onStatus($"Approved & connected: {_approvedPeer.Address}");
                }
                else if (!_approvedPeer.Address.Equals(result.RemoteEndPoint.Address))
                {
                    continue; // Ignore unapproved senders
                }

                byte[] plain;
                try { plain = _cipher.Decrypt(result.Buffer); }
                catch (CryptographicException) { continue; } // Drop unauthenticated/tampered datagrams

                if (!AirLinkPacketCodec.TryDecode(plain, out var pkt) || pkt == null) continue;
                Interlocked.Exchange(ref _lastPacketTick, Environment.TickCount64);
                Dispatch(pkt);
            }
            catch (OperationCanceledException) { break; }
            catch (Exception ex) { _onStatus($"Receiver error: {ex.Message}"); }
        }
    }

    private async Task WatchdogLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            await Task.Delay(250, ct);
            if (_approvedPeer != null && Environment.TickCount64 - Interlocked.Read(ref _lastPacketTick) > HeartbeatTimeoutMs)
            {
                _onStatus("Connection timed out; releasing all inputs.");
                DisconnectPeer();
            }
        }
    }

    private void Dispatch(AirLinkPacket pkt)
    {
        switch (pkt.Type)
        {
            case WifiPacketType.MouseMove when pkt.Payload.Length >= 4 && _seq.AcceptMotion(pkt.Sequence):
                _input.MoveRelative((sbyte)pkt.Payload[0], (sbyte)pkt.Payload[1], (sbyte)pkt.Payload[2], (sbyte)pkt.Payload[3]);
                break;
            case WifiPacketType.MouseButton when pkt.Payload.Length >= 1 && _seq.AcceptReliable(pkt.Sequence):
                _input.SetMouseButtons(pkt.Payload[0] & 0x1F);
                break;
            case WifiPacketType.ReleaseAll:
                _input.ReleaseAllInputs();
                break;
        }
    }

    public void Dispose() => Stop();
}

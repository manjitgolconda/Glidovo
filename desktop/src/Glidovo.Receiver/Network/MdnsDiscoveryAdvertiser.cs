using System.Buffers.Binary;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using Glidovo.Receiver.Core;

namespace Glidovo.Receiver.Network;

/// <summary>
/// Dual discovery responder:
/// 1. mDNS/DNS-SD multicast responder for `_glidovo._tcp.local.` (224.0.0.251:5353).
/// 2. Hotspot-friendly UDP discovery responder on port 48721 (`GLV2_DISCOVER` -> JSON metadata).
/// Never scans arbitrary networks or exposes secrets.
/// </summary>
public sealed class MdnsDiscoveryAdvertiser : IDisposable
{
    public const int DiscoveryUdpPort = 48721;
    public const string ServiceType = "_glidovo._tcp.local.";
    private const string MdnsGroup = "224.0.0.251";
    private const int MdnsPort = 5353;
    private static readonly byte[] ProbeMagic = "GLV2_DISCOVER"u8.ToArray();

    private readonly string _serverId;
    private readonly string _deviceName;
    private readonly int _tcpPort;
    private readonly Action<string> _log;

    private UdpClient? _beaconUdp;
    private UdpClient? _mdnsUdp;
    private CancellationTokenSource? _cts;

    public MdnsDiscoveryAdvertiser(string serverId, string deviceName, int tcpPort, Action<string> log)
    {
        _serverId = serverId;
        _deviceName = deviceName;
        _tcpPort = tcpPort;
        _log = log;
    }

    public void Start()
    {
        Stop();
        _cts = new CancellationTokenSource();

        // 1. Hotspot UDP discovery responder (port 48721)
        try
        {
            _beaconUdp = new UdpClient(new IPEndPoint(IPAddress.Any, DiscoveryUdpPort));
            _beaconUdp.EnableBroadcast = true;
            _ = Task.Run(() => RunBeaconLoopAsync(_cts.Token));
        }
        catch (Exception ex)
        {
            _log($"UDP discovery port {DiscoveryUdpPort} unavailable: {ex.Message}");
        }

        // 2. Best-effort mDNS responder (224.0.0.251:5353)
        try
        {
            var udp = new UdpClient();
            udp.Client.SetSocketOption(SocketOptionLevel.Socket, SocketOptionName.ReuseAddress, true);
            udp.Client.Bind(new IPEndPoint(IPAddress.Any, MdnsPort));
            udp.JoinMulticastGroup(IPAddress.Parse(MdnsGroup));
            _mdnsUdp = udp;
            _ = Task.Run(() => RunMdnsLoopAsync(_cts.Token));
            _ = Task.Run(() => SendMdnsAnnouncementAsync(_cts.Token));
        }
        catch (Exception ex)
        {
            _log($"mDNS unavailable (UDP discovery still active): {ex.Message}");
        }
    }

    public void Stop()
    {
        _cts?.Cancel();
        _beaconUdp?.Dispose();
        _beaconUdp = null;
        _mdnsUdp?.Dispose();
        _mdnsUdp = null;
    }

    private async Task RunBeaconLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested && _beaconUdp != null)
        {
            try
            {
                var req = await _beaconUdp.ReceiveAsync(ct).ConfigureAwait(false);
                if (!req.Buffer.AsSpan().StartsWith(ProbeMagic)) continue;
                var json = JsonSerializer.Serialize(new
                {
                    v = 2,
                    id = _serverId,
                    n = _deviceName,
                    os = NetworkInterfaceHelper.GetOsLabel(),
                    ver = Program.AppVersion,
                    p = _tcpPort,
                    caps = Protocol.Glv2Codec.CapabilitiesString
                });
                var bytes = Encoding.UTF8.GetBytes(json);
                await _beaconUdp.SendAsync(bytes, bytes.Length, req.RemoteEndPoint).ConfigureAwait(false);
            }
            catch (OperationCanceledException) { break; }
            catch { /* ignore transient UDP errors */ }
        }
    }

    private async Task RunMdnsLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested && _mdnsUdp != null)
        {
            try
            {
                var req = await _mdnsUdp.ReceiveAsync(ct).ConfigureAwait(false);
                if (req.Buffer.Length < 12) continue;
                var txt = Encoding.ASCII.GetString(req.Buffer);
                if (txt.Contains("_glidovo", StringComparison.OrdinalIgnoreCase))
                {
                    await SendMdnsResponseAsync().ConfigureAwait(false);
                }
            }
            catch (OperationCanceledException) { break; }
            catch { /* ignore malformed multicast packets */ }
        }
    }

    private async Task SendMdnsAnnouncementAsync(CancellationToken ct)
    {
        for (var i = 0; i < 3 && !ct.IsCancellationRequested; i++)
        {
            await SendMdnsResponseAsync().ConfigureAwait(false);
            await Task.Delay(1500, ct).ConfigureAwait(false);
        }
    }

    private async Task SendMdnsResponseAsync()
    {
        var udp = _mdnsUdp;
        if (udp == null) return;
        var ips = NetworkInterfaceHelper.GetLocalIPv4Addresses();
        if (ips.Count == 0) return;

        try
        {
            var packet = BuildMdnsPacket(ips[0]);
            var ep = new IPEndPoint(IPAddress.Parse(MdnsGroup), MdnsPort);
            await udp.SendAsync(packet, packet.Length, ep).ConfigureAwait(false);
        }
        catch { /* ignore */ }
    }

    private byte[] BuildMdnsPacket(IPAddress ip)
    {
        using var ms = new MemoryStream();
        // Header: ID=0, Flags=0x8400 (Response + Authoritative), QDCOUNT=0, ANCOUNT=4
        byte[] header = [0, 0, 0x84, 0x00, 0, 0, 0, 4, 0, 0, 0, 0];
        ms.Write(header);

        var safeInstance = SanitizeLabel(_deviceName);
        var serviceName = "_glidovo._tcp.local";
        var instanceName = $"{safeInstance}.{serviceName}";
        var hostName = $"{safeInstance}.local";

        // 1. PTR: _glidovo._tcp.local -> <instance>._glidovo._tcp.local
        WriteRecord(ms, serviceName, 12, 0x0001, 120, EncodeDnsName(instanceName));

        // 2. SRV: <instance> -> port, hostName
        var srvData = new MemoryStream();
        srvData.Write([0, 0, 0, 0]); // priority, weight
        Span<byte> portBytes = stackalloc byte[2];
        BinaryPrimitives.WriteUInt16BigEndian(portBytes, (ushort)_tcpPort);
        srvData.Write(portBytes);
        srvData.Write(EncodeDnsName(hostName));
        WriteRecord(ms, instanceName, 33, 0x8001, 120, srvData.ToArray());

        // 3. TXT: metadata
        var txtPairs = new[]
        {
            $"name={_deviceName}",
            $"ver={Program.AppVersion}",
            "proto=2",
            $"os={NetworkInterfaceHelper.GetOsLabel()}",
            $"caps={Protocol.Glv2Codec.CapabilitiesString}",
            $"id={_serverId}"
        };
        var txtData = new MemoryStream();
        foreach (var pair in txtPairs)
        {
            var b = Encoding.UTF8.GetBytes(pair);
            txtData.WriteByte((byte)Math.Min(b.Length, 255));
            txtData.Write(b, 0, Math.Min(b.Length, 255));
        }
        WriteRecord(ms, instanceName, 16, 0x8001, 120, txtData.ToArray());

        // 4. A record: hostName -> IPv4
        WriteRecord(ms, hostName, 1, 0x8001, 120, ip.GetAddressBytes());
        return ms.ToArray();
    }

    private static void WriteRecord(MemoryStream ms, string name, ushort type, ushort cls, uint ttl, byte[] rdata)
    {
        ms.Write(EncodeDnsName(name));
        Span<byte> meta = stackalloc byte[10];
        BinaryPrimitives.WriteUInt16BigEndian(meta[..2], type);
        BinaryPrimitives.WriteUInt16BigEndian(meta.Slice(2, 2), cls);
        BinaryPrimitives.WriteUInt32BigEndian(meta.Slice(4, 4), ttl);
        BinaryPrimitives.WriteUInt16BigEndian(meta.Slice(8, 2), (ushort)rdata.Length);
        ms.Write(meta);
        ms.Write(rdata);
    }

    private static byte[] EncodeDnsName(string fqdn)
    {
        using var ms = new MemoryStream();
        foreach (var label in fqdn.TrimEnd('.').Split('.'))
        {
            var b = Encoding.UTF8.GetBytes(label);
            if (b.Length == 0) continue;
            ms.WriteByte((byte)Math.Min(b.Length, 63));
            ms.Write(b, 0, Math.Min(b.Length, 63));
        }
        ms.WriteByte(0);
        return ms.ToArray();
    }

    private static string SanitizeLabel(string s)
    {
        var chars = s.Where(c => char.IsLetterOrDigit(c) || c == '-').ToArray();
        return chars.Length > 0 ? new string(chars) : "GlidovoPC";
    }

    public void Dispose() => Stop();
}

using System.Buffers.Binary;

namespace AirLinkReceiver.Protocol;

public enum WifiPacketType : byte
{
    MouseMove = 1,
    MouseButton = 2,
    KeyEvent = 3,
    ConsumerKey = 4,
    Heartbeat = 5,
    ReleaseAll = 6,
    Ack = 7
}

public sealed record AirLinkPacket(
    WifiPacketType Type,
    int Sequence,
    long TimestampUs,
    byte[] Payload,
    byte Flags = 0);

/// <summary>
/// Wire codec matching Android `WifiPacketCodec` byte-for-byte.
/// Format (big-endian): [AL01:4][version:1][type:1][flags:1][reserved:1][seq:4][tsUs:8][payload:N]
/// </summary>
public static class AirLinkPacketCodec
{
    public const int HeaderSize = 20;
    public const int MaxPayloadSize = 256;
    private const byte Version = 1;

    public static bool TryDecode(ReadOnlySpan<byte> data, out AirLinkPacket? packet)
    {
        packet = null;
        if (data.Length < HeaderSize || data.Length > HeaderSize + MaxPayloadSize) return false;
        if (data[0] != (byte)'A' || data[1] != (byte)'L' || data[2] != (byte)'0' || data[3] != (byte)'1') return false;
        if (data[4] != Version) return false;
        if (!Enum.IsDefined(typeof(WifiPacketType), data[5])) return false;

        var type = (WifiPacketType)data[5];
        var flags = data[6];
        var seq = BinaryPrimitives.ReadInt32BigEndian(data.Slice(8, 4));
        var ts = BinaryPrimitives.ReadInt64BigEndian(data.Slice(12, 8));
        var payload = data.Slice(HeaderSize).ToArray();
        packet = new AirLinkPacket(type, seq, ts, payload, flags);
        return true;
    }

    public static byte[] Encode(AirLinkPacket packet)
    {
        var outBuf = new byte[HeaderSize + packet.Payload.Length];
        outBuf[0] = (byte)'A';
        outBuf[1] = (byte)'L';
        outBuf[2] = (byte)'0';
        outBuf[3] = (byte)'1';
        outBuf[4] = Version;
        outBuf[5] = (byte)packet.Type;
        outBuf[6] = packet.Flags;
        outBuf[7] = 0;
        BinaryPrimitives.WriteInt32BigEndian(outBuf.AsSpan(8, 4), packet.Sequence);
        BinaryPrimitives.WriteInt64BigEndian(outBuf.AsSpan(12, 8), packet.TimestampUs);
        packet.Payload.CopyTo(outBuf.AsSpan(HeaderSize));
        return outBuf;
    }
}

public sealed class SequenceTracker(int reliableWindow = 256)
{
    private bool _hasMotion;
    private int _lastMotionSeq;
    private readonly LinkedList<int> _order = new();
    private readonly HashSet<int> _seen = new();

    public bool AcceptMotion(int seq)
    {
        if (!_hasMotion)
        {
            _hasMotion = true;
            _lastMotionSeq = seq;
            return true;
        }
        if (unchecked(seq - _lastMotionSeq) <= 0) return false;
        _lastMotionSeq = seq;
        return true;
    }

    public bool AcceptReliable(int seq)
    {
        if (!_seen.Add(seq)) return false;
        _order.AddLast(seq);
        while (_order.Count > reliableWindow)
        {
            var oldest = _order.First!.Value;
            _order.RemoveFirst();
            _seen.Remove(oldest);
        }
        return true;
    }

    public void Reset()
    {
        _hasMotion = false;
        _lastMotionSeq = 0;
        _order.Clear();
        _seen.Clear();
    }
}

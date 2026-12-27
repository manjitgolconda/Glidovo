using System.Buffers.Binary;

namespace Glidovo.Receiver.Protocol;

public enum Glv2MessageType : byte
{
    MouseMove = 1,
    MouseButton = 2,
    KeyReport = 3,
    ConsumerKey = 4,
    UnicodeText = 5,
    SystemAction = 6,
    HeartbeatPing = 7,
    HeartbeatPong = 8,
    ReleaseAll = 9,
    Disconnect = 10,
    Capabilities = 11,
    Error = 12
}

public sealed record Glv2Message(
    Glv2MessageType Type,
    byte Flags,
    uint Sequence,
    byte[] Payload);

public sealed record Glv2UdpMotion(
    ulong SessionId,
    uint Sequence,
    long TimestampUs,
    short Dx,
    short Dy,
    short Wheel,
    short Pan);

/// <summary>
/// Byte-for-byte GLV2 binary codec shared with Android `GlidovoWifiProtocol.kt`.
/// </summary>
public static class Glv2Codec
{
    public static readonly byte[] Magic = "GLV2"u8.ToArray();
    public const byte ProtocolVersion = 2;
    public const int MaxTcpFrameSize = 65_536;
    public const int InnerHeaderSize = 6; // type:1 + flags:1 + seq:4
    public const int UdpHeaderSize = 20;  // magic:4 + ver:1 + flags:1 + reserved:2 + sessionId:8 + seq:4
    public const int UdpPlainSize = 16;   // tsUs:8 + dx:2 + dy:2 + wheel:2 + pan:2
    public const int UdpTagSize = 16;
    public const int UdpWireSize = UdpHeaderSize + UdpPlainSize + UdpTagSize; // 52 bytes

    public const string CapabilitiesString = "mouse,kb,media,unicode,sys,udp";

    public static byte[] EncodeTcpAad(ReadOnlySpan<byte> sessionId8)
    {
        var aad = new byte[13];
        Magic.CopyTo(aad, 0);
        aad[4] = ProtocolVersion;
        sessionId8[..8].CopyTo(aad.AsSpan(5, 8));
        return aad;
    }

    public static byte[] EncodeInnerMessage(Glv2Message msg)
    {
        var buf = new byte[InnerHeaderSize + msg.Payload.Length];
        buf[0] = (byte)msg.Type;
        buf[1] = msg.Flags;
        BinaryPrimitives.WriteUInt32BigEndian(buf.AsSpan(2, 4), msg.Sequence);
        msg.Payload.CopyTo(buf, InnerHeaderSize);
        return buf;
    }

    public static bool TryDecodeInnerMessage(ReadOnlySpan<byte> plain, out Glv2Message? message)
    {
        message = null;
        if (plain.Length < InnerHeaderSize) return false;
        if (!Enum.IsDefined(typeof(Glv2MessageType), plain[0])) return false;
        var type = (Glv2MessageType)plain[0];
        var flags = plain[1];
        var seq = BinaryPrimitives.ReadUInt32BigEndian(plain.Slice(2, 4));
        var payload = plain.Slice(InnerHeaderSize).ToArray();
        message = new Glv2Message(type, flags, seq, payload);
        return true;
    }

    public static byte[] EncodeUdpMotion(Glv2UdpMotion m, byte[] udpSessionKey)
    {
        var header = new byte[UdpHeaderSize];
        Magic.CopyTo(header, 0);
        header[4] = ProtocolVersion;
        header[5] = 0; // flags
        header[6] = 0;
        header[7] = 0;
        BinaryPrimitives.WriteUInt64BigEndian(header.AsSpan(8, 8), m.SessionId);
        BinaryPrimitives.WriteUInt32BigEndian(header.AsSpan(16, 4), m.Sequence);

        var plain = new byte[UdpPlainSize];
        BinaryPrimitives.WriteInt64BigEndian(plain.AsSpan(0, 8), m.TimestampUs);
        BinaryPrimitives.WriteInt16BigEndian(plain.AsSpan(8, 2), m.Dx);
        BinaryPrimitives.WriteInt16BigEndian(plain.AsSpan(10, 2), m.Dy);
        BinaryPrimitives.WriteInt16BigEndian(plain.AsSpan(12, 2), m.Wheel);
        BinaryPrimitives.WriteInt16BigEndian(plain.AsSpan(14, 2), m.Pan);

        var nonce = Glv2Crypto.BuildUdpNonce(m.Sequence);
        var sealedBytes = Glv2Crypto.AesGcmEncrypt(udpSessionKey, nonce, plain, header);

        var wire = new byte[UdpHeaderSize + sealedBytes.Length];
        header.CopyTo(wire, 0);
        sealedBytes.CopyTo(wire, UdpHeaderSize);
        return wire;
    }

    public static bool TryDecodeUdpHeader(ReadOnlySpan<byte> wire, out ulong sessionId, out uint sequence)
    {
        sessionId = 0;
        sequence = 0;
        if (wire.Length != UdpWireSize) return false;
        if (!wire[..4].SequenceEqual(Magic)) return false;
        if (wire[4] != ProtocolVersion) return false;
        sessionId = BinaryPrimitives.ReadUInt64BigEndian(wire.Slice(8, 8));
        sequence = BinaryPrimitives.ReadUInt32BigEndian(wire.Slice(16, 4));
        return true;
    }

    public static bool TryDecryptUdpMotion(ReadOnlySpan<byte> wire, byte[] udpSessionKey, out Glv2UdpMotion? motion)
    {
        motion = null;
        if (!TryDecodeUdpHeader(wire, out var sessionId, out var seq)) return false;
        var header = wire[..UdpHeaderSize];
        var ciphertextAndTag = wire[UdpHeaderSize..];
        var nonce = Glv2Crypto.BuildUdpNonce(seq);

        if (!Glv2Crypto.TryAesGcmDecrypt(udpSessionKey, nonce, ciphertextAndTag, header, out var plain))
            return false;
        if (plain.Length != UdpPlainSize) return false;

        motion = new Glv2UdpMotion(
            SessionId: sessionId,
            Sequence: seq,
            TimestampUs: BinaryPrimitives.ReadInt64BigEndian(plain.AsSpan(0, 8)),
            Dx: BinaryPrimitives.ReadInt16BigEndian(plain.AsSpan(8, 2)),
            Dy: BinaryPrimitives.ReadInt16BigEndian(plain.AsSpan(10, 2)),
            Wheel: BinaryPrimitives.ReadInt16BigEndian(plain.AsSpan(12, 2)),
            Pan: BinaryPrimitives.ReadInt16BigEndian(plain.AsSpan(14, 2)));
        return true;
    }

    public static byte[] EncodeTcpFrame(byte[] payload)
    {
        if (payload.Length == 0 || payload.Length > MaxTcpFrameSize)
            throw new ArgumentOutOfRangeException(nameof(payload), $"Frame size must be 1..{MaxTcpFrameSize}");
        var framed = new byte[4 + payload.Length];
        BinaryPrimitives.WriteUInt32BigEndian(framed.AsSpan(0, 4), (uint)payload.Length);
        payload.CopyTo(framed, 4);
        return framed;
    }

    public static async Task<byte[]?> ReadTcpFrameAsync(Stream stream, CancellationToken ct)
    {
        var lenBuf = new byte[4];
        if (!await ReadExactAsync(stream, lenBuf, ct).ConfigureAwait(false)) return null;
        var len = BinaryPrimitives.ReadUInt32BigEndian(lenBuf);
        if (len == 0 || len > MaxTcpFrameSize) return null;
        var body = new byte[len];
        if (!await ReadExactAsync(stream, body, ct).ConfigureAwait(false)) return null;
        return body;
    }

    private static async Task<bool> ReadExactAsync(Stream stream, byte[] buffer, CancellationToken ct)
    {
        var offset = 0;
        while (offset < buffer.Length)
        {
            var read = await stream.ReadAsync(buffer.AsMemory(offset, buffer.Length - offset), ct).ConfigureAwait(false);
            if (read == 0) return false;
            offset += read;
        }
        return true;
    }
}

using System.Buffers.Binary;
using System.Security.Cryptography;
using System.Text;

namespace Glidovo.Receiver.Protocol;

public sealed record Glv2SessionKeys(
    byte[] TcpClientToServerKey,
    byte[] TcpServerToClientKey,
    byte[] UdpSessionKey);

/// <summary>
/// Standard cryptographic primitives for GLV2 (ECDH P-256, HKDF-SHA256, PBKDF2-HMAC-SHA256,
/// HMAC-SHA256, and AES-256-GCM). No custom cryptographic algorithms are used.
/// </summary>
public static class Glv2Crypto
{
    public const int KeyBytes = 32;
    public const int NonceBytes = 12;
    public const int TagBytes = 16;
    public const int Pbkdf2Iterations = 100_000;
    public const uint DirClientToServer = 1;
    public const uint DirServerToClient = 2;
    public const uint DirUdpMotion = 3;

    private static readonly byte[] HkdfInfo = Encoding.UTF8.GetBytes("GLV2-KEYS-v2");

    public static ECDiffieHellman CreateEphemeralKeyPair() =>
        ECDiffieHellman.Create(ECCurve.NamedCurves.nistP256);

    public static byte[] ExportPublicKeySpki(ECDiffieHellman key) =>
        key.ExportSubjectPublicKeyInfo();

    /// <summary>
    /// Computes raw ECDH P-256 X-coordinate shared secret matching JCA `KeyAgreement.getInstance("ECDH")`.
    /// </summary>
    public static byte[] DeriveEcdhSharedSecret(ECDiffieHellman local, byte[] peerPublicKeySpki)
    {
        using var peer = ECDiffieHellman.Create();
        peer.ImportSubjectPublicKeyInfo(peerPublicKeySpki, out _);
        // Raw secret agreement matches Java's ECDH KeyAgreement.generateSecret()
        return local.DeriveRawSecretAgreement(peer.PublicKey);
    }

    public static byte[] ComputeTranscriptHash(
        ReadOnlySpan<byte> clientPubSpki,
        ReadOnlySpan<byte> serverPubSpki,
        ReadOnlySpan<byte> clientNonce,
        ReadOnlySpan<byte> serverNonce,
        ReadOnlySpan<byte> sessionId)
    {
        using var sha = IncrementalHash.CreateHash(HashAlgorithmName.SHA256);
        sha.AppendData(clientPubSpki);
        sha.AppendData(serverPubSpki);
        sha.AppendData(clientNonce);
        sha.AppendData(serverNonce);
        sha.AppendData(sessionId);
        return sha.GetHashAndReset();
    }

    public static Glv2SessionKeys DeriveSessionKeys(
        byte[] sharedSecret,
        ReadOnlySpan<byte> clientNonce,
        ReadOnlySpan<byte> serverNonce)
    {
        var salt = new byte[clientNonce.Length + serverNonce.Length];
        clientNonce.CopyTo(salt.AsSpan(0, clientNonce.Length));
        serverNonce.CopyTo(salt.AsSpan(clientNonce.Length, serverNonce.Length));

        var okm = HKDF.DeriveKey(HashAlgorithmName.SHA256, sharedSecret, KeyBytes * 3, salt, HkdfInfo);
        return new Glv2SessionKeys(
            TcpClientToServerKey: okm[..32],
            TcpServerToClientKey: okm[32..64],
            UdpSessionKey: okm[64..96]);
    }

    public static byte[] DerivePinAuthKey(string pin, byte[] salt)
    {
        if (pin.Length < 6) throw new ArgumentException("PIN must be at least 6 digits", nameof(pin));
        if (salt.Length < 16) throw new ArgumentException("Salt must be at least 16 bytes", nameof(salt));
        return Rfc2898DeriveBytes.Pbkdf2(
            Encoding.UTF8.GetBytes(pin),
            salt,
            Pbkdf2Iterations,
            HashAlgorithmName.SHA256,
            KeyBytes);
    }

    public static byte[] ComputeHmac(byte[] key, byte[] data) =>
        HMACSHA256.HashData(key, data);

    public static bool FixedTimeEquals(ReadOnlySpan<byte> a, ReadOnlySpan<byte> b) =>
        a.Length == b.Length && CryptographicOperations.FixedTimeEquals(a, b);

    public static byte[] BuildTcpNonce(uint direction, ulong counter)
    {
        var nonce = new byte[NonceBytes];
        BinaryPrimitives.WriteUInt32BigEndian(nonce.AsSpan(0, 4), direction);
        BinaryPrimitives.WriteUInt64BigEndian(nonce.AsSpan(4, 8), counter);
        return nonce;
    }

    public static byte[] BuildUdpNonce(uint sequence)
    {
        var nonce = new byte[NonceBytes];
        BinaryPrimitives.WriteUInt32BigEndian(nonce.AsSpan(0, 4), DirUdpMotion);
        BinaryPrimitives.WriteUInt64BigEndian(nonce.AsSpan(4, 8), sequence);
        return nonce;
    }

    public static byte[] AesGcmEncrypt(byte[] key, ReadOnlySpan<byte> nonce, ReadOnlySpan<byte> plaintext, ReadOnlySpan<byte> aad)
    {
        var outBuf = new byte[plaintext.Length + TagBytes];
        using var gcm = new AesGcm(key, TagBytes);
        gcm.Encrypt(nonce, plaintext, outBuf.AsSpan(0, plaintext.Length), outBuf.AsSpan(plaintext.Length, TagBytes), aad);
        return outBuf;
    }

    public static bool TryAesGcmDecrypt(
        byte[] key,
        ReadOnlySpan<byte> nonce,
        ReadOnlySpan<byte> ciphertextAndTag,
        ReadOnlySpan<byte> aad,
        out byte[] plaintext)
    {
        plaintext = [];
        if (ciphertextAndTag.Length < TagBytes) return false;
        var cipherLen = ciphertextAndTag.Length - TagBytes;
        var outPlain = new byte[cipherLen];
        try
        {
            using var gcm = new AesGcm(key, TagBytes);
            gcm.Decrypt(nonce, ciphertextAndTag[..cipherLen], ciphertextAndTag[cipherLen..], outPlain, aad);
            plaintext = outPlain;
            return true;
        }
        catch (CryptographicException)
        {
            return false;
        }
    }

    public static byte[] RandomBytes(int count)
    {
        var b = new byte[count];
        RandomNumberGenerator.Fill(b);
        return b;
    }
}

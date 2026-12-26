using System.Security.Cryptography;

namespace AirLinkReceiver.Protocol;

/// <summary>
/// Standard authenticated encryption using .NET `AesGcm` (256-bit key, 12-byte nonce, 16-byte tag).
/// Matches Android `WifiSessionCipher` (`AES/GCM/NoPadding` + PBKDF2-HMAC-SHA256).
/// </summary>
public sealed class AesGcmCipher : IDisposable
{
    public const int KeyBytes = 32;
    public const int NonceBytes = 12;
    public const int TagBytes = 16;
    private const int Pbkdf2Iterations = 100_000;

    private readonly AesGcm _aesGcm;

    public AesGcmCipher(byte[] key)
    {
        if (key.Length != KeyBytes) throw new ArgumentException($"Expected {KeyBytes}-byte key.", nameof(key));
        _aesGcm = new AesGcm(key, TagBytes);
    }

    public static byte[] DeriveSessionKey(string pin, byte[] salt)
    {
        if (pin.Length < 6) throw new ArgumentException("PIN must be at least 6 characters.", nameof(pin));
        if (salt.Length < 16) throw new ArgumentException("Salt must be at least 16 bytes.", nameof(salt));
        return Rfc2898DeriveBytes.Pbkdf2(pin, salt, Pbkdf2Iterations, HashAlgorithmName.SHA256, KeyBytes);
    }

    public byte[] Encrypt(ReadOnlySpan<byte> plaintext, ReadOnlySpan<byte> aad = default)
    {
        var output = new byte[NonceBytes + plaintext.Length + TagBytes];
        var nonce = output.AsSpan(0, NonceBytes);
        RandomNumberGenerator.Fill(nonce);
        var ciphertext = output.AsSpan(NonceBytes, plaintext.Length);
        var tag = output.AsSpan(NonceBytes + plaintext.Length, TagBytes);
        _aesGcm.Encrypt(nonce, plaintext, ciphertext, tag, aad);
        return output;
    }

    public byte[] Decrypt(ReadOnlySpan<byte> frame, ReadOnlySpan<byte> aad = default)
    {
        if (frame.Length < NonceBytes + TagBytes) throw new CryptographicException("Frame too short.");
        var cipherLen = frame.Length - NonceBytes - TagBytes;
        var plaintext = new byte[cipherLen];
        _aesGcm.Decrypt(
            frame.Slice(0, NonceBytes),
            frame.Slice(NonceBytes, cipherLen),
            frame.Slice(NonceBytes + cipherLen, TagBytes),
            plaintext,
            aad);
        return plaintext;
    }

    public void Dispose() => _aesGcm.Dispose();
}

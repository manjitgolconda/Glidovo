using System.Security.Cryptography;
using System.Text.Json;
using Glidovo.Receiver.Core;
using Glidovo.Receiver.Protocol;

namespace Glidovo.Receiver.Security;

/// <summary>
/// Manages short-lived QR tokens, 6-digit CSPRNG PINs, PBKDF2 salt, expiry, and brute-force
/// rate limiting (5 failures -> 60 s lockout).
/// </summary>
public sealed class PairingManager
{
    public const int TokenTtlSeconds = 120;
    public const int MaxFailedAttempts = 5;
    public const int LockoutSeconds = 60;

    private readonly object _lock = new();
    private readonly TimeProvider _clock;
    private int _failedAttempts;
    private DateTimeOffset _lockoutUntil = DateTimeOffset.MinValue;

    public string CurrentPin { get; private set; } = "";
    public byte[] CurrentPinSalt { get; private set; } = [];
    public byte[] CurrentQrToken { get; private set; } = [];
    public DateTimeOffset ExpiresAt { get; private set; }

    public PairingManager(TimeProvider? clock = null)
    {
        _clock = clock ?? TimeProvider.System;
        Rotate();
    }

    public void Rotate()
    {
        lock (_lock)
        {
            CurrentPin = RandomNumberGenerator.GetInt32(100_000, 1_000_000).ToString();
            CurrentPinSalt = Glv2Crypto.RandomBytes(16);
            CurrentQrToken = Glv2Crypto.RandomBytes(16);
            ExpiresAt = _clock.GetUtcNow().AddSeconds(TokenTtlSeconds);
        }
    }

    public bool IsLockedOut(out int remainingSeconds)
    {
        lock (_lock)
        {
            var rem = (_lockoutUntil - _clock.GetUtcNow()).TotalSeconds;
            remainingSeconds = rem > 0 ? (int)Math.Ceiling(rem) : 0;
            return rem > 0;
        }
    }

    public bool IsExpired()
    {
        lock (_lock) return _clock.GetUtcNow() > ExpiresAt;
    }

    public byte[]? GetQrAuthKeyIfValid()
    {
        lock (_lock)
        {
            if (_clock.GetUtcNow() > ExpiresAt) return null;
            return CurrentQrToken.ToArray();
        }
    }

    public byte[] DerivePinAuthKey()
    {
        lock (_lock) return Glv2Crypto.DerivePinAuthKey(CurrentPin, CurrentPinSalt);
    }

    public void RecordFailure()
    {
        lock (_lock)
        {
            _failedAttempts++;
            if (_failedAttempts >= MaxFailedAttempts)
            {
                _lockoutUntil = _clock.GetUtcNow().AddSeconds(LockoutSeconds);
                _failedAttempts = 0;
                Rotate();
            }
        }
    }

    public void RecordSuccess()
    {
        lock (_lock)
        {
            _failedAttempts = 0;
            _lockoutUntil = DateTimeOffset.MinValue;
            Rotate();
        }
    }

    public string BuildQrPayloadJson(string serverId, string serverName, int port, IReadOnlyList<string> hostIps)
    {
        lock (_lock)
        {
            var payload = new
            {
                v = 2,
                id = serverId,
                n = serverName,
                os = NetworkInterfaceHelper.GetOsLabel(),
                p = port,
                h = hostIps,
                t = Convert.ToBase64String(CurrentQrToken),
                exp = ExpiresAt.ToUnixTimeSeconds()
            };
            return JsonSerializer.Serialize(payload);
        }
    }
}

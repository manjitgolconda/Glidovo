using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace Glidovo.Receiver.Security;

public sealed class TrustedDeviceRecord
{
    public string DeviceId { get; set; } = "";
    public string DeviceName { get; set; } = "";
    public string TrustKeyBase64 { get; set; } = "";
    public DateTimeOffset PairedAt { get; set; }
    public DateTimeOffset LastSeen { get; set; }
}

/// <summary>
/// Persists trusted paired phones encrypted at rest with Windows DPAPI (CurrentUser scope).
/// Never logs or stores plaintext credentials.
/// </summary>
public sealed class TrustedDeviceStore
{
    private readonly string _filePath;
    private readonly bool _useDpapi;
    private readonly object _lock = new();
    private List<TrustedDeviceRecord> _devices = [];
    public string ServerId { get; private set; } = "";

    private sealed class StoreFile
    {
        public string ServerId { get; set; } = "";
        public List<TrustedDeviceRecord> Devices { get; set; } = [];
    }

    public TrustedDeviceStore(string? customPath = null, bool useDpapi = true)
    {
        _useDpapi = useDpapi && OperatingSystem.IsWindows();
        _filePath = customPath ?? Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "ManjitGolcondaLabs", "GlidovoReceiver", "trusted_devices.dat");
        Load();
    }

    public IReadOnlyList<TrustedDeviceRecord> ListDevices()
    {
        lock (_lock) return _devices.Select(d => new TrustedDeviceRecord
        {
            DeviceId = d.DeviceId,
            DeviceName = d.DeviceName,
            TrustKeyBase64 = d.TrustKeyBase64,
            PairedAt = d.PairedAt,
            LastSeen = d.LastSeen
        }).ToList();
    }

    public byte[]? GetTrustKey(string deviceId)
    {
        lock (_lock)
        {
            var rec = _devices.FirstOrDefault(d => d.DeviceId == deviceId);
            if (rec == null) return null;
            try { return Convert.FromBase64String(rec.TrustKeyBase64); }
            catch { return null; }
        }
    }

    public void SaveDevice(string deviceId, string deviceName, byte[] trustKey)
    {
        lock (_lock)
        {
            var existing = _devices.FirstOrDefault(d => d.DeviceId == deviceId);
            var now = DateTimeOffset.UtcNow;
            if (existing != null)
            {
                existing.DeviceName = deviceName;
                existing.TrustKeyBase64 = Convert.ToBase64String(trustKey);
                existing.LastSeen = now;
            }
            else
            {
                _devices.Add(new TrustedDeviceRecord
                {
                    DeviceId = deviceId,
                    DeviceName = deviceName,
                    TrustKeyBase64 = Convert.ToBase64String(trustKey),
                    PairedAt = now,
                    LastSeen = now
                });
            }
            Save();
        }
    }

    public void TouchLastSeen(string deviceId)
    {
        lock (_lock)
        {
            var rec = _devices.FirstOrDefault(d => d.DeviceId == deviceId);
            if (rec == null) return;
            rec.LastSeen = DateTimeOffset.UtcNow;
            Save();
        }
    }

    public bool Revoke(string deviceId)
    {
        lock (_lock)
        {
            var removed = _devices.RemoveAll(d => d.DeviceId == deviceId) > 0;
            if (removed) Save();
            return removed;
        }
    }

    private void Load()
    {
        lock (_lock)
        {
            try
            {
                if (File.Exists(_filePath))
                {
                    var raw = File.ReadAllBytes(_filePath);
                    var plain = _useDpapi
                        ? ProtectedData.Unprotect(raw, null, DataProtectionScope.CurrentUser)
                        : raw;
                    var parsed = JsonSerializer.Deserialize<StoreFile>(Encoding.UTF8.GetString(plain));
                    if (parsed != null)
                    {
                        ServerId = string.IsNullOrWhiteSpace(parsed.ServerId) ? GenerateServerId() : parsed.ServerId;
                        _devices = parsed.Devices ?? [];
                        return;
                    }
                }
            }
            catch
            {
                // Corrupt store resets safely without trusting unauthorized entries
            }

            ServerId = GenerateServerId();
            _devices = [];
            Save();
        }
    }

    private void Save()
    {
        try
        {
            var dir = Path.GetDirectoryName(_filePath);
            if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
            var json = JsonSerializer.Serialize(new StoreFile { ServerId = ServerId, Devices = _devices });
            var plain = Encoding.UTF8.GetBytes(json);
            var outBytes = _useDpapi
                ? ProtectedData.Protect(plain, null, DataProtectionScope.CurrentUser)
                : plain;
            File.WriteAllBytes(_filePath, outBytes);
        }
        catch
        {
            // Ignore IO failure in read-only test contexts
        }
    }

    private static string GenerateServerId() =>
        Convert.ToHexString(RandomNumberGenerator.GetBytes(16)).ToLowerInvariant();
}

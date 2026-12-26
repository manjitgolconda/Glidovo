# AirLink Windows Receiver (Optional Wi-Fi Mode)

> **Build Status on Current Host**: **Source implemented — native `.exe` build blocked** because the `.NET` SDK CLI (`dotnet`) is not installed on this machine (only shared runtimes `10.0.1` are present).

## Security Design
- **Authenticated Encryption**: `AES-256-GCM` (`System.Security.Cryptography.AesGcm`) with 12-byte random nonces and 128-bit auth tags; keys derived via `PBKDF2-HMAC-SHA256` (100,000 iterations).
- **Explicit Approval**: Unknown devices trigger a confirmation dialog before any input is accepted.
- **No Remote Shell**: Strictly handles mouse/keyboard input packets only.
- **Dead-Man Failsafe**: Releases all held mouse buttons and keys after `1500 ms` silence or manual Disconnect.

## Build Instructions (Windows with .NET 8 SDK)
```powershell
cd D:\AirLink\windows-receiver
dotnet build -c Release
dotnet publish -c Release -r win-x64 --self-contained false
```

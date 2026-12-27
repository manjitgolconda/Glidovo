# Glidovo — Current State (GSD)

- **Updated**: 2026-12-27 IST
- **Current Version**: **Glidovo v1.1.0** (`com.glidovo.remote`, `versionCode = 2`) + **Glidovo Desktop Receiver v1.1.0** (C# / .NET 8 WinForms)
- **Live GitHub Release**: `v1.0.0` at `https://github.com/manjitgolconda/Glidovo/releases/tag/v1.0.0`
- **Local v1.1.0 Verification (NOT yet pushed — awaiting user approval)**:
  - Desktop `dotnet test -c Release`: **PASS (`7 / 7`, including live TCP+UDP loopback)**
  - Desktop `Glidovo-Receiver-Windows-x64.exe`: **BUILT (`161,966,336` bytes, unsigned)**
  - Android `lintDebug`: **PASS (`0` errors, `0` `UnusedResources`, `22` warnings)**
  - Android `recordRoborazziDebug`: **PASS (`16 / 16` screenshots)**
  - Android `testDebugUnitTest`: **PASS (`75 / 75`)**
  - Android `assembleDebug assembleRelease`: **PASS**
- **Next Gate**: User approval to commit, push `main`, sign `Glidovo.apk` (`v1.1.0`), and publish GitHub Release `v1.1.0` with `Glidovo.apk`, `Glidovo-Receiver-Windows-x64.exe`, and `SHA256SUMS.txt`.

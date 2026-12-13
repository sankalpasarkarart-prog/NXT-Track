# Security & Reproducible Verification

## Reporting a Vulnerability
If you find a security vulnerability (for example in file storage, intent handling, or dependency security), please **do not post exploit details publicly** right away—report it via GitHub Security Advisories ("Report a vulnerability" under the Security tab) or open a minimal issue asking to coordinate.

## Verifying That a Released APK Matches This Public Source Code
1. Download `NXTTrack.apk` from the official **GitHub Releases** page of this repository.
2. Check its cryptographic **SHA-256 checksum** against the release notes:
   - Windows PowerShell: `Get-FileHash .\NXTTrack.apk -Algorithm SHA256`
   - Linux / macOS: `sha256sum NXTTrack.apk`
3. Verify the Android signing certificate (`apksigner verify --print-certs NXTTrack.apk`) to confirm all updates come from the same maintainer key.
4. Or **build the APK yourself directly from source** using Android Studio or `./gradlew assembleRelease --no-daemon`, or compare against the APK produced automatically by **GitHub Actions** (`.github/workflows/android-build.yml`).

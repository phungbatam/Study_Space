# Windows code signing

Windows SmartScreen and browsers show warnings such as:

> StudySpace-Setup (1).exe isn't commonly downloaded. Make sure you trust this file before opening it.

This warning is controlled by Microsoft, not by StudySpace source code. It is
raised when a downloaded executable has little or no SmartScreen reputation.
The only reliable fix is to sign the installer and application executable with a
trusted Authenticode code-signing certificate and build reputation over time.

## What signing changes

- A trusted signature replaces "Unknown publisher" with the certificate subject.
- An EV code-signing certificate normally receives immediate SmartScreen
  reputation.
- A standard OV certificate still needs downloads and time before SmartScreen
  stops warning.
- Self-signed certificates do **not** help. Windows does not trust them, so do
  not use them for public releases.
- Signing cannot stop a browser from appending `(1)` to a duplicate download
  name. Download the release asset under its original name when possible.

## Build behavior

`build-installer.bat` calls `scripts/sign-windows.ps1` for:

1. `build/app-image/StudySpace/StudySpace.exe`, before the installer and update
   package are created.
2. `dist/StudySpace-Setup.exe`, after Inno Setup finishes.

If signing is not configured, local builds continue with a warning. Release CI
refuses to publish unless the certificate secrets are configured, unless the
repository variable `ALLOW_UNSIGNED_WINDOWS_RELEASE` is set to `true` for an
internal build.

The build also writes `dist/SHA256SUMS.txt` covering the installer, update
package and manifest.

## Local signing

Provide either a PFX file or a certificate thumbprint from the Windows
certificate store.

PFX:

```powershell
$env:STUDYSPACE_WINDOWS_CERT_PFX = 'C:\keys\studyspace-signing.pfx'
$env:STUDYSPACE_WINDOWS_CERT_PASSWORD = '...'
$env:STUDYSPACE_REQUIRE_WINDOWS_SIGNING = '1'
.\build-installer.bat
```

Certificate store:

```powershell
$env:STUDYSPACE_WINDOWS_CERT_THUMBPRINT = 'ABCDEF...'
$env:STUDYSPACE_REQUIRE_WINDOWS_SIGNING = '1'
.\build-installer.bat
```

Optional overrides:

- `STUDYSPACE_SIGNTOOL`: explicit path to `signtool.exe`.
- `STUDYSPACE_WINDOWS_TIMESTAMP_URL`: RFC 3161 timestamp server. Defaults to
  `http://timestamp.digicert.com`.

The script uses SHA-256 file and timestamp digests and verifies the signature
with `signtool verify /pa` immediately after signing.

## Release CI setup

Create a repository secret:

- `WINDOWS_SIGNING_PFX_BASE64`: base64-encoded PFX bytes.
- `WINDOWS_SIGNING_PFX_PASSWORD`: PFX password.

Optional repository variables:

- `WINDOWS_TIMESTAMP_URL`: override the timestamp server.
- `ALLOW_UNSIGNED_WINDOWS_RELEASE`: set to `true` only for internal unsigned
  builds. Public releases should leave this unset.

Encoding a PFX for the secret:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes('C:\keys\studyspace-signing.pfx')) |
  Set-Clipboard
```

Do not commit the PFX, its password, or the base64 value to the repository.

## Verifying a downloaded installer

```powershell
Get-AuthenticodeSignature .\StudySpace-Setup.exe | Format-List Status, StatusMessage, SignerCertificate
Get-FileHash .\StudySpace-Setup.exe -Algorithm SHA256
```

`Status` should be `Valid`, and the hash should match the published
`SHA256SUMS.txt`. A valid signature is what allows Windows to associate the
download with the publisher's reputation.

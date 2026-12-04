# StudySpace Update System

This document describes the in-app update system: how versions are checked, how
release metadata is structured and signed, how packages are verified, and how a
failed installation is recovered.

## 1. Architecture

| Component | Responsibility |
| --- | --- |
| `VersionInfo` | Reads build metadata from `version.properties`, parses and compares semantic versions. |
| `UpdateUrls` | Single source of truth for the GitHub repository, API endpoints, and trusted HTTPS hosts. |
| `UpdateChecker` | Fetches GitHub release JSON and the signed `latest.json` manifest. Handles HTTP/network errors. |
| `UpdateInfo` | Parsed release model (version, channel, notes, assets, signature) and the canonical signed payload. |
| `UpdateSignature` | Verifies the Ed25519 signature against the embedded public key. Fails closed. |
| `UpdateDownloader` | Streams the package over HTTPS to a `.part` file, enforces size limits, supports cancellation. |
| `UpdateVerifier` | SHA-256 integrity check, archive validation, and Zip Slip / path-traversal protection. |
| `UpdateManager` | Coordinates check/download/install off the EDT, caches the latest result, publishes data events. |
| `UpdateInstaller` | Verifies signature + checksum + downgrade rules, then launches the helper process. |
| `UpdaterMain` | Standalone helper: waits for the app to exit, verifies again, backs up, replaces, verifies, rolls back. |
| `UpdateDialog` / `SettingsPanel` | Update UI. All network work runs on a background executor; UI updates run on the EDT. |

### Update flow

```
User / startup
   │  (background thread)
   ▼
UpdateChecker ── GET GitHub /releases/latest (stable)
   │            GET GitHub /releases?per_page=10 (beta)
   ▼
release asset "latest.json" ── GET signed manifest
   ▼
UpdateInfo.fromLatestJson ── UpdateSignature.verify (Ed25519)
   ▼
UpdateManager.available + cached signature result
   ▼
User consents → UpdateDownloader (.part, HTTPS, size limits)
   ▼
UpdateVerifier: SHA-256 + archive validation (Zip Slip, restricted paths)
   ▼
UpdateInstaller: re-verify signature, reject downgrade, write update-request.json
   ▼
UpdaterMain (separate process, waits for app exit)
   │ re-verify SHA-256 + archive
   │ extract to staging (validated entry names)
   │ back up application files
   │ replace files atomically where possible
   │ post-install integrity check
   │ on any failure: rollback from backup
   ▼
write status.json → relaunch StudySpace
```

## 2. Version and channel rules

- Versions are semantic (`major.minor.patch`), with optional `-prerelease` and
  `+build` metadata.
- A stable build only considers published, non-prerelease releases.
- The beta channel considers published prerelease and stable releases, newest first.
- Draft releases are always ignored.
- An update is offered only when `candidate > current`.
- Installation rejects candidates that are not strictly newer (anti-downgrade).

## 3. Metadata format (`latest.json`)

```json
{
  "version": "4.1.0",
  "tag": "v4.1.0",
  "notes": "Release notes...",
  "publishedAt": "2026-12-01T12:00:00Z",
  "htmlUrl": "https://github.com/phungbatam/Study_Space/releases/tag/v4.1.0",
  "prerelease": false,
  "channel": "Stable",
  "assets": [
    {
      "name": "StudySpace-Update.zip",
      "url": "https://github.com/phungbatam/Study_Space/releases/download/v4.1.0/StudySpace-Update.zip",
      "size": 15900000,
      "sha256": "…64 hex characters…"
    }
  ],
  "signature": {
    "algorithm": "Ed25519",
    "keyId": "studyspace-release",
    "value": "…base64 signature…"
  }
}
```

The signature covers a deterministic payload produced by
`UpdateInfo.signedPayload()`:

```
StudySpace-Update-Manifest-v1
version:<version>
tag:<tag>
channel:<channel>
publishedAt:<publishedAt>
htmlUrl:<htmlUrl>
prerelease:<true|false>
notes:<notes with CRLF normalized to LF>
assets:
asset:<name>|<url>|<size>|<sha256>   (assets sorted by name)
```

Both the verifier and `ReleaseSigner` use this exact method, so signing and
verification cannot drift.

Assets must use HTTPS URLs on trusted hosts (`api.github.com`, `github.com`,
`objects.githubusercontent.com`, `github-releases.githubusercontent.com`,
`raw.githubusercontent.com`). `StudySpace-Update.zip` must include a valid
SHA-256 and a positive size.

## 4. Security model

1. **HTTPS only** — untrusted hosts and non-HTTPS URLs are rejected.
2. **SHA-256 integrity** — checked after download and again by the updater.
3. **Ed25519 authenticity** — the metadata (and therefore the package hash and
   URLs) is signed by the release key. SHA-256 alone is never treated as proof
   of the publisher.
4. **Fail closed** — if no public key is configured, if the release is unsigned,
   if the key id is unknown, or if the signature is invalid, installation is
   refused. The UI reports distinct diagnostics: missing public key, missing
   signature, invalid signature, hash mismatch, and download failure.
5. **Private key isolation** — the private key is never packaged. It is supplied
   to the build only through the GitHub Actions secret `UPDATE_SIGNING_KEY`
   (or a local environment variable / external file).
6. **Anti-downgrade** — non-newer versions are rejected on check and install.
7. **Pre-extraction validation** — entry count, total uncompressed size, absolute
   paths, `..` traversal, and restricted paths (`runtime/`, `updater.jar`,
   `app.properties`, `studyspace.db`, `.studyspace`) are rejected.
8. **No unverified execution** — the downloaded ZIP is never executed; only the
   installed updater helper is launched, after all checks pass.
9. **User data is out of scope** — the updater only touches the installation
   directory. User data lives in `%USERPROFILE%\.studyspace` and is never replaced.

## 5. One-time signing key setup

The repository ships with an **empty** signing configuration
(`src/main/resources/keys/update-signing.properties`). Until a public key is
configured, in-app updates are rejected by design. To enable signed releases:

1. Build the app once so `target/study-manager.jar` exists.
2. Generate a key pair:

   ```powershell
   scripts/generate-update-keys.ps1 -KeyId "studyspace-release"
   ```

   This writes the public key (`*.pub`) and a private key outside the repository
   (default `%USERPROFILE%\.studyspace-release\update-signing-private.key`).
3. Put the printed `publicKey` and `keyId` into
   `src/main/resources/keys/update-signing.properties`:

   ```properties
   keyId=studyspace-release
   publicKey=<base64 raw 32-byte public key>
   ```
4. Add the repository secret `UPDATE_SIGNING_KEY` containing the Base64 private
   key (the contents of the generated private key file).
5. Add the repository variable `UPDATE_SIGNING_KEY_ID=studyspace-release`.
6. Rebuild the application so the public key is embedded.

Never commit the private key. Back it up securely; losing it means releasing a
new public key in a new app build before updates can be signed again.

## 6. Creating a release

1. Ensure `UPDATE_SIGNING_KEY` and `UPDATE_SIGNING_KEY_ID` are configured.
2. Update the project version in `pom.xml` (for example `4.1.0`).
3. Commit, then push a tag:

   ```powershell
   git tag v4.1.0
   git push origin v4.1.0
   ```

4. The `Release` workflow:
   - applies the tag version to `pom.xml`,
   - builds the app and runs tests,
   - creates the installer, `StudySpace-Update.zip`, and `latest.json`,
   - signs `latest.json` with Ed25519 (when the secret is present),
   - publishes a GitHub Release with the assets.

If the signing secret is missing, the workflow emits a warning and publishes an
unsigned release that the app will refuse to install.

### Manual local build/sign

```powershell
$env:APP_BUILD_CHANNEL = "stable"
$env:APP_BUILD_NUMBER  = "1"
cmd /c build-installer.bat

$env:STUDYSPACE_UPDATE_SIGNING_KEY = "<base64 private key>"
$env:STUDYSPACE_UPDATE_KEY_ID      = "studyspace-release"
scripts/sign-release.ps1 -Manifest dist/latest.json
```

Verify a signed manifest without installing:

```powershell
java -cp target/study-manager.jar com.studyworkspace.tools.ReleaseSigner `
  verify dist/latest.json studyspace-release <public-key-file>
```

## 7. Installation and recovery

- The updater runs as a separate process so the app can exit before files are
  replaced on Windows. It waits up to 30 seconds for the parent process.
- Application files (launcher and `app/`) are backed up to
  `<install>\..\.studyspace-updater\backup\<timestamp>`.
- Files are replaced with a temporary file then moved; failed moves are retried.
- After replacement, the updater checks that `StudySpace.exe` and
  `app/study-manager.jar` exist and are non-trivial in size.
- Any failure triggers a rollback of every replaced file from the backup, in
  reverse order.
- The result is written to `%USERPROFILE%\.studyspace\updates\status.json` and
  shown on the next launch.
- Backups older than 7 days are cleaned up on startup.
- Logs are written to `%USERPROFILE%\.studyspace\updates\updater.log`.

### If an update fails

1. Open `%USERPROFILE%\.studyspace\updates\updater.log` and `status.json`.
2. The previous version should have been restored automatically by rollback.
3. Backups remain under `<install>\..\.studyspace-updater\backup\`.
4. If the application cannot start, reinstall the last known good
   `StudySpace-Setup.exe`; user data in `%USERPROFILE%\.studyspace` is untouched.

## 8. Test coverage

`src/test/java` covers:

- version comparison and build metadata,
- GitHub release parsing, stable/beta selection, drafts/prereleases,
- HTTP/network errors and invalid JSON,
- manifest SHA-256 checksum verification,
- Ed25519 signature verification, tampering, unknown key id, unconfigured key,
- trusted/untrusted download URLs,
- archive validation (empty archive, absolute paths, traversal, restricted paths),
- interrupted, incomplete, cancelled, and oversized downloads,
- successful installation with user data preserved,
- rollback after a failed installation,
- checksum mismatch leaving the installation untouched.

# Android APK Signer

This repository contains a GitHub Actions workflow that uses the official Android SDK Build Tools to align, sign, and verify an APK.

## What it does

- Uses Android Build Tools 35.0.0.
- Runs `zipalign` before signing.
- Signs with APK Signature Scheme v1, v2, and v3.
- Verifies the result with the official `apksigner verify` command.
- Checks ZIP integrity and publishes the signed APK plus SHA-256 checksum as a GitHub Actions artifact.
- Does not modify the APK manifest or remove permissions.

## One-time setup

The signing identity must remain stable across releases if Android should accept the APK as an update to a previously installed build signed with the same key. Create a keystore locally and keep it private.

Example (run on your own computer; do not commit the keystore):

```bash
keytool -genkeypair -v -keystore release.jks -alias dsa-release -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 release.jks
```

In GitHub, open **Settings → Secrets and variables → Actions → New repository secret** and add:

- `SIGNING_KEYSTORE_BASE64`: the base64 output of your keystore.
- `SIGNING_KEY_ALIAS`: the alias, e.g. `dsa-release`.
- `SIGNING_KEY_PASSWORD`: the key password.
- `SIGNING_STORE_PASSWORD`: the keystore password.

Never commit or paste the keystore or its passwords into source files, issues, or chat.

## Run signing

1. Upload the **unsigned APK** to the repository at `input/TheoTown-DSA-Ultra-Control-V6-OFFLINE.apk` (or another repository path).
2. Open **Actions → Android APK Signer → Run workflow**.
3. Keep the default APK path or enter the uploaded path.
4. Start the workflow.
5. When it finishes successfully, open the run and download the `theotown-dsa-offline-signed` artifact.

The workflow fails if the APK or required signing secrets are missing. It does not claim success unless the official Android `apksigner` verification passes.

## Important

- Signing with a new certificate does not preserve update compatibility with an APK signed by a different certificate. Android may require uninstalling the previous app; back up local saves first.
- A valid APK signature does not guarantee compatibility, offline functionality, or acceptance by TheoTown's integrity checks.
- This workflow is a build/signing utility only. It does not bypass app integrity checks, purchase verification, or anti-cheat systems.
- GitHub Actions artifact retention is 14 days by default in this workflow.


## Premium Android Calculator

The native Android project is in [calculator/](calculator/). It includes a custom neon interface, responsive portrait/landscape layouts, scientific expression parsing, DEG/RAD, function pages, memory, history, copy-result, and haptic feedback. The app does not request network access and has no ads or paid runtime dependencies.

The **Build and Sign Calculator** workflow builds the release APK, aligns it, signs it using the repository's existing private keystore secrets, verifies the APK signature, and publishes a `Calculator-signed` artifact. The private keystore is not committed to this public repository. The same four secrets documented above are required.

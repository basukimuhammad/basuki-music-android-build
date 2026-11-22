# Basuki Music — Android reconstruction workspace

This private repository is dedicated to reconstructing the original Basuki Music Android APK.

## Safety rules

- Keep this repository PRIVATE.
- Never commit the release keystore (.p12/.jks), passwords, private keys, or signing exports.
- Do not change the original package name: com.alya.music.
- Do not replace the currently installed APK until a new build passes signature and runtime checks.
- The license website repository is separate and must not be modified by this Android build.

## Reconstruction plan

1. Inspect the supplied v11 APK using Apktool and JADX in GitHub Actions.
2. Locate and analyze com.alya.music.AlyaServer, MainActivity, the manifest, and service declarations.
3. Integrate AES-GCM encrypted HTML assets while preserving audio, playlist, offline playback, WebView bridge, and license behaviour.
4. Set release android:debuggable=false.
5. Rebuild, align, and sign with the existing release certificate.
6. Verify package, certificate fingerprint, V1/V2/V3 signatures, and installation compatibility.
7. Run available runtime checks before providing a release APK.

## First action required for cloud inspection

Upload the original, unmodified file Basuki_Music_v11(2).apk into the input/ folder. Do not upload a modified APK or the keystore.

The workflow named "Inspect original APK" runs automatically after that file is committed, or can be started manually from Actions.

## Signing

The release key must be supplied later through GitHub Actions Secrets only. It must never be stored in this repository. The expected signing certificate is the certificate already used by the original v11 APK.

## Current status

- Repository access: confirmed private and writable.
- Encrypted HTML prototype: prepared and JVM-tested.
- Original APK inspection: prior local inspection completed; cloud source extraction pending.
- Android source integration: not yet complete.
- Rebuilt/signed APK: not yet produced.

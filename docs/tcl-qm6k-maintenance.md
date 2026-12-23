# TCL QM6K Pro maintenance

This public fork is based on [Afnon](https://github.com/egyjs/afnon-android-tv-launcher). The `tcl-custom` branch is the maintained TCL line; `upstream` tracks the original project. Build `0.10-local.7` (version code 22) includes upstream main through December 22, 2026, after the v0.10 release.

## TCL additions

- Adds Roanoke, TX (`32.97300, -97.29096`) using Afnon's North America calculation defaults. The TV currently uses Shafi'i Asr.
- Draws 16:9 artwork on Favourites, More, and All apps. Apps without TV banners use their launcher icons on a sampled-color background.
- Uses the TV's TizenTube app with YouTube banner and list artwork, and adds a wide Afnon banner for TCL's Recent row.
- Adds **Afnon Home redirect**, an accessibility service that opens Afnon when TCL's enabled stock Google TV Home activity appears. The stock launcher and Google's setup app remain enabled for recovery and saved Wi-Fi.
- Points **Settings → Device → Afnon updates** at this repository. The updater expects the latest GitHub release to contain `afnon.apk`.
- Includes upstream v0.10's hold-OK uninstall action in All apps.
- Includes current upstream changes through December 22, 2026: colour themes, up to six favourites and the icons-only option, American English dates for US cities, and Quran verses with English translation in the screensaver.

## Build and signing

Build the non-debuggable release APK with JDK 17 and Android SDK 34:

```sh
./gradlew :app:assembleRelease
```

Gradle writes `app/build/outputs/apk/release/app-release-unsigned.apk`. Sign that with `apksigner` and the owner's local debug keystore to produce `app/build/outputs/apk/release/afnon.apk`. Android requires the same signing certificate and a higher `versionCode` for an in-place update. The published TCL APK uses the owner's local debug keystore; it is not the upstream Afnon signing key. Keep that keystore backed up securely and out of Git. A different signer requires uninstalling the installed app first, which removes its saved settings.

Before publishing, increment `versionCode` and `versionName` in `app/build.gradle`, build and inspect the APK, and verify its signer matches the current installed/released build. Publish the APK in a GitHub release as the exact asset name `afnon.apk`; the in-app updater follows `/releases/latest` and downloads that filename.

## Syncing upstream

Fetch upstream and inspect its new commits and release notes before merging:

```sh
git fetch upstream --tags
git log --oneline tcl-custom..upstream/main
```

Merge or cherry-pick the desired upstream release onto `tcl-custom`, resolve conflicts while retaining the TCL changes above, increment the local app version, and build with the same signing key. Test the resulting update on the TV before creating the GitHub release. Do not force-push the maintained branch.

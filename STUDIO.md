# Spicetify Studio 5.0

This independent Android fork combines a modified Morphe Manager, Spicetify patches with Verse, and the 4.1 web player. It has no affiliation with Spotify, Morphe or Spicetify. It uses its own package and has separate app data from 4.1. Your existing cookies and plugins stay in 4.1.

## Native setup

1. Use an ARM64 phone. Open Studio and wait for **Verse ready**. Choose your own unmodified **Spotify 9.2.4.2644 ARM64** APK or matching split archive. An arbitrary APK can contain malicious code, even when its filename or package name looks right.
2. Confirm the package is **com.spotify.music** and the version matches. Keep **Spicetify extensions** selected to use Verse. Select the theme and layout options you want. The two ad filters affect visual placements only. Audio ads, account restrictions and subscriptions still apply.
3. Review the patch result before installing. Android may require permission to install from Studio. Revoke that permission afterwards. Android may reject replacing an installation signed by a different key. Removing Spotify deletes its local data and downloads. Save what you need first. Keep a private backup of your patcher's signing key for future updates.
4. Open the installed Spotify app and sign in there. In **Settings → Spicetify → Marketplace → Extensions**, turn on **Verse**. From a song menu, choose **Spicetify → Synced lyrics** and paste your own timed LRC text. See [Verse](NATIVE.md) for timing controls. Verse does not download lyrics.

The manager and the patch bundle are included in Studio. Spotify is installed separately. Changes to the set of APK patches require rebuilding. Native extension controls live in Spotify. The desktop Spicy Lyrics plugin and desktop JavaScript runtime are not part of this build.

## Web player

Tap **Open web player → Plugins**. Choose the sign-in action or import a supported script from GitHub or local storage. Imports start disabled. [Plugin examples and API](README.md#plugins) apply only here. Spotify can change or restrict WebView support. Check login and playback on your device before relying on it.

## Source and verification

The base manager is [Morphe Manager 2.13.0](https://github.com/MorpheApp/morphe-manager/tree/ca223034cd1af29af57800c97ac39839e186f474). The native bundle is based on [Spicetify Android patches](https://github.com/spicetify/morphe-patches/tree/a4741a4f71a01f35c1b99d6a29db5ed12269d05e). Both retain their respective GPLv3 licenses and notices, also available in Studio under **Credits & licenses**. Studio modifies the launcher, app identity, incoming file handling, initial settings, permissions, branding and update behavior. It adds a curated local patch source, the Verse extension, and the web player. Review [security notes](SECURITY.md).

The source archive includes the assembled manager and modified patches. The manager tree already contains the exact Verse bundle, so you can build it without downloading a GitHub Actions artifact. Android SDK and Gradle dependencies are still required. Use Java 21 with the 17 and 25 toolchains available and configure the GitHub Packages credentials required by the upstream projects. See the [Studio workflow](.github/workflows/studio.yml) and [native tests](.github/workflows/native.yml). Never put credentials into source control.

To build the prepared source archive, start in its top directory and run

```sh
cd manager
./gradlew :app:assembleRelease -PsignAsDebug -PnoProguard
```

The Gradle output in `app/build/outputs/apk/release` is test-signed. Sign distribution builds with your own private key. To rebuild the patch source, run `./gradlew buildAndroid` from the archive's patches directory. Bundle timestamps can change, so independently review the result before updating the checksum used by the assembly script.

For a fresh checkout of this repository, put the pinned upstream manager at `manager` and run `python3 studio/assemble.py manager /path/to/verse.mpp` before the Gradle step. The script expects an untouched tree and checks the exact bundle digest. The bundle can also be extracted from a verified Studio APK with `unzip -p Studio.apk assets/verse.mpp > verse.mpp`.

The emulator checks exercise patch discovery, the manager screen and the web plugin bridge. Simulated track data and an internal test tone do not verify real Spotify streams. A live test of the login field does not authenticate a user. Native patching and playback require a compatible user-supplied APK, an ARM64 device and a Spotify account.

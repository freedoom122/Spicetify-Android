# Spicetify Android

## Spicetify Studio 5.1

Tap **Sign in** for Spotify’s email login, **Open web player** to listen, or **Plugins** to manage scripts. Studio includes a modified Morphe Manager, the Verse patch bundle and an experimental web player. It uses the same package as Studio 5.0 and installs alongside 4.1. No separate patch manager or Spotify developer ID is needed.

**Verse in the web player** lets you import a local UTF-8 .lrc file or paste timed text for the current song. Choose **Lyrics** from the toolbar, then **Add lyrics**. Timing adjustments are saved by track.

**Native mode** requires your own stock Spotify **9.2.4.2644 ARM64** file. Studio prepares the app locally. You confirm installation and use the resulting Spotify app separately. Studio never includes the Spotify binary.

**Web mode** runs inside Studio and supports the JS plugins described below. An Android WebView may be unable to sign in or play protected streams.

Read [Setup, limitations and source builds](STUDIO.md) before installing.

## Native Spotify · Verse

For alternative setup with an existing manager and the separate patch bundle see [Verse](NATIVE.md).

## Experimental web player

An independent Android app that opens Spotify's official web player in a dedicated WebView. Unaffiliated with Spotify and the Spicetify team.

## Listen

Open the player and use **Plugins → Sign in with Spotify**. The toolbar shows the current host, **Lyrics** and **Plugins**. Tap the host to reload. Sign out from Spotify’s menu. Sign-in cookies are stored by Android WebView. The app does not open a browser, require a separate Spotify installation, use a developer ID or request notification access.

**Compatibility:** Spotify does not list Android WebView as a [supported browser](https://support.spotify.com/us/article/web-player-help/). Some devices may be unable to log in or play protected audio. Third-party sign-in redirects outside Spotify are blocked. The player can request a protected media identifier for licensed playback. All account, subscription and playback restrictions still apply. Background playback is not guaranteed.

## Try it

Tap **Plugins** and enable **Glacier** to recolor supported player buttons. Enable **Now playing alerts** to show the title when the track changes. Return to Spotify to see the effect. Each switch stops its worker when disabled. Themes use Spotify’s current CSS variables and specific button selectors. A player update can break them. Commands require available, enabled controls.

## Plugins

Choose **Plugins → Install from link** and paste https://github.com/freedoom122/Spicetify-Android to install the sample. Enable it for a cyan accent and song notifications. You can also paste a public GitHub blob link or select a local .js file. Repository discovery looks for root plugin.js, a single JS file, or the first manifest.json main entry. For multiple scripts use individual file links. GitHub API rate limits apply. Branch names containing slashes need a commit link.

Each import stores a local snapshot, disabled by default. Switches, removal and errors are per plugin. Reinstall for updates. Limit 256 KiB per script and 20 scripts, subject to the total storage cap. Use trusted code only. See [examples](examples).

Supported worker API:

- Spicetify.Player.data.item with name, uri, artists, duration, isExplicit and metadata when available
- Player.addEventListener and removeEventListener for songchange, onprogress and onplaypause. Progress updates are sampled every 1.5 seconds.
- Player.isPlaying(), getProgress(), getDuration(), play(), pause(), togglePlay(), next(), previous()
- Spicetify.showNotification(text) and Spicetify.setAccent("#rrggbb")

Desktop DOM, React, Cosmos, filesystem, network access, package imports and arbitrary desktop API calls are unsupported. The app applies supported effects through the packaged player adapter.

## Build the standalone web player

For the full app, see the [Studio source build](STUDIO.md#source-and-verification). The commands here compile just the web player for the separate 4.1 package.

Linux, Java 21, Android SDK platform 35 and Build Tools 35.0.0. Set ANDROID_HOME to your SDK. Use a private signing key and keep it for updates.

```bash
export BT="$ANDROID_HOME/build-tools/35.0.0"
export ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
export ECJ="$PWD/out/ecj.jar"
mkdir -p out
curl -fsSL https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.38.0/ecj-3.38.0.jar -o "$ECJ"
echo "97c566b120009c203a2fc8b291f4a9adbc171cf1ccb70f06f6b4e1828c00ce8e  $ECJ" | sha256sum -c -
export KEYSTORE="$HOME/spice-signing.jks"
# Run once for a new key. Use the same key and store password.
keytool -genkeypair -keystore "$KEYSTORE" -alias spice -keyalg RSA -validity 10000
read -rs -p "Keystore password: " STOREPASS
export STOREPASS
bash build.sh
unset STOREPASS
```

Output is out/Spicetify.apk. Use a recent Android System WebView. The APK targets API 35 and requires API 26+. See [security notes](SECURITY.md).

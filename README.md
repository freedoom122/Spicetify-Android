# Spicetify Android

Independent Android companion by Veyrion. Spotify or a Spotify Connect device plays the audio. The player, search, library and JavaScript plugins live in this app. No Spotify binaries are distributed. This project is unaffiliated with Spotify and the Spicetify team.

## Connect

- **Phone playback** — Sign in to Spotify and start a song. In this app choose **Use phone playback**, then grant Android notification access if comfortable. Android grants a broad notification permission. The service only queries Spotify media sessions. Android may restrict this permission for sideloaded apps. You can revoke access in system settings.
- **Account** — For search, playlists, liked songs and remote controls, register your own Web API application in the [Spotify dashboard](https://developer.spotify.com/dashboard) with the exact redirect URI `http://127.0.0.1:8000/callback`. Choose **Connect**, enter the public client ID and continue in your browser. Return to the app after consent. Never paste a client secret. Spotify development access and playback restrictions apply, including Premium for Web API playback. Start a song on the target device first.
- Disconnect in Settings to clear local credentials. Revoke consent separately in your Spotify account. Account mode takes precedence over phone controls.
- The list views show the first 40 playlists or liked songs and up to 10 search results. Plugins run while the interface is active. The app does not stream audio itself.

## Plugins

Choose **Settings → Install from link** and paste https://github.com/freedoom122/Spicetify-Android to install the sample. Enable it for a cyan accent and song notifications. You can also paste a public GitHub blob link or select a local .js file. Repository discovery looks for root plugin.js, a single JS file, or the first manifest.json main entry. For multiple scripts use individual file links. GitHub API rate limits apply. Branch names containing slashes need a commit link.

Each import stores a local snapshot, disabled by default. Switches, removal and errors are per plugin. Reinstall for updates. Limit 256 KiB per script and 20 scripts, subject to the total storage cap. Use trusted code only. See [examples](examples).

Supported worker API:

- Spicetify.Player.data.item with name, uri, artists, duration, isExplicit and metadata when available
- Player.addEventListener and removeEventListener for songchange, onprogress and onplaypause. Progress updates are sampled every five seconds.
- Player.isPlaying(), getProgress(), getDuration(), play(), pause(), togglePlay(), next(), previous()
- Spicetify.showNotification(text) and Spicetify.setAccent("#rrggbb")

Desktop DOM, React, Cosmos, filesystem, network access, package imports and arbitrary desktop API calls are unsupported. Scripts cannot change Spotify's own UI. Settings links to the separate [Morphe patches](https://github.com/spicetify/morphe-patches) for that purpose.

## Build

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

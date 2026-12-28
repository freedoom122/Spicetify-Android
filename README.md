# Spicetify Android 3.0

An independent Android launcher and plugin companion for Spotify’s official web player. Unaffiliated with Spotify and the Spicetify team.

## Listen

Open Spicetify and sign in on [Spotify](https://open.spotify.com/). Choose music using the player’s own controls. No developer account, client ID, notification permission or separate Spotify installation is required to open the player. Your browser handles authentication, cookies and protected audio. Use an up-to-date [supported Android browser](https://support.spotify.com/us/article/web-player-help/) such as Chrome, Samsung Internet or Firefox. Browser and account restrictions still apply.

Spicetify opens an Android Custom Tab on launch. Depending on browser support it may open a normal browser tab. Use the sliders icon or the browser menu item **Spicetify settings** where available, or close the tab to return to the companion. You can turn off automatic opening in settings. Search and Library open links on Spotify’s website. To log out, use Spotify’s web player. Version 3 clears any stored 2.0 API credentials on launch.

## Optional controls

The companion can display and control media exposed by Android. For browser controls, enable the switch in Settings and grant Android notification access. This broad permission is optional. The selected browser may expose media from other tabs. When the switch is off, the optional controls only query the standalone Spotify app session. Browser playback may pause when the tab closes or Android suspends the browser.

Plugins run in the companion while its interface is active. They cannot change Spotify’s website or access the login page. Media callbacks depend on the browser exposing a media session and Android granting access.

## Plugins

Choose **Settings → Install from link** and paste https://github.com/freedoom122/Spicetify-Android to install the sample. Enable it for a cyan accent and song notifications. You can also paste a public GitHub blob link or select a local .js file. Repository discovery looks for root plugin.js, a single JS file, or the first manifest.json main entry. For multiple scripts use individual file links. GitHub API rate limits apply. Branch names containing slashes need a commit link.

Each import stores a local snapshot, disabled by default. Switches, removal and errors are per plugin. Reinstall for updates. Limit 256 KiB per script and 20 scripts, subject to the total storage cap. Use trusted code only. See [examples](examples).

Supported worker API:

- Spicetify.Player.data.item with name, uri, artists, duration, isExplicit and metadata when available
- Player.addEventListener and removeEventListener for songchange, onprogress and onplaypause. Progress updates are sampled every five seconds.
- Player.isPlaying(), getProgress(), getDuration(), play(), pause(), togglePlay(), next(), previous()
- Spicetify.showNotification(text) and Spicetify.setAccent("#rrggbb")

Desktop DOM, React, Cosmos, filesystem, network access, package imports and arbitrary desktop API calls are unsupported. Scripts cannot change Spotify's own UI.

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

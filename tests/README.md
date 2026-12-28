# Android 15 WebView checks

Use a fresh disposable emulator with no signed-in accounts. Build the app per the root README and keep the same build environment and signing key for the probe. Do not install the probe on a personal device. It uses Android instrumentation to run inside the target app.

```bash
bash tests/build.sh
adb install out/Spicetify.apk
adb install out/probe.apk
adb shell am instrument -w com.veyrion.spice.test/.Probe
```

The live check opens the Spotify landing page and login form without submitting credentials. No cookies or account details are printed. It reports whether the form was visible, independently of the plugin checks.

The local check loads a test page in the APK's player WebView. A tap starts a three-second low-volume oscillator and samples the Web Audio graph. The fixture emulates Spotify buttons and track labels so the app's actual adapter, workers and Android bridge can be checked together. The final check uses a synthetic password field on a separate origin to verify the app clears player metadata.

An internal signal does not establish speaker output, successful Spotify authentication, protected playback or compatibility with current Spotify page markup. A passing fixture run is not an end-to-end playback result.

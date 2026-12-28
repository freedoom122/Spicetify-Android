#!/bin/bash
set -eu
rm -rf out/classes
mkdir -p out/classes
java -jar "$ECJ" -1.8 -proc:none -cp "$ANDROID_JAR" -d out/classes *.java
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output out out/classes/com/veyrion/spice/*.class
"$BT/aapt" package -f -M AndroidManifest.xml -S res -A assets -I "$ANDROID_JAR" -F out/raw.apk
(cd out && "$BT/aapt" add raw.apk classes.dex)
"$BT/zipalign" -f 4 out/raw.apk out/aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out out/Spicetify.apk out/aligned.apk
"$BT/apksigner" verify out/Spicetify.apk

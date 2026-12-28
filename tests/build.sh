#!/bin/bash
set -eu
mkdir -p out/probe/classes
java -jar "$ECJ" -1.8 -proc:none -cp "$ANDROID_JAR" -d out/probe/classes tests/Probe.java
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output out/probe out/probe/classes/com/veyrion/spice/test/*.class
"$BT/aapt" package -f -M tests/AndroidManifest.xml -I "$ANDROID_JAR" -F out/probe/raw.apk
(cd out/probe && "$BT/aapt" add raw.apk classes.dex)
"$BT/zipalign" -f 4 out/probe/raw.apk out/probe/aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out out/probe.apk out/probe/aligned.apk
"$BT/apksigner" verify out/probe.apk

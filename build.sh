#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
BT="${BT:-$ANDROID_HOME/build-tools/35.0.0}"
JAR="${JAR:-$ANDROID_HOME/platforms/android-35/android.jar}"
python3 localize.py
mkdir -p out/{classes,dex}
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -A assets -o out/unsigned.apk out/res.zip
javac -source 11 -target 11 -encoding UTF-8 -cp "$JAR" -d out/classes src/de/ttn/stromnetz/*.java
"$BT/d8" --min-api 26 --lib "$JAR" --output out/dex out/classes/de/ttn/stromnetz/*.class
zip -qj out/unsigned.apk out/dex/classes.dex
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out out/TTN-Stromnetz-DE-Live-1.2.apk out/aligned.apk
"$BT/apksigner" verify --verbose out/TTN-Stromnetz-DE-Live-1.2.apk

#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
python3 localize.py
gradle assembleRelease
mkdir -p out
apk=$(find build/outputs/apk/release -name '*-unsigned.apk' -print -quit)
signer="$ANDROID_HOME/build-tools/35.0.0/apksigner"
"$signer" sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out out/TTN-Stromnetz-DE-Live-1.4.apk "$apk"
"$signer" verify --verbose out/TTN-Stromnetz-DE-Live-1.4.apk

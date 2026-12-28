#!/bin/bash
# tsubu-mini: the original v0.1 (classes.dex kept as-is) repackaged as io.github.qbju.tsubu.mini
set -e
cd "$(dirname "$0")"
SDK=${SDK:-${ANDROID_HOME:-$HOME/android-sdk}}; BT=$SDK/build-tools/35.0.0; AJ=$SDK/platforms/android-35/android.jar
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}; J=$JAVA_HOME/bin
PY=${PY:-python3}
rm -rf out; mkdir -p out
$BT/aapt2 compile --dir ../app/res -o out/res.zip
$BT/aapt2 link -I $AJ --manifest AndroidManifest.xml -o out/u.apk out/res.zip --no-version-vectors
zip -q -9 out/u.apk classes.dex
$PY ../app/tools/z.py out/u.apk out/a.apk
$J/java ../app/tools/S.java out/a.apk out/tsubu-mini.apk ${KS:-$HOME/keys/tsubu.jks} ${KSP:-$HOME/keys/tsubu.pass} ${KA:-tsubu}
$BT/apksigner verify out/tsubu-mini.apk
ls -l out/tsubu-mini.apk

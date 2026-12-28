#!/bin/bash
# fat-tsubu: the same app (app/out/dex/classes.dex, so build app first) with a 1024 px film-grain PNG icon
# that weighs ~50x more than the whole normal APK. Package io.github.qbju.tsubu.fat, so it installs beside tsubu.
set -e
cd "$(dirname "$0")"
SDK=${SDK:-${ANDROID_HOME:-$HOME/android-sdk}}; BT=$SDK/build-tools/35.0.0; AJ=$SDK/platforms/android-35/android.jar
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}; J=$JAVA_HOME/bin
PY=${PY:-python3}
sed -i -E "s/versionCode=\"[0-9]+\" android:versionName=\"[^\"]*\"/$(grep -oE 'versionCode="[0-9]+" android:versionName="[^"]*' ../app/AndroidManifest.xml)-fat\"/" AndroidManifest.xml
rm -rf out; mkdir -p out
$BT/aapt2 compile --no-crunch --dir res -o out/res.zip
$BT/aapt2 link -I $AJ --manifest AndroidManifest.xml -A ../app/assets -o out/u.apk out/res.zip --no-version-vectors
(cd ../app/out/dex && zip -q -9 ../../../fat/out/u.apk classes.dex)
$PY ../app/tools/z.py out/u.apk out/a.apk
$J/java ../app/tools/S.java out/a.apk out/fat-tsubu.apk ${KS:-$HOME/keys/tsubu.jks} ${KSP:-$HOME/keys/tsubu.pass} ${KA:-tsubu}
$BT/apksigner verify out/fat-tsubu.apk
unzip -lv out/fat-tsubu.apk | grep -E 'ic.png|classes.dex'
ls -l out/fat-tsubu.apk

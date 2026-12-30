#!/bin/bash
# tsubu: Gradle-free build (aapt2 + javac + R8 + zopfli repack + own v2 signer)
# env: SDK (default $ANDROID_HOME or ~/android-sdk), KS / KSP (keystore + password file), KA (alias, default tsubu), PY (python with zopfli)
set -e
cd "$(dirname "$0")"
SDK=${SDK:-${ANDROID_HOME:-$HOME/android-sdk}}; BT=$SDK/build-tools/35.0.0; AJ=$SDK/platforms/android-35/android.jar
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}; J=$JAVA_HOME/bin
PY=${PY:-python3}
rm -rf out; mkdir -p out/c out/dex
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -I $AJ --manifest AndroidManifest.xml -o out/base.apk out/res.zip --no-version-vectors --no-compile-sdk-metadata
$PY tools/h.py assets out/gen
$J/javac -nowarn -g:none -encoding UTF-8 -source 8 -target 8 -bootclasspath $AJ -d out/c $(find src ../core/src out/gen -name '*.java')
(cd out/c && $J/jar cf ../c.jar .)
$J/java -cp $BT/lib/d8.jar com.android.tools.r8.R8 --release --min-api 24 --lib $AJ --pg-conf proguard.pro --output out/dex out/c.jar
cp out/base.apk out/u.apk; (cd out/dex && zip -q -9 ../u.apk classes.dex)
$PY tools/z.py out/u.apk out/a.apk && $BT/zipalign -c 4 out/a.apk
$J/java tools/S.java out/a.apk out/tsubu.apk ${KS:-$HOME/keys/tsubu.jks} ${KSP:-$HOME/keys/tsubu.pass} ${KA:-tsubu}
$BT/apksigner verify out/tsubu.apk
ls -l out/tsubu.apk

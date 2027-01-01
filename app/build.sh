#!/bin/bash
# tsubu: Gradle-free build (aapt2 + javac + R8 + zopfli repack + own v2 signer)
# env: SDK (default $ANDROID_HOME or ~/android-sdk), KS / KSP (keystore + password file), KA (alias, default tsubu), PY (python with zopfli)
#      PLUS=1: tsubu+ (io.github.qbju.tsubu.plus, with Usenet, no size goal) into out-plus/ instead of out/
set -e
cd "$(dirname "$0")"
O=out${PLUS:+-plus}
SDK=${SDK:-${ANDROID_HOME:-$HOME/android-sdk}}; BT=$SDK/build-tools/35.0.0; AJ=$SDK/platforms/android-35/android.jar
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}; J=$JAVA_HOME/bin
PY=${PY:-python3}
rm -rf $O; mkdir -p $O/c $O/dex $O/gen/t/c
# the variant: Usenet only in tsubu+, and its schemes only in its manifest
N=${PLUS:+true}; printf 'package t.c;\npublic final class V { private V() { }\n    public static final boolean NEWS = %s;\n    public static final boolean TR = %s;\n}\n' ${N:-false} ${N:-false} > $O/gen/t/c/V.java
if [ -n "$PLUS" ]; then sed 's/package="io.github.qbju.tsubu"/package="io.github.qbju.tsubu.plus"/; s/android:label="tsubu"/android:label="tsubu+"/; s/android:allowBackup="false"/& android:usesCleartextTraffic="true"/' AndroidManifest.xml
else sed 's#<data android:scheme="nntp"/><data android:scheme="news"/><data android:scheme="nntps"/>##' AndroidManifest.xml; fi > $O/m.xml
$BT/aapt2 compile --dir res -o $O/res.zip
$BT/aapt2 link -I $AJ --manifest $O/m.xml -o $O/base.apk $O/res.zip --no-version-vectors --no-compile-sdk-metadata
$PY tools/h.py assets $O/gen
$J/javac -nowarn -g:none -encoding UTF-8 -source 8 -target 8 -bootclasspath $AJ -d $O/c $(find src ../core/src $O/gen -name '*.java' ! -path '../core/src/t/c/V.java')
(cd $O/c && $J/jar cf ../c.jar .)
$J/java -cp $BT/lib/d8.jar com.android.tools.r8.R8 --release --min-api 24 --lib $AJ --pg-conf proguard.pro --output $O/dex $O/c.jar
cp $O/base.apk $O/u.apk; (cd $O/dex && zip -q -9 ../u.apk classes.dex)
$PY tools/z.py $O/u.apk $O/a.apk && $BT/zipalign -c 4 $O/a.apk
$J/java tools/S.java $O/a.apk $O/tsubu.apk ${KS:-$HOME/keys/tsubu.jks} ${KSP:-$HOME/keys/tsubu.pass} ${KA:-tsubu}
$BT/apksigner verify $O/tsubu.apk
ls -l $O/tsubu.apk

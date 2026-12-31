#!/bin/bash
# Android UI tests (bookmarks, colours, identities, navigation, settings) on a running emulator. They ERASE the app's data on that device.
# The app is built here without R8, so the test can see its classes, and signed with a throw-away key.
# needs openssl; env: SDK (default $ANDROID_HOME or ~/android-sdk), build-tools 35.0.0 + platform android-35, JDK 21
set -e
cd "$(dirname "$0")"
SDK=${SDK:-${ANDROID_HOME:-$HOME/android-sdk}}; BT=$SDK/build-tools/35.0.0; AJ=$SDK/platforms/android-35/android.jar
J=${JAVA_HOME:+$JAVA_HOME/bin/}
APP=../../app
O=out
rm -rf $O; mkdir -p $O/app $O/test $O/dex-app $O/dex-test
BOOT=$AJ:$BT/core-lambda-stubs.jar

$BT/aapt2 compile --dir $APP/res -o $O/res.zip
$BT/aapt2 link -I $AJ --manifest $APP/AndroidManifest.xml -o $O/app.unsigned.apk $O/res.zip
python3 $APP/tools/h.py $APP/assets $O/gen
${J}javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $BOOT -d $O/app $(find $APP/src ../../core/src $O/gen -name '*.java')
${J}jar cf $O/app.jar -C $O/app .
$BT/d8 --min-api 24 --lib $AJ --output $O/dex-app $O/app.jar
(cd $O/dex-app && zip -q ../app.unsigned.apk classes*.dex)

# throw-away keys for the identity tests, made fresh on every run (none is stored in the repository)
K=$O/keys; mkdir -p $K $O/gen/t/s
cert() { openssl req -x509 -newkey "$2" -pkeyopt "$3" -nodes -keyout $K/$1.key -out $K/$1.crt -days 2 -subj /CN=$4 2>/dev/null; }
cert ec ec ec_paramgen_curve:prime256v1 imported
cert rsa rsa rsa_keygen_bits:2048 imported
cert server ec ec_paramgen_curve:prime256v1 server
openssl ec -in $K/ec.key -out $K/sec1.key 2>/dev/null
openssl rsa -in $K/rsa.key -traditional -out $K/pkcs1.key 2>/dev/null
java_string() { cat "$@" | sed 's/.*/"&\\n"/' | paste -sd+ -; }
{
  echo 'package t.s;'
  echo 'final class Pem {'
  echo "  static final String EC = $(java_string $K/ec.crt $K/ec.key);"
  echo "  static final String SEC1 = $(java_string $K/ec.crt $K/sec1.key);"
  echo "  static final String RSA = $(java_string $K/rsa.crt $K/rsa.key);"
  echo "  static final String PKCS1 = $(java_string $K/rsa.crt $K/pkcs1.key);"
  echo "  static final String SERVER = $(java_string $K/server.crt $K/server.key);"
  echo '}'
} > $O/gen/t/s/Pem.java

$BT/aapt2 link -I $AJ --manifest AndroidManifest.xml -o $O/test.unsigned.apk
${J}javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $BOOT -cp $O/app.jar -d $O/test t/s/*.java $O/gen/t/s/Pem.java
${J}jar cf $O/test.jar -C $O/test .
$BT/d8 --min-api 24 --lib $AJ --classpath $O/app.jar --output $O/dex-test $O/test.jar
(cd $O/dex-test && zip -q ../test.unsigned.apk classes*.dex)

${J}keytool -genkeypair -keystore $O/debug.p12 -storetype PKCS12 -storepass android -alias d -keyalg RSA -keysize 2048 -dname CN=debug -validity 2 >/dev/null 2>&1
for n in app test; do
  $BT/zipalign -f 4 $O/$n.unsigned.apk $O/$n.aligned.apk
  $BT/apksigner sign --ks $O/debug.p12 --ks-pass pass:android --out $O/$n.apk $O/$n.aligned.apk
done

# never wipe a real phone by accident
# ro.boot.qemu on newer images, ro.kernel.qemu on old ones (API 24)
Q=$(adb shell 'getprop ro.boot.qemu; getprop ro.kernel.qemu' | tr -d '\r')
if ! echo "$Q" | grep -qx 1 && [ "$TSUBU_WIPE" != 1 ]; then
  echo "not an emulator: these tests uninstall tsubu and its bookmarks. Set TSUBU_WIPE=1 to go on." >&2; exit 1
fi
# a release build of tsubu has another signature, so it cannot be updated in place
adb uninstall io.github.qbju.tsubu >/dev/null 2>&1 && echo "removed the installed tsubu" || true
adb install $O/app.apk
adb install -r $O/test.apk
# am instrument exits 0 even when tests fail: look for the marker
adb shell am instrument -w io.github.qbju.tsubu.test/t.s.UiTest | tee $O/result.txt
grep -q TSUBU_UI_OK $O/result.txt

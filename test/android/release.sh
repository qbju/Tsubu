#!/bin/bash
# The release APK as users get it (R8, zopfli, build marker and debug info removed from the dex) must install and start.
set -e
cd "$(dirname "$0")/../.."
P=io.github.qbju.tsubu
adb uninstall $P > /dev/null 2>&1 || true
adb install -r app/out/tsubu.apk
adb logcat -c
adb shell am start -W -n $P/t.s.M
sleep 8
pid=$(adb shell pidof $P | tr -d '\r')
if [ -z "$pid" ] || adb logcat -d | grep -E "FATAL EXCEPTION|VerifyError|ClassNotFound|Rejecting re-init|dex file .* is invalid"; then
  echo "release APK did not start" >&2; adb logcat -d | tail -60; exit 1
fi
echo "release APK running (pid $pid)"
adb uninstall $P > /dev/null

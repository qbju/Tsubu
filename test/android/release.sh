#!/bin/bash
# The release APKs as users get them (R8, zopfli, build marker and debug info removed from the dex) must install and start:
# tsubu (app/out) and tsubu+ (app/out-plus).
set -e
cd "$(dirname "$0")/../.."
for v in out:io.github.qbju.tsubu out-plus:io.github.qbju.tsubu.plus; do
  O=${v%%:*}; P=${v#*:}
  [ -f app/$O/tsubu.apk ] || continue
  adb uninstall $P > /dev/null 2>&1 || true
  adb install -r app/$O/tsubu.apk
  adb logcat -c || true   # API 24 sometimes fails to clear the system log
  adb shell am start -W -n $P/t.s.M
  sleep 8
  pid=$(adb shell pidof $P | tr -d '\r')
  if [ -z "$pid" ] || adb logcat -d | grep -E "FATAL EXCEPTION|VerifyError|ClassNotFound|Rejecting re-init|dex file .* is invalid"; then
    echo "$P did not start" >&2; adb logcat -d | tail -60; exit 1
  fi
  echo "$P running (pid $pid)"
  adb uninstall $P > /dev/null
done

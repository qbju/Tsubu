#!/bin/bash
# tsubu desktop: core (t.c) + Swing window (t.d) -> out/tsubu.jar (Java 11+)
# Shrunk with R8 (class files) and zopfli when the Android SDK and PY (python with zopfli) are there; a plain jar otherwise.
set -e
cd "$(dirname "$0")"
J=${JAVA_HOME:+$JAVA_HOME/bin/}
SDK=${SDK:-${ANDROID_HOME:-$HOME/android-sdk}}; R8=$SDK/build-tools/35.0.0/lib/d8.jar
PY=${PY:-python3}
rm -rf out; mkdir -p out/c out/r
${J}javac -nowarn -g:none --release 11 -d out/c $(find src ../core/src -name '*.java')
if [ -f "$R8" ]; then
  (cd out/c && ${J}jar cf ../c.jar .)
  JH=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(which java)")")")}
  ${J}java -cp "$R8" com.android.tools.r8.R8 --classfile --release --lib "$JH" --pg-conf r8.pro --output out/r.jar out/c.jar
  (cd out/r && ${J}jar xf ../r.jar && rm -rf META-INF)
  C=out/r
else C=out/c; fi
cp ../app/assets/home.gmi ../app/assets/home.gmi.style $C/
# one solid stream for all classes + a tiny loader (Z) that reads it
mkdir -p out/b && ${J}javac -nowarn -g:none --release 11 -d out/b boot/Z.java
$PY tools/solid.py $C out/b/Z.class out/s.jar
if $PY -c 'import zopfli' 2>/dev/null; then $PY ../app/tools/z.py out/s.jar out/tsubu.jar; else cp out/s.jar out/tsubu.jar; fi
ls -l out/tsubu.jar

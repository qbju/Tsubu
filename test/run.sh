#!/bin/bash
# tsubu tests on the JVM: core (t.c) and the desktop window (t.d). No Gradle.
# usage: ./test/run.sh [core|desktop|all]
# needs JDK 21, openssl and the JUnit 5 console jar (Ubuntu: apt install junit5), or set JUNIT=/path/to/jar
# the desktop tests need a display (on a server: xvfb-run -a ./test/run.sh)
set -e
cd "$(dirname "$0")/.."
J=${JAVA_HOME:+$JAVA_HOME/bin/}
JUNIT=${JUNIT:-/usr/share/java/junit-platform-console-standalone.jar}
[ -f "$JUNIT" ] || { echo "JUnit console jar not found: set JUNIT=/path/to/jar" >&2; exit 1; }
WHAT=${1:-all}
O=test/out
rm -rf $O; mkdir -p $O
fail=0

run() { # name, sources...
  local n=$1; shift
  mkdir -p $O/$n $O/home-$n
  ${J}javac -nowarn -encoding UTF-8 --release 11 -cp "$JUNIT" -d $O/$n "$@"
  cp app/assets/home.gmi app/assets/home.gmi.style $O/$n/
  ${J}java -Duser.home="$PWD/$O/home-$n" -jar "$JUNIT" -cp $O/$n --scan-classpath --fail-if-no-tests \
    --reports-dir=$O/reports-$n --disable-banner || fail=1
}

if [ $WHAT = core ] || [ $WHAT = all ]; then run core core/src/t/c/*.java test/core/t/c/*.java; fi
if [ $WHAT = desktop ] || [ $WHAT = all ]; then run desktop core/src/t/c/*.java desktop/src/t/d/*.java test/core/t/c/Fake.java test/desktop/t/d/*.java; fi
exit $fail

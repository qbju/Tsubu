#!/bin/bash
# tsubu desktop: core (t.c) + Swing window (t.d) -> out/tsubu.jar (Java 11+)
set -e
cd "$(dirname "$0")"
J=${JAVA_HOME:+$JAVA_HOME/bin/}
rm -rf out; mkdir -p out/c
${J}javac -nowarn --release 11 -d out/c $(find src ../core/src -name '*.java')
cp ../app/assets/home.gmi ../app/assets/home.gmi.style out/c/
printf 'Main-Class: t.d.Main\n' > out/m.txt
${J}jar cfm out/tsubu.jar out/m.txt -C out/c .
ls -l out/tsubu.jar

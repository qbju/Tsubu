#!/bin/bash
# tsubu desktop-lite: core (t.c) + Ids + Lib -> libtsubu (GraalVM native-image --shared), FLTK window -> tsubu-lite
# env: GRAAL (GraalVM 25 home; default GRAALVM_HOME or JAVA_HOME), FLTK_DIR (FLTK install prefix; default: system fltk-config)
# Linux and macOS use bash + cc; Windows runs under Git Bash with the MSVC environment loaded (cl, link).
set -e
cd "$(dirname "$0")"
GRAAL=${GRAAL:-${GRAALVM_HOME:-$JAVA_HOME}}
case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) OS=win;; Darwin) OS=mac;; *) OS=linux;; esac
rm -rf out; mkdir -p out/c out/bin
"$GRAAL/bin/javac" -nowarn -g:source -d out/c $(find java ../core/src -name '*.java') ../desktop/src/t/d/Ids.java
cp ../app/assets/home.gmi ../app/assets/home.gmi.style out/c/
mkdir -p out/c/META-INF/native-image/tsubu
echo '{"resources":[{"glob":"home.gmi"},{"glob":"home.gmi.style"}]}' > out/c/META-INF/native-image/tsubu/reachability-metadata.json
NI="$GRAAL/bin/native-image"; [ $OS = win ] && NI="$NI.cmd"
(cd out && "$NI" --shared -cp c -o libtsubu -Os --gc=serial -R:MaxHeapSize=48m \
  -H:+UnlockExperimentalVMOptions -H:-ForeignAPISupport --no-fallback --silent)
FC=${FLTK_DIR:+$FLTK_DIR/bin/}fltk-config
case $OS in
  linux)
    c++ -O2 -std=c++17 -o out/tsubu-lite ui/main.cpp -Iout -Lout -ltsubu $($FC --cxxflags) $($FC --ldflags) -Wl,-rpath,'$ORIGIN' -lpthread
    strip out/tsubu-lite out/libtsubu.so
    cp out/libtsubu.so out/tsubu-lite out/bin/ ;;
  mac)
    install_name_tool -id @rpath/libtsubu.dylib out/libtsubu.dylib
    c++ -O2 -std=c++17 -o out/tsubu-lite ui/main.cpp -Iout -Lout -ltsubu $($FC --cxxflags) $($FC --ldflags) -Wl,-rpath,@executable_path
    strip out/tsubu-lite
    cp out/libtsubu.dylib out/tsubu-lite out/bin/ ;;
  win)
    cl -nologo -O2 -EHsc -std:c++17 -MD -DWIN32 -Iout -I"$FLTK_DIR/include" ui/main.cpp -Fe:out/tsubu-lite.exe -Fo:out/ \
      -link -SUBSYSTEM:WINDOWS -ENTRY:mainCRTStartup out/libtsubu.lib "$FLTK_DIR/lib/fltk.lib" \
      user32.lib gdi32.lib ole32.lib oleaut32.lib uuid.lib comctl32.lib comdlg32.lib shell32.lib advapi32.lib ws2_32.lib winspool.lib gdiplus.lib imm32.lib
    cp out/libtsubu.dll out/tsubu-lite.exe out/bin/ ;;
esac
ls -l out/bin

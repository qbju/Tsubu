# Developing tsubu

## Layout

- `core/src/t/c/` pure Java, shared by every build
  - `Net.java` every protocol on the wire, TOFU hooks, Gemstyle lookup; the host app answers its prompts
  - `Irc.java` IRC client (keepalive, reconnect)
  - `Old.java` DICT (RFC 2229) and NNTP/Usenet
  - `Util.java` URLs, the shared line layer, Gopher menu parser, Gemstyle parsing, base64/PEM helpers
- `app/` Android, one Activity split into layers, each building on the one before
  - `B.java` shared state, prefs, helpers, TOFU trust manager
  - `N.java` hooks core's `Net` up to Android (prefs, AndroidKeyStore client certs, about: pages, Misfin)
  - `R.java` rendering: gemtext, gopher menus, nex dirs, ANSI, Gemstyle, images
  - `U.java` settings, find, identities, input, upload, menus
  - `M.java` the Activity: lifecycle, tabs, navigation, IRC tabs
  - `D.java` one small class for every dialog and UI hop (`k` says what, `a` holds its values)
  - `T.java` tab state, `L.java` link span, `K.java` client-certificate key manager
  - `assets/home.gmi` + `home.gmi.style` the built-in home page and its Gemstyle (compiled into the app by `tools/h.py`)
  - `tools/z.py` zopfli repack (resources.arsc stays stored and aligned), `tools/S.java` minimal v2 signer (ECDSA P-256, no 4 KB padding)
- `desktop/` Swing window (`t/d/Main.java`, client certificates in `Ids.java`), R8 + solid zopfli stream with a tiny loader in `boot/Z.java`
- `site/` the tsubu.surge.sh page; CI drops the downloads in at build time
- `sizes.md` APK size per version

## Build

Android needs build-tools 35.0.0, platform android-35, JDK 21 and Python with `zopfli`.

```
pip install zopfli
KS=path/to/tsubu.jks KSP=path/to/tsubu.pass ./app/build.sh    # app/out/tsubu.apk
PLUS=1 KS=... KSP=... ./app/build.sh                           # app/out-plus/tsubu.apk: tsubu+ (io.github.qbju.tsubu.plus, with Usenet; core/src/t/c/V.java is replaced by the build)
./desktop/build.sh                                             # desktop/out/tsubu.jar
```

Bump `versionCode` / `versionName` in `app/AndroidManifest.xml` for each release.

## Tests

```
sudo apt install junit5 xvfb        # the JUnit console jar; or set JUNIT=/path/to/jar
xvfb-run -a ./test/run.sh           # core + desktop (core alone needs no display: ./test/run.sh core)
./test/android/run.sh               # Android UI on an emulator (erases tsubu's data there)
```

- `test/core/` every protocol, live streaming, TOFU and client certificates, IRC, against servers on 127.0.0.1 (ports are random, except 1965 for the TLS case of `text://`)
- `test/desktop/` bookmarks, colours, identities, rendering, navigation and settings of the Swing window
- `test/android/` bookmarks, colours, identities, navigation and settings on Android, with a bare `Instrumentation` (no AndroidX)

`.github/workflows/test.yml` runs all of them on every push to `main` and on pull requests.

## CI

`.github/workflows/build.yml` runs on every push to `main`: builds the APK, tsubu-mini and fat-tsubu (from their branches) and the desktop jar, publishes `site/` to tsubu.surge.sh, and creates or refreshes the GitHub release `v<versionName>` with SHA256SUMS. Pushing `lite` builds the lite zips and adds them to the same release.

Secrets: `KEYSTORE_B64`, `KEYSTORE_PASS`, `SURGE_LOGIN`, `SURGE_TOKEN`. Without `KEYSTORE_B64` it builds with a throwaway key and does not publish.

## Size rules

No AndroidX, no layout XML, few classes, one listener class for dialogs, shared core code, R8, zopfli, v2 signing only. New features need size cuts first to stay under 50 KB (counted in KiB: 51,200 bytes; sizes shown are KiB rounded up).


## Gemini capsule (sr.ht pages)

`capsule/*.gmi` is published by build.yml to gemini://qbju.srht.site/tsubu/ together with the APK, mini APK and desktop jar. `{V}` and `{KB}` in the .gmi files are filled in by CI. Needs the GitHub secret `SRHT_PAGES_TOKEN` (a meta.sr.ht personal access token limited to pages.sr.ht PAGES:RW); without it the step is skipped.

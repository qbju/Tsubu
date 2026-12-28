# tsubu

A tiny all-in-one smolnet browser for Android. The APK is about 34 KB.

Protocols: Gemini (TOFU, client certificates, Titan upload, Gemstyle), Gopher and Gopher+, Spartan, Nex, Finger, Guppy, Misfin.
Tabs, bookmarks, history, feed subscriptions, find in page, inline images. Android 7.0+, internet permission only.

Site and download: https://tsubu.surge.sh

## Layout

- `core/` shared by both apps, pure Java: `t/c/Net.java` (every protocol on the wire, TOFU, Gemstyle lookup; the app answers its prompts) and `t/c/Util.java` (URLs, Gemstyle parsing).
- `desktop/` tsubu for Linux, Windows and macOS: core + a small Swing window, built into `tsubu.jar` (`./desktop/build.sh`, run with `java -jar`).
- `lite/` tsubu desktop-lite: the same core compiled by GraalVM native-image into `libtsubu` (`java/t/l/Lib.java` exposes `tsubu_call`), drawn by a small FLTK window (`ui/main.cpp`). No JVM, no AWT: about 35 to 45 MB of memory instead of about 90. Built for Linux, Windows and macOS by `.github/workflows/lite.yml`.
- `app/` tsubu for Android in plain Java, no AndroidX, no Gradle. One Activity split into layers, each building on the one before:
  - `B.java` shared state, prefs, small helpers, TOFU trust manager
  - `N.java` hooks core's `Net` up to Android (dialogs, prefs, AndroidKeyStore client certs, about: pages)
  - `R.java` rendering: gemtext, gopher menus, nex dirs, ANSI, Gemstyle, images
  - `U.java` dialogs and menus: settings, find, identities, input, upload, save
  - `M.java` the Activity: lifecycle, tabs, navigation
  - `T.java` tab state, `L.java` link span, `K.java` client-certificate key manager
- `app/assets/home.gmi` + `home.gmi.style` the built-in home page and its Gemstyle.
- `app/tools/z.py` repacks the APK with zopfli (resources.arsc stays stored and 4-byte aligned).
- `app/tools/S.java` a minimal APK Signature Scheme v2 signer (ECDSA P-256) that skips apksigner's 4 KB padding.
- `fat/` fat-tsubu: the same app with a 1024 px film-grain PNG icon (1.6 MB) that outweighs the whole normal APK about fifty times over. A joke; it installs next to tsubu.
- `mini/` tsubu-mini: the very first v0.1 (`classes.dex` kept as built) under its own package, so it installs next to tsubu.
- `site/` the tsubu.surge.sh page. The workflow drops the APKs in at build time.
- `sizes.md` APK size per version.

## Build

Needs Android build-tools 35.0.0, platform android-35, JDK 21, Python with `zopfli`.

```
pip install zopfli
KS=path/to/tsubu.jks KSP=path/to/tsubu.pass ./app/build.sh    # app/out/tsubu.apk
KS=... KSP=... ./mini/build.sh                                # mini/out/tsubu-mini.apk
KS=... KSP=... ./fat/build.sh                                 # fat/out/fat-tsubu.apk (after app/build.sh)
```

## CI

`.github/workflows/build.yml` builds both APKs and the desktop jar on every push to `main` and publishes `site/` to tsubu.surge.sh.
Repository secrets: `KEYSTORE_B64`, `KEYSTORE_PASS`, `SURGE_LOGIN`, `SURGE_TOKEN`.
Without `KEYSTORE_B64` it still builds (with a throwaway key) but does not publish.

## License

MIT

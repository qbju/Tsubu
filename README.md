# tsubu

[English](README.md) · [日本語](README.ja.md)

A tiny all-in-one smolnet browser. The Android APK is under 50 KB (v0.33: 47,896 bytes), with a desktop build for Linux, Windows and macOS sharing the same network code.

Site and downloads: https://tsubu.surge.sh · Releases: see the GitHub Releases page (`v<version>` tags).

## Protocols

| Scheme | Port | Notes |
| --- | --- | --- |
| `gemini://` | 1965 | TLS with TOFU pinning, input prompts, redirects (smolnet only), client certificates (create or PEM import), Gemstyle |
| `titan://` | 1965 | upload text to a Gemini server |
| `scroll://` | 5699 | Gemini's sibling: TLS + TOFU, asks for `ja,en`, metadata lines skipped, `=:` prompt links |
| `gopher://` | 70 | menus, text, type 7 search, Gopher+ forms (ASK) |
| `spartan://` | 300 | `=:` input links and direct input |
| `nex://` | 1900 | directory listings |
| `finger://` | 79 | user plans |
| `guppy://` | 6775/udp | chunked transfer with acks |
| `misfin://` | 1958 | send Gemini-style mail (needs an identity) |
| `irc://` `ircs://` | 6667 / 6697 | `irc://[nick@]host[:port]/channel`, opens as a chat tab; TLS pinned like Gemini |
| `dict://` | 2628 | look up a word; suggests close matches when nothing is found |
| `nntp://` `news://` `nntps://` `snews://` | 119 / 563 | Usenet groups, overviews and articles, read only (MIME, ISO-2022-JP) |

`mailto:`, `tel:`, `xmpp:`, `magnet:` and web links are handed to the system.

## Features

- Tabs (restored on restart), back/forward with page cache, long-press history, reload
- Bookmarks, history, feed subscriptions (gemsub), find in page
- Inline images, ANSI colours, preformatted text, infinite-scroll rendering of long pages
- Gemstyle support, fonts, light/dark themes, accent colours
- Long-press link menu, input dialogs, identity manager, pinned-certificate list
- Android 7.0+ (minSdk 24), INTERNET permission only, no AndroidX, no Gradle

## Downloads

| Build | Where | Notes |
| --- | --- | --- |
| tsubu (Android) | `main` → site + release | the main app |
| tsubu-desktop.jar | `main` → site + release | `java -jar tsubu-desktop.jar` (Java 11+), Swing UI, same features |
| tsubu-lite | `lite` branch → release zips | core as a GraalVM native-image library + FLTK window, per OS |
| tsubu-mini | `mini` branch | the original v0.1, kept as a separate package |
| fat-tsubu | `fat` branch | a joke build with a 1.6 MB icon |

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
  - `assets/home.gmi` + `home.gmi.style` the built-in home page and its Gemstyle
  - `tools/z.py` zopfli repack (resources.arsc stays stored and aligned), `tools/S.java` minimal v2 signer (ECDSA P-256, no 4 KB padding)
- `desktop/` Swing window (`t/d/Main.java`, client certificates in `Ids.java`), R8 + solid zopfli stream with a tiny loader in `boot/Z.java`
- `site/` the tsubu.surge.sh page; CI drops the downloads in at build time
- `sizes.md` APK size per version

## Build

Android needs build-tools 35.0.0, platform android-35, JDK 21 and Python with `zopfli`.

```
pip install zopfli
KS=path/to/tsubu.jks KSP=path/to/tsubu.pass ./app/build.sh    # app/out/tsubu.apk
./desktop/build.sh                                             # desktop/out/tsubu.jar
```

Bump `versionCode` / `versionName` in `app/AndroidManifest.xml` for each release.

## CI

`.github/workflows/build.yml` runs on every push to `main`: builds the APK, tsubu-mini and fat-tsubu (from their branches) and the desktop jar, publishes `site/` to tsubu.surge.sh, and creates or refreshes the GitHub release `v<versionName>` with SHA256SUMS. Pushing `lite` builds the lite zips and adds them to the same release.

Secrets: `KEYSTORE_B64`, `KEYSTORE_PASS`, `SURGE_LOGIN`, `SURGE_TOKEN`. Without `KEYSTORE_B64` it builds with a throwaway key and does not publish.

## Size rules

No AndroidX, no layout XML, few classes, one listener class for dialogs, shared core code, R8, zopfli, v2 signing only. New features need size cuts first to stay under 50 KB.

## License

MIT

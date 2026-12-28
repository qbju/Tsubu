# tsubu

A tiny all-in-one smolnet browser for Android. The APK is about 34 KB.

Protocols: Gemini (TOFU, client certificates, Titan upload, Gemstyle), Gopher and Gopher+, Spartan, Nex, Finger, Guppy, Misfin.
Tabs, bookmarks, history, feed subscriptions, find in page, inline images. Android 7.0+, internet permission only.

Site and download: https://tsubu.surge.sh

## Layout

- `app/` tsubu itself: one Activity in plain Java (`src/t/s/M.java`), no AndroidX, no Gradle.
- `app/tools/z.py` repacks the APK with zopfli (resources.arsc stays stored and 4-byte aligned).
- `app/tools/S.java` a minimal APK Signature Scheme v2 signer (ECDSA P-256) that skips apksigner's 4 KB padding.
- `mini/` tsubu-mini: the very first v0.1 (`classes.dex` kept as built) under its own package, so it installs next to tsubu.
- `site/` the tsubu.surge.sh page. The workflow drops the APKs in at build time.
- `sizes.md` APK size per version.

## Build

Needs Android build-tools 35.0.0, platform android-35, JDK 21, Python with `zopfli`.

```
pip install zopfli
KS=path/to/tsubu.jks KSP=path/to/tsubu.pass ./app/build.sh    # app/out/tsubu.apk
KS=... KSP=... ./mini/build.sh                                # mini/out/tsubu-mini.apk
```

## CI

`.github/workflows/build.yml` builds both APKs on every push to `main` and publishes `site/` to tsubu.surge.sh.
Repository secrets: `KEYSTORE_B64`, `KEYSTORE_PASS`, `SURGE_LOGIN`, `SURGE_TOKEN`.
Without `KEYSTORE_B64` it still builds (with a throwaway key) but does not publish.

## License

MIT

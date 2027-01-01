# tsubu APK size log

| date | ver | APK bytes | note |
|---|---|---|---|
| 2026-12-27 | 0.1 (vc1) | 16,677 | first build, R8, v2-only EC sig |
| 2026-12-27 | 0.2 (vc2) | 20,773 | tabs (strip, long-press link = new tab, persisted), day/night palette, rounded bar, progress |
| 2026-12-27 | 0.3 (vc3) | 20,773 | monospace auto-fit (widest line ≤90 cols fits screen), keyboard hidden on start; first emulator run (API 24) — all 5 protocols OK |
| 2026-12-27 | 0.4 (vc4) | 20,773 | ANSI colours (16/256/truecolor), external-link confirm dialog, input dialog Enter submits + auto keyboard, unknown text-like mime shown, light palette contrast (dex 25.6K; APK size unchanged due to sig-block padding) |
| 2026-12-28 | 0.5 (vc5) | 24,869 | Gemstyle 0.1.0 (colours/bg/family/weight/slant/size/align/line-spacing, style= meta, page→folder/root lookup, cache), ⚙ settings (font size, theme, accent, Gemstyle toggle, TOFU pin list) |
| 2026-12-28 | 0.6 (vc6) | 33,061 | ⋯ menu: bookmarks, history, gemlog feeds, find in page, Titan text upload, client-cert identities (AndroidKeyStore), inline images, image pages |
| 2026-12-28 | 0.7 (vc7) | 37,157 | Guppy (UDP), Misfin B send (with imported PEM identity), PEM identity import (PKCS8/PKCS1/SEC1-P256), save page to file (SAF), share link, home page setting, bookmarks on about:home |
| 2026-12-28 | 0.8 (vc8) | 37,157 | Gopher+ (+/? markers, ⓘ attributes via \t!, +ASK forms, +-1/+-2/+N/-- headers) and richer gopher menus (type glyphs, inline g/I/p images, binary → save, telnet external, error lines); dex 56,108 raw (APK size unchanged by sig padding) |
| 2026-12-28 | 0.9 (vc9) | 37,157 | Spartan: =: URLs remembered → direct open prompts; empty response without data → "Empty page. Send input?" prompt |
| 2026-12-28 | 0.10 (vc10) | 41,253 | ‹ › ☆ in address-bar row + per-tab forward stack; full-screen Settings page; trimmed ⋯ menu; render: simple line breaking/no hyphenation, 120k-char chunks with Show more; mono shrink floor follows font size |
| 2026-12-28 | 0.11 (vc11) | 41,253 | infinite scroll: first 12k chars, auto-append 24k-char chunks (cut at newline) when within 3 screens of bottom; no Show more link |
| 2026-12-28 | 0.12 (vc12) | 41253 | Settings page pads for status/nav bar insets (Android 15 edge-to-edge), larger header |
| 2026-12-28 | 0.13 (vc13) | 41253 | first load faster: Gemstyle fetched after first paint (restyle async), SSLContext cached per identity alias (TLS session resumption), AndroidKeyStore loaded once |
| 2026-12-28 | 0.14 (vc14) | 41253 | Gemstyle fetched only when declared (meta style= or "=> x.gmi.style" link line) by default; setting "Fetch Gemstyle: Only when declared / Also look for it" (pref gsm) |
| 2026-12-28 | 0.15 (vc15) | 41253 | about:home in gemtext + ASCII art + built-in Gemstyle; emoji-proof glyphs (U+FE0E); pre fit 4% safety margin |
| 2026-12-28 | 0.16 (vc16) | 33883 | own v2 signer tools/S.java (no 4 KB verity padding) + zopfli repack tools/z.py; no code change. tsubu-mini re-signed: 16,677 → 11,277 |
| 2026-12-28 | 0.17 (vc17) | ~34,5xx | M.java split into B/N/R/U/M + T/L/K; home page as assets/home.gmi + home.gmi.style (+~630 B for the two asset entries) |
| 2026-12-28 | 0.18 (vc18) | 34,806 | wire moved to core/ (t.c.Net, t.c.Util) shared with desktop; desktop tsubu.jar 23,610 B |
| 2026-12-30 | 0.35 (vc35) | 47865 | text:// (v0.34) + home page compiled into H.java (no assets) |
| 2026-12-30 | 0.36 (vc36) | 48144 | v0.36: Kepler (kepler:// plain on 2009, keplers:// TLS + TOFU on 10009; request 'URL 0 ja,en', 2x header 'length updated expires mime'); no keplers->kepler redirect; Lars the Bear on the home page |
| 2026-12-30 | 0.37 (vc37) | 49062 | v0.37: streaming text bodies (gemini/spartan/kepler/scroll/text/nex/finger/gopher 0): after 0.4 s of silence the page shows the lines so far and keeps growing, sticks to the bottom, no read timeout while live, socket closes on leaving the tab/reload; live streams keep the last 4 MB past 8 MB. Opens gemini://chat.mozz.us/stream |
| 2026-12-31 | 0.38 (vc38) | 49156 | v0.38: tests, IRC /me fix, headerless MIME parts, RSA identities on TLS 1.3 |
| 2026-12-31 | 0.39 (vc39) | 50645 | v0.39: Scroll formats per the 2026-12 spec, Spartan and Nex fixes, smaller dex |
| 2026-12-31 | 0.40 (vc40) | 50996 | v0.40: no #fragment or user@ in Gemini-family requests, 1024-byte Gemini limit, Spartan file upload |
| 2026-12-31 | 0.41 (vc41) | 51080 | v0.41: Scroll and Kepler ask for the device's language, then English (was fixed ja,en) |
| 2026-12-31 | 0.42 (vc42) | 47626 | v0.42: tsubu+ (Usenet, no size goal) beside tsubu; Usenet leaves the plain Android app |
| 2026-12-31 | 0.43 (vc43) | 47632 | v0.43: Guppy status lines 1 and 3 need their space (user patch); Edge case, Old and Util tests |
| 2027-01-01 | 0.44 (vc44) | 47609 | v0.44: tsubu+ translates pages (menu Translate page; Settings > Translation: Google, DeepL, LibreTranslate or your own template) |
| 2027-01-01 | 0.45 (vc45) | 47611 | v0.45: translator stops tripping 429 |
| 2027-01-01 | 0.46 (vc46) | 47757 | v0.46: Scroll fixes (user patch) |
| 2027-01-01 | 0.47 (vc47) | 48016 | v0.47: Gemtext Style line; tsubu+ allows http translators (127.0.0.1) |
| 2027-01-01 | 0.48 (vc48) | 48077 | v0.48: Gopher menus/Nex dirs no longer shrink to tiny text; tsubu+ can translate them |
| 2027-01-02 | 0.49 (vc49) | 48077 | v0.49: tsubu+ shows translated parts as each batch finishes (small first batch) |
| 2027-01-02 | 0.50 (vc50) | 48224 | v0.50: mercury:// (Gemini without TLS, port 1958, 1- or 2-digit status) |
| 2027-01-02 | 0.51 (vc51) | 48177 | v0.51: ⋯ menu button sits next to the bookmark star |

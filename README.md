# tsubu

[English](README.md) · [日本語](README.ja.md)

A whole smolnet browser in one grain of rice: <!--kb-->48 KB<!--/kb--> on Android (<!--v-->v0.51<!--/v-->, goal: under 50 KB), no ads, no tracking, and the only permission it asks for is the internet.

Open Gemini capsules, Gopher holes, Spartan, Nex, Scroll and more from one address bar, chat on IRC, look up words, and read Usenet.

## Get it

- **Android 7.0 or newer**: download the APK from https://tsubu.surge.sh (or the latest GitHub release) and install it.
- **tsubu+**: `tsubu-plus.apk` from the same places is the app plus Usenet, without the 50 KB goal. It installs next to tsubu.
- **Linux, Windows, macOS**: download `tsubu-desktop.jar` and run `java -jar tsubu-desktop.jar` (Java 11 or newer). Same features as tsubu+ on Android.
- **Gemini**: the same downloads are on `gemini://qbju.srht.site/tsubu/`, so you can get tsubu from inside the smolnet.

## Where to start

The home page has a link for each protocol. A few good first stops:

- `gemini://geminiprotocol.net/` what Gemini is
- `gopher://gopher.floodgap.com/` a big Gopher hole
- `gemini://aurasearch.ddns.net/s/` search Gemini, Nex, Spartan and Scroll
- `ircs://irc.libera.chat/libera` IRC on Libera.Chat
- `dict://dict.org/` a dictionary

## What you can type

| Address | What it is |
| --- | --- |
| `gemini://` | the main smolnet protocol |
| `gopher://` | menus and text from the 90s, still alive |
| `spartan://`, `nex://`, `scroll://`, `guppy://` | smaller Gemini-like protocols |
| `text://` | Text Protocol; port 1965 (`text://host:1965/`) uses TLS |
| `kepler://`, `keplers://` | Kepler: Gemini with caching fields; `kepler` is plain TCP (2009), `keplers` TLS (10009) |
| `finger://host/user` | someone's plan |
| `irc://[nick@]host/channel`, `ircs://…` | opens a chat tab |
| `dict://dict.org/word` | look up a word |
| `news://`, `nntp://`, `nntps://` | read Usenet groups (tsubu+ and desktop) |
| `titan://` | upload text to a capsule that allows it |
| `misfin://` | send Gemini-style mail (from the ⋯ menu) |

Web, `mailto:` and `tel:` links open in your usual apps.

## How to use it

- **Tabs**: ＋ opens a tab. Tabs come back after a restart.
- **Back**: tap to go back, long-press to pick from the page's history.
- **Links**: long-press for Open, Open in new tab, Copy link.
- **⋯ menu**: reload, find in page, bookmarks, history, feeds, subscribe to a page, set as home page, save page, share link, send Misfin mail, settings.
- **Settings**: font, light or dark theme, accent colour, page styles (Gemstyle), your identities, remembered certificates, clearing history.
- **Identities**: when a capsule asks for a certificate, tsubu offers to create one for that site. You can also import a PEM file.
- **Safety**: tsubu remembers each server's certificate the first time and warns you if it changes.

## Feedback

Bugs, questions and patches: open an Issue or PR on [GitHub](https://github.com/qbju/Tsubu), or write to the mailing list [~qbju/tsubu@lists.sr.ht](https://lists.sr.ht/~qbju/tsubu).

## License

MIT. Building it yourself: see [DEVELOPING.md](DEVELOPING.md).

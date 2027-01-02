# tsubu

[English](README.md) · 日本語

ひと粒に入った smolnet ブラウザ。Android 版は <!--kb-->48 KB<!--/kb-->（<!--v-->v0.51<!--/v-->、目標は 50 KB 未満）、広告なし、トラッキングなし、求める権限はインターネットだけ。

Gemini のカプセル、Gopher、Spartan、Nex、Scroll などをひとつのアドレスバーで開けて、IRC でチャットも、辞書引きも、Usenet を読むこともできます。

## 入手

- **Android 7.0 以上**: https://tsubu.surge.sh（または GitHub の最新リリース）から APK を落としてインストール。
- **tsubu+**: 同じ場所の `tsubu-plus.apk` は Usenet 入りで 50 KB の縛りなしの版。通常版と並べて入れられます。
- **Linux・Windows・macOS**: `tsubu-desktop.jar` を落として `java -jar tsubu-desktop.jar`（Java 11 以上）。機能は Android 版（tsubu+）と同じ。
- **Gemini**: 同じファイルを `gemini://qbju.srht.site/tsubu/` にも置いてるので、スモールネットの中からも入手できます。

## まずはここから

ホーム画面に各プロトコルのリンクがあります。最初に行ってみるなら:

- `gemini://geminiprotocol.net/` Gemini とは
- `gopher://gopher.floodgap.com/` 大きな Gopher サイト
- `gemini://aurasearch.ddns.net/s/` Gemini・Nex・Spartan・Scroll を検索
- `ircs://irc.libera.chat/libera` Libera.Chat の IRC
- `dict://dict.org/` 英語の辞書

## 入力できるアドレス

| アドレス | なにか |
| --- | --- |
| `gemini://` | smolnet の中心のプロトコル |
| `gopher://` | 90 年代から続くメニューとテキストの世界 |
| `spartan://`、`nex://`、`scroll://`、`guppy://` | Gemini に近い小さなプロトコル |
| `text://` | Text Protocol。ポート 1965（`text://host:1965/`）は TLS |
| `kepler://`、`keplers://` | Kepler（キャッシュ情報つきの Gemini 派生）。`kepler` は平文 2009、`keplers` は TLS 10009 |
| `finger://host/user` | その人の近況（.plan） |
| `irc://[nick@]host/channel`、`ircs://…` | チャットタブで開く |
| `dict://dict.org/単語` | 単語を引く |
| `news://`、`nntp://`、`nntps://` | Usenet のグループを読む（tsubu+ と desktop 版） |
| `titan://` | 対応カプセルにテキストを投稿 |
| `misfin://` | Gemini 流のメールを送る（⋯ メニューから） |

Web、`mailto:`、`tel:` のリンクはいつものアプリで開きます。

## 使い方

- **タブ**: ＋ で新しいタブ。アプリを閉じても次回そのまま戻ります。
- **戻る**: タップで戻る、長押しでそのページの履歴から選ぶ。
- **リンク**: 長押しで「開く」「新しいタブで開く」「リンクをコピー」。
- **⋯ メニュー**: 再読み込み、ページ内検索、ブックマーク、履歴、フィード、ページを購読、ホームに設定、ページを保存、リンクを共有、Misfin メール送信、設定。
- **設定**: フォント、ライト・ダーク、アクセントカラー、ページの見た目（Gemstyle）、アイデンティティ、覚えた証明書、履歴の消去。
- **アイデンティティ**: 証明書を求めるカプセルでは、そのサイト用のものをその場で作れます。PEM ファイルの取り込みも可。
- **安全**: サーバーの証明書を最初に見たときに覚えて、変わったら警告します。

## フィードバック

バグ報告・質問・パッチは [GitHub](https://github.com/qbju/Tsubu) の Issue/PR か、メーリングリスト [~qbju/tsubu@lists.sr.ht](https://lists.sr.ht/~qbju/tsubu) へどうぞ。

## ライセンス

MIT。自分でビルドするなら [DEVELOPING.md](DEVELOPING.md)（英語）へ。

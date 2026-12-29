# tsubu

[English](README.md) · 日本語

ひと粒サイズの smolnet ブラウザ。Android 版の APK は 50 KB 未満（v0.33 で 47,896 バイト）。同じ通信部分を使う Linux・Windows・macOS 向けデスクトップ版もあります。

サイトとダウンロード: https://tsubu.surge.sh ・ リリース: GitHub Releases（`v<バージョン>` タグ）

## 対応プロトコル

| スキーム | ポート | メモ |
| --- | --- | --- |
| `gemini://` | 1965 | TLS + TOFU ピン留め、入力プロンプト、リダイレクト（smolnet 内のみ）、クライアント証明書（作成・PEM 取り込み）、Gemstyle |
| `titan://` | 1965 | Gemini サーバーへテキストをアップロード |
| `scroll://` | 5699 | Gemini の兄弟。TLS + TOFU、`ja,en` で言語指定、メタデータ行は読み飛ばし、`=:` 入力リンク対応 |
| `gopher://` | 70 | メニュー、テキスト、タイプ 7 検索、Gopher+ フォーム（ASK） |
| `spartan://` | 300 | `=:` 入力リンクと直接入力 |
| `nex://` | 1900 | ディレクトリ表示 |
| `finger://` | 79 | ユーザーの .plan |
| `guppy://` | 6775/udp | ACK つき分割転送 |
| `misfin://` | 1958 | Gemini 流メールの送信（要アイデンティティ） |
| `irc://` `ircs://` | 6667 / 6697 | `irc://[nick@]host[:port]/channel`、チャットタブで開く。TLS は Gemini と同じくピン留め |
| `dict://` | 2628 | 単語を引く。見つからなければ近い語を提案 |
| `nntp://` `news://` `nntps://` `snews://` | 119 / 563 | Usenet のグループ・記事一覧・本文、読むだけ（MIME、ISO-2022-JP 対応） |

`mailto:`、`tel:`、`xmpp:`、`magnet:` と Web のリンクはシステムに渡します。

## 機能

- タブ（再起動後も復元）、ページキャッシュつき戻る・進む、長押しで履歴、再読み込み
- ブックマーク、履歴、フィード購読（gemsub）、ページ内検索
- インライン画像、ANSI カラー、整形済みテキスト、長いページの無限スクロール描画
- Gemstyle、フォント、ライト・ダークテーマ、アクセントカラー
- リンク長押しメニュー、入力ダイアログ、アイデンティティ管理、ピン留め証明書一覧
- Android 7.0 以上（minSdk 24）、権限は INTERNET だけ、AndroidX なし、Gradle なし

## 配布物

| ビルド | 場所 | メモ |
| --- | --- | --- |
| tsubu（Android） | `main` → サイト + リリース | 本体 |
| tsubu-desktop.jar | `main` → サイト + リリース | `java -jar tsubu-desktop.jar`（Java 11 以上）、Swing の画面で機能は同じ |
| tsubu-lite | `lite` ブランチ → リリースの zip | core を GraalVM native-image のライブラリにして FLTK の窓で動かす OS 別版 |
| tsubu-mini | `mini` ブランチ | 初代 v0.1 を別パッケージで |
| fat-tsubu | `fat` ブランチ | 1.6 MB アイコンのネタビルド |

## 構成

- `core/src/t/c/` 全ビルド共通の素の Java
  - `Net.java` 全プロトコルの通信、TOFU のフック、Gemstyle の取得。プロンプトにはアプリ側が答える
  - `Irc.java` IRC クライアント（キープアライブ、再接続）
  - `Old.java` DICT（RFC 2229）と NNTP/Usenet
  - `Util.java` URL、共通の行入出力、Gopher メニューの解析、Gemstyle の解析、base64/PEM
- `app/` Android 版。1 つの Activity を層に分け、それぞれ前の層の上に積む
  - `B.java` 共有状態、設定、小物、TOFU のトラストマネージャ
  - `N.java` core の `Net` を Android につなぐ（設定、AndroidKeyStore のクライアント証明書、about: ページ、Misfin）
  - `R.java` 描画: gemtext、gopher メニュー、nex ディレクトリ、ANSI、Gemstyle、画像
  - `U.java` 設定、検索、アイデンティティ、入力、アップロード、メニュー
  - `M.java` Activity 本体: ライフサイクル、タブ、移動、IRC タブ
  - `D.java` ダイアログと UI の受け渡しを全部まとめた小さなクラス（`k` が種類、`a` が値）
  - `T.java` タブの状態、`L.java` リンクのスパン、`K.java` クライアント証明書のキーマネージャ
  - `assets/home.gmi` + `home.gmi.style` 内蔵ホームページとその Gemstyle
  - `tools/z.py` zopfli で詰め直し（resources.arsc は無圧縮で整列のまま）、`tools/S.java` 最小限の v2 署名ツール（ECDSA P-256、4 KB の詰め物なし）
- `desktop/` Swing の窓（`t/d/Main.java`、クライアント証明書は `Ids.java`）。R8 + 一続きの zopfli ストリームを `boot/Z.java` の小さなローダーで展開
- `site/` tsubu.surge.sh のページ。ダウンロード物は CI がビルド時に入れる
- `sizes.md` バージョンごとの APK サイズ

## ビルド

Android 版には build-tools 35.0.0、platform android-35、JDK 21、`zopfli` 入りの Python が要ります。

```
pip install zopfli
KS=path/to/tsubu.jks KSP=path/to/tsubu.pass ./app/build.sh    # app/out/tsubu.apk
./desktop/build.sh                                             # desktop/out/tsubu.jar
```

リリースごとに `app/AndroidManifest.xml` の `versionCode` と `versionName` を上げます。

## CI

`.github/workflows/build.yml` は `main` への push ごとに動き、APK、tsubu-mini と fat-tsubu（各ブランチから）、デスクトップ jar をビルドして `site/` を tsubu.surge.sh に公開し、GitHub リリース `v<versionName>` を作成または更新します（SHA256SUMS つき）。`lite` に push すると lite の zip がビルドされ、同じリリースに追加されます。

シークレット: `KEYSTORE_B64`、`KEYSTORE_PASS`、`SURGE_LOGIN`、`SURGE_TOKEN`。`KEYSTORE_B64` がなければ使い捨ての鍵でビルドだけして公開はしません。

## サイズのルール

AndroidX なし、レイアウト XML なし、クラスは少なく、ダイアログのリスナーは 1 クラス、通信は core で共通化、R8、zopfli、v2 署名のみ。50 KB 未満を保つため、新機能はまずどこかを削ってから。

## ライセンス

MIT

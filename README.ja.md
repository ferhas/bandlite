<p align="center"><a href="https://ferhas.github.io/bandlite/ja/"><img src="docs/img/social-ja.png" alt="BandLite、HUAWEI Band向けのシンプルなオープンソースアプリ" width="100%"></a></p>

[English](README.md) · [中文](README.zh-CN.md) · **日本語**

# BandLite

BandLiteは、HUAWEI BandとHonor Bandで使えるオープンソースのAndroidアプリです。心拍数、睡眠、歩数をとても大きな文字で表示し、それ以外の機能は省いています。HUAWEIアカウントは不要で、広告も通信権限もありません。

[ウェブサイト](https://ferhas.github.io/bandlite/ja/) · [ダウンロード](https://github.com/ferhas/bandlite/releases) · [問題を報告](https://github.com/ferhas/bandlite/issues)


<p align="center">
  <img src="docs/img/ja-today.webp" width="31%" alt="今日の画面：心拍数と睡眠を示す24時間の文字盤">
  <img src="docs/img/ja-details.webp" width="31%" alt="大きな数字で示す睡眠の内訳と歩数">
  <img src="docs/img/ja-trends.webp" width="31%" alt="推移の画面：7日間の心拍数">
</p>

## できること

- **今日：** 24時間の文字盤の外側に心拍数、弧に睡眠時間、中央に最新の心拍数を表示します。その下に睡眠の内訳と歩数が並びます。
- **推移：** 直近7日または30日の平均、最高、最低を表示します。
- **設定：** 目標歩数、自動同期、睡眠の計測、手首を上げて点灯、終日心拍計測。
- **バックアップ：** すべてのデータをzipファイルに書き出せます。Gadgetbridgeのバックアップも読み込めます。
- **読みやすさ：** 主要な数字は特大で、システムの文字サイズを2倍にしてもレイアウトは崩れません。グラフにはTalkBack用の説明があり、ダークとライトの両テーマに対応しています。
- **言語：** 日本語、英語、中国語。

着信やメッセージの通知、天気、GPS、クラウド同期には対応していません。

## プライバシー

データは端末の中だけに保存されます。Androidの通信権限を要求しないため、ネットワーク経由で何かを送信することはできません。[マニフェスト](app/src/main/AndroidManifest.xml)で確認できます。

## 対応バンド

Bluetooth通信部分はGadgetbridge 2026.11.1のコードをそのまま使っており、次の機種を認識します。

- **HUAWEI Band：** 2 Pro、3 Pro、4 Pro、6、7、8、9、10、11、11 Pro
- **Honor Band：** 3、4、5、6、7、9、10

BandLiteはHUAWEI Band 8で動作を確認しています。ほかの機種をお使いの場合は、ぜひ[結果をお知らせください](https://github.com/ferhas/bandlite/issues)。Gadgetbridgeが対応するほかの機器も接続できる可能性がありますが、設定画面のバンド用スイッチはHUAWEIとHonor向けです。Samsung Galaxy FitとGalaxy Watchには対応していません。

## インストール

1. [Releases](https://github.com/ferhas/bandlite/releases)からAPKをダウンロードし、スマートフォンで開きます。Android 6.0以降が必要です。
2. Bluetoothを許可します。
3. バンドを接続します。
   - **Gadgetbridgeを使っている場合：** バックアップを書き出してBandLiteで読み込み、その後Gadgetbridgeを停止します。バンドに接続できるアプリは一度に1つだけです。
   - **はじめて使う場合：** 「バンドを検索」を押し、案内に従います。HUAWEI Healthとペアリング中のバンドは、先に解除が必要です。詳しくは[GadgetbridgeのHUAWEI・Honor向け説明（英語）](https://gadgetbridge.org/gadgets/wearables/huawei-honor/)をご覧ください。

## 大きな文字の文字盤

<img src="docs/img/watchface.png" width="150" align="right" alt="黄色の特大の心拍数と小さな時計を表示する文字盤">

[BigHeart.hwt](watchface/BigHeart.hwt)は**HUAWEI Band 8**用の文字盤です。心拍数を特大で、時刻を小さく表示します。インストールにはGadgetbridgeを使います。Gadgetbridgeでバンドを接続し、`.hwt`ファイルをGadgetbridgeで開いて「インストール」を押してください。BandLite自体には文字盤のインストール機能はありません。Band 8の194 × 368の画面専用なので、ほかの機種には入れないでください。

デザインを変えるには[build_face.py](watchface/build_face.py)を編集して実行します。PythonとPillow、Windows付属のBahnschriftフォントが必要です。

## ビルド

JDK 21とAndroid SDKが必要です。

```sh
git clone https://github.com/ferhas/bandlite.git
cd bandlite
./gradlew :app:assembleMainlineDebug
./gradlew :app:testMainlineDebugUnitTest --tests '*lite*'
```

Windowsでは、プロジェクトのパスにASCII以外の文字を含めないでください。コードの構成とリリース署名は[AGENTS.md](AGENTS.md)にあります。

## 謝辞とライセンス

BandLiteは[Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge)の改変版です。バンドとの通信という最も難しい部分は、その[貢献者の皆さん](CONTRIBUTORS.rst)の成果です。このリポジトリの最初のコミットは未改変のGadgetbridgeのソースなので、`git diff`ですべての変更を確認できます。より多くの機能や機器が必要な場合はGadgetbridgeをお使いください。[寄付](https://liberapay.com/Gadgetbridge/donate)もご検討ください。BandLiteの問題はGadgetbridgeチームではなく、こちらに報告してください。

ライセンスは[AGPL-3.0](LICENSE)です。画像素材のライセンスは[LICENSE.artwork](LICENSE.artwork)にあります。文字盤のファイル形式は[Hammerbird](https://github.com/dotMavriQ/hammerbird)（MIT）を参考にしました。数字のフォントはBarlowで、[SIL Open Font License](app/src/mainline/assets/licenses/Barlow-OFL.txt)で提供されています。

BandLiteは独立したプロジェクトで、Huawei、Honor、Gadgetbridgeチームとの提携や承認関係はありません。名称は対応バンドを示すためだけに使用しています。医療機器ではありません。

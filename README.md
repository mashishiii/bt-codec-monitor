# BT Codec Monitor

つないだ Bluetooth イヤホンがいまどのコーデックで鳴っているかをさっと確かめられる Android アプリ

| 折りたたみ | 権限と関連付け | 履歴 |
|---|---|---|
| ![コーデック](docs/screenshots/v0.1-codec-folded.png) | ![関連付け](docs/screenshots/v0.1-not-associated-folded.png) | ![履歴](docs/screenshots/v0.1-history-folded.png) |

![広げたとき](docs/screenshots/v0.1-codec-unfolded.png)

（スクリーンショットはテスト用のサンプルデータで描いたものです）

## できること（v0.1）

- 接続中の A2DP 機器の一覧と 再生中かどうか
- コーデック（SBC / AAC / aptX / aptX HD / LDAC / Opus など） サンプルレート ビット深度 チャンネル
- LDAC の音質モード（音質優先 / 標準 / 接続優先 / 自動）
- ビットレートの目安（コーデックの設定から出した値で 実際の通信量ではありません）
- 機器が切り替えられるコーデックの一覧
- 接続 / 切断 / コーデックの変化の履歴（端末内に最新 500 件）と ビットレート目安の推移
- 動作モードの自動切り替え（標準モード / Shizuku モード）
- 折りたたみ（1 列）と 広げたとき（コーデックと履歴を横並び）の両方のレイアウト

電波強度（RSSI）は Android の仕様上 クラシック Bluetooth の接続中の値を読めないので入れていません。詳しくは [REQUIREMENTS.md](REQUIREMENTS.md) の 2.3 を見てください。

## インストール

1. [Releases](https://github.com/mashishiii/bt-codec-monitor/releases/latest) から bt-codec-monitor-vX.Y.Z.apk をダウンロード
2. 端末で開いてインストール（提供元不明のアプリの許可が必要です）
3. 初回起動で「近くのデバイス」の権限を許可

対象は Android 13（API 33）以上です。

## 2 つの動作モード

### 標準モード（何も入れなくても使える）

Android 16 以降は アプリと機器を関連付けた（CDM）ときだけコーデックを教えてくれます。

1. イヤホンをつないでアプリを開く
2. コーデックタブの「関連付ける」を押す
3. 出てきた確認画面で機器名を選ぶ

関連付けは機器ごとに 1 回だけです。設定タブから解除できます。Android 13 / 14 では関連付けなしで読めることがあります。

### Shizuku モード（関連付けなしで読める）

[Shizuku](https://shizuku.rikka.app/) か [Shizuku-Next](https://github.com/rushiranpise/Shizuku-Next) が動いていて このアプリに許可を出していれば 自動でこちらになります（画面右上に「Shizuku モード」と出ます）。

1. Shizuku（または Shizuku-Next）を入れて ワイヤレスデバッグか adb で起動
2. このアプリの設定タブで「Shizuku に許可をもらう」を押して許可
3. コーデックタブに戻ると Shizuku モードで表示されます

Shizuku モードでは shell 権限のプロセスで同じ API を呼ぶだけで 設定の変更はしません。設定タブで「Shizuku があっても標準モードを使う」をオンにすると標準モードに固定できます。

## 権限

| 権限 | 用途 |
|---|---|
| BLUETOOTH_CONNECT（近くのデバイス） | 接続中の機器 再生状態 コーデックを読む |
| moe.shizuku.manager.permission.API_V23 | Shizuku ライブラリが付ける（Shizuku を使うときだけ意味がある） |

ネットワークの権限は持っていません。記録は端末の中だけに置きます。

## 既知の制限

- ビットレートは目安です。AAC と LC3 などの可変ビットレートは数値を出しません。LDAC の自動（ABR）は 330〜990 kbps の幅で出します
- 電波強度（RSSI）は出せません（クラシック Bluetooth の接続中の値を一般のアプリに渡す API がない）
- LE Audio（LC3）の機器は v0.1 では読めません
- SBC XQ（高ビットレート SBC）は AOSP では有効にできないので表示もしません
- 標準モードの関連付けは端末の位置情報サービスがオフだと失敗することがあります
- 記録は画面を開いている間だけです（バックグラウンド記録と CSV 書き出しは v0.2 の予定）

## ビルド

~~~sh
./gradlew testDebugUnitTest lintDebug assembleDebug
~~~

JDK 17 と Android SDK（platforms;android-37.1 / build-tools;36.0.0）が必要です。v から始まるタグを push すると GitHub Actions が署名済み APK を Releases に上げます。

## 参考

- Shizuku の UserService で getCodecStatus を呼ぶやり方は [nixolas1/bluecodec](https://github.com/nixolas1/bluecodec) を参考にしました
- 要件定義と調査メモ: [REQUIREMENTS.md](REQUIREMENTS.md)

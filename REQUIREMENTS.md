# BT Codec Monitor 要件定義

作成: 2026-12-16 / 更新: 2026-12-16（13 章の質問を解決して v0.1 を実装） / 状態: **v0.1 実装済み**（M1〜M10）

つながっている Bluetooth オーディオ機器のコーデックを表示し、ビットレートと電波強度の移り変わりもできれば見られるようにする Android アプリ。

## 0. 前提

| 項目 | 内容 |
|---|---|
| アプリ名（仮） | BT Codec Monitor |
| パッケージ名（仮） | `io.github.mashishiii.btcodecmonitor` |
| 対象 | Android 13（API 33）以上を推奨。テスト端末は Pixel Fold / Android 17 |
| 技術 | Kotlin + Jetpack Compose（Wi-Fi GOD と同じ構成） |
| 配布 | GitHub Releases の署名済み APK のみ。Google Play には出さない |
| データ | すべて端末内で処理する。INTERNET 権限は持たない |
| 言語 | UI と README は日本語 |

### Wi-Fi GOD から引き継ぐもの

[mashishiii/Wi-Fi-GOD](https://github.com/mashishiii/Wi-Fi-GOD) を確認して、次をそろえる。

- Kotlin + Jetpack Compose（Material 3）、ViewModel、Coroutines、DataStore。AGP 9.5.3 / Gradle 9.6.0 / Kotlin 2.4.21 / Compose BOM 2026.11.01 / JDK 17 / targetSdk 37 / compileSdk 37.1
- ダーク系の計器デザイン（黒基調、シアン／グリーン／アンバー／レッド）と、直近の値を折れ線で出すグラフ画面
- Pixel Fold の外画面（折りたたみ）と内画面（展開）の両方で崩れないレイアウト。展開時は 2 段組み
- 「目安」「推定」の値には、そうと分かるラベルを付ける方針（Wi-Fi GOD の理論速度と同じ考え方）
- README の構成（概要 → 機能 → インストール → 権限 → 知っておきたい制限 → ビルド → 要件定義へのリンク）。スクリーンショットは Robolectric で描いた模擬画面
- CI（main への push と PR でユニットテストとデバッグ APK）、`v*` タグで署名済み APK を Releases に公開
- 要件定義は `docs/` ではなくリポジトリ直下の `REQUIREMENTS.md` に置く（今回の指定による）

minSdk だけは Wi-Fi GOD の 30 ではなく 33 を推奨する（理由は 4 章）。

## 1. 目的と想定ユーザー

- 目的: いま鳴っている Bluetooth の音が、どのコーデック・どの設定で送られているかをその場で確認する。イヤホンを替えたとき、開発者向けオプションでコーデックを変えたとき、移動中に音が途切れたときの手がかりにする。
- 想定ユーザー: 自分（個人利用）。イヤホンや DAP のコーデックを気にする人。

## 2. 先に知っておく技術的な制限（調査結果）

### 2.1 コーデック情報

- `BluetoothCodecConfig` / `BluetoothCodecStatus` / `BluetoothCodecType` は **Android 13（API 33）から公開 API** に入っている。Android 13〜17 の公開 API 一覧（`framework/api/current.txt`）に載っていることを確認した。[AOSP current.txt](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/framework/api/current.txt) / [BluetoothCodecConfig](https://developer.android.com/reference/android/bluetooth/BluetoothCodecConfig)
- ただし、**現在のコーデックを取り出す `BluetoothA2dp.getCodecStatus(device)` は公開 API ではなくシステム API（`@SystemApi`）**。公開の [BluetoothA2dp リファレンス](https://developer.android.com/reference/android/bluetooth/BluetoothA2dp) にも載っていない。[AOSP BluetoothA2dp.java](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/framework/java/android/bluetooth/BluetoothA2dp.java)
- 権限の扱いがバージョンで変わっている（AOSP のタグごとのソースで確認）。

| OS | `getCodecStatus` の扱い |
|---|---|
| Android 13・14、15 初期 | システム API だが、通常アプリからのリフレクション呼び出しを実際には止めていなかった |
| Android 15 後期（`android-15.0.0_r36` で確認） | `BLUETOOTH_PRIVILEGED`（システムアプリ専用）を必須にした。通常アプリは取得できなくなった |
| Android 16・17 | システムアプリ、または **Companion Device Manager（CDM）でその機器と関連付けたアプリ**なら呼べる。Android 17 の Pixel もこの扱い |

  - 経緯: [A2dp: relax getCodecStatus PRIVILEGED to allow cdm](https://github.com/GrapheneOS/platform_packages_modules_Bluetooth/commit/39aabd29c8c6f80f7495ba392c0476ccb53d4f33)（「リフレクションで隠し API を呼ぶサードパーティ製アプリが動かなくなったので、CDM 関連付け済みなら許可する」という変更）
  - CDM の関連付けは、システムが出す機器選択ダイアログでユーザーが許可すると成立する。[Companion device pairing](https://developer.android.com/develop/connectivity/bluetooth/companion-device-pairing)
- コーデック変更の通知 `BluetoothA2dp.ACTION_CODEC_CONFIG_CHANGED` もシステム API。送信側は `BLUETOOTH_CONNECT` を持つ受信者に向けてブロードキャストしているので、アクション文字列を指定して受信登録すれば受け取れる可能性がある。ただし変更があったときしか届かないので、起動直後の値は取れない。[AOSP A2dpService.java](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/android/app/src/com/android/bluetooth/a2dp/A2dpService.java)
- システム API はリフレクションで呼ぶことになる。非 SDK インターフェースの制限で将来塞がれる可能性はある。塞がれた場合の予備として、Shizuku（root 不要、無線デバッグか PC で起動）経由で `getCodecStatus` を呼ぶ方法がある。Pixel 10 Pro / Android 17 で Shizuku から `getCodecStatus` を呼んでいる実例: [nixolas1/bluecodec](https://github.com/nixolas1/bluecodec)
- 取れる項目: コーデック名、サンプルレート（44.1 / 48 / 88.2 / 96 / 176.4 / 192 kHz）、ビット深度（16 / 24 / 32）、チャネルモード（MONO / STEREO）、コーデック固有値 `codecSpecific1〜4`、その機器で選べるコーデックの一覧。
- コーデックの種類: SBC、AAC、aptX、aptX HD、LDAC、Opus、LC3 の定数がある。LHDC v5 の ID（`CODEC_ID_LHDCV5`）もある。aptX Adaptive など、これ以外のベンダーコーデックは `BluetoothCodecType.getCodecName()` の名前で表示する。[AOSP BluetoothCodecType](https://developer.android.com/reference/android/bluetooth/BluetoothCodecType)
- LDAC の音質モードは `codecSpecific1` に入る（`BluetoothCodecConfig` のコメントに「LDAC Playback Quality on CodecSpecific1」とある）。AOSP の LDAC 実装では `codecSpecific1 % 10` が 0 = 音質優先、1 = 標準、2 = 接続優先、3 = ABR（自動）。[a2dp_vendor_ldac_constants.h](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/system/stack/include/a2dp_vendor_ldac_constants.h) / [a2dp_vendor_ldac.cc](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/system/stack/a2dp/a2dp_vendor_ldac.cc)
- **LE Audio（LC3）**: `BluetoothLeAudio.getCodecStatus` は Android 17 でも `BLUETOOTH_PRIVILEGED` 必須で、CDM の例外がない。通常アプリからは取れない。AOSP への要望も出ているが未解決。[LeAudioServiceBinder.java（android-17.0.0_r2）](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/android/app/src/com/android/bluetooth/le_audio/LeAudioServiceBinder.java) / [Issue 424410392](https://issuetracker.google.com/issues/424410392)
- Android 15〜17 での変化: 上の権限変更のみ。コーデック情報の公開 API 化はされていない。Pixel は Android 17 で LHDC に対応したと報じられている。

### 2.2 ビットレート

- **実際に流れているビットレートを返す公開 API はない。** 表示できるのは、コーデック設定から出した「目安」まで。

| コーデック | 出せる値 | 根拠 |
|---|---|---|
| LDAC | 音質モードから出せる。48 / 96 kHz 系なら 990 / 660 / 330 kbps、44.1 / 88.2 kHz 系なら 909 / 606 / 303 kbps。ABR は 990〜330 kbps の間で変わるので範囲だけ | [a2dp_vendor_ldac.cc](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/system/stack/a2dp/a2dp_vendor_ldac.cc) |
| SBC | 規格上の既定値。AOSP の SBC エンコーダは EDR 対応機器で 328 kbps、非対応で 229 kbps を初期値にする。bitpool はアプリから見えない | [a2dp_sbc_encoder.cc（android-17）](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/system/stack/a2dp/a2dp_sbc_encoder.cc) |
| aptX | 計算式（サンプルレート × ビット深度 × 2 ÷ 4）から、16 bit なら 44.1 kHz で 352.8 kbps、48 kHz で 384 kbps | [a2dp_vendor_aptx.cc](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/system/stack/a2dp/a2dp_vendor_aptx.cc) |
| aptX HD | 同じ式で 24 bit なら 44.1 kHz で 529.2 kbps、48 kHz で 576 kbps | [a2dp_vendor_aptx_hd.cc](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/system/stack/a2dp/a2dp_vendor_aptx_hd.cc) |
| AAC | 可変（VBR）。`codecSpecific1` に VBR かどうかが入るが、実際のビットレートは取れない | [a2dp_aac.cc](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/system/stack/a2dp/a2dp_aac.cc) |
| Opus | AOSP では 20 ms フレームのときステレオ 256 kbps、モノ 128 kbps | [a2dp_vendor_opus.cc](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/system/stack/a2dp/a2dp_vendor_opus.cc) |
| aptX Adaptive / LHDC など | 可変。目安値も出せないので「可変」と表示 | — |

- 表示では必ず「目安」と書く。LDAC の ABR だけは、モードが ABR であることまでは分かる。

### 2.3 電波強度（RSSI）

- **接続中のクラシック Bluetooth（A2DP のイヤホンなど）の RSSI を読む公開 API はない。**
- 公開 API で使えるもの:
  - `BluetoothGatt.readRemoteRssi()`: GATT（BLE）で**アプリ自身が接続している**機器の RSSI を読める。[BluetoothGatt](https://developer.android.com/reference/android/bluetooth/BluetoothGatt)
  - `BluetoothDevice.ACTION_FOUND` の `EXTRA_RSSI`: 探索（discovery）で見つかったときの値。接続中の機器は探索に応答しないことが多く、連続して測る用途には向かない。[BluetoothDevice](https://developer.android.com/reference/android/bluetooth/BluetoothDevice)
- BLE でもつながる機器（LE Audio のイヤホン、BLE のコンパニオン機能を持つ機器）なら、アプリから GATT 接続して定期的に RSSI を読める見込み。ただしクラシックで音声を流している接続そのものの RSSI ではなく、同じ機器への BLE リンクの RSSI になる。
- HCI には接続中リンクの RSSI を読む `HCI_Read_RSSI` コマンドがある（[hcidefs.h](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/system/stack/include/hcidefs.h)）が、アプリからは送れない。
- `dumpsys bluetooth_manager` の A2DP 部分には、機器ごとのコーデック設定（`mCodecConfig: ... mCodecSpecific1:...`）が出る（[A2dpStateMachine.java](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/android/app/src/com/android/bluetooth/a2dp/A2dpStateMachine.java)）。一方、接続中の RSSI が出ているかは AOSP のソースからは確認できなかった。
- Bluetooth HCI の記録（btsnoop ログ）を読めばコントローラからの情報が取れる可能性はあるが、ログは `/data/misc/bluetooth/logs/` にあり、読むには root が要る（Shizuku を root で動かした場合を含む）。[kellyiscute/hciscope](https://github.com/kellyiscute/hciscope)
- 結論: **クラシック Bluetooth の接続中 RSSI の推移は、root なしでは現実的でない。** BLE リンクの RSSI を代わりに出すのは試せる。

### 2.4 SBC のビットレートを明示的に変える方法（追加調査）

昔の Twitter で見た「ターミナルアプリやコマンドで SBC のビットレートを変える」は、おそらく **SBC XQ（SBC Dual Channel）** のこと。

- 2019 年に LineageOS が入れた機能。SBC の Dual Channel モードで左右を別々に符号化し、通常の Joint Stereo 328 kbps に対して、EDR 2 Mbps の機器で 452 kbps、EDR 3 Mbps の機器で 551 kbps まで上げる。Bluetooth 機器の設定に「HD Audio: SBC」のチェックが出る。[LineageOS: Bluetooth SBC Dual Channel HD audio mode](https://lineageos.org/engineering/Bluetooth-SBC-XQ/)
- 同じ記事に、root シェルで `# setprop persist.bluetooth.sbc_hd_higher_bitrate 1` を実行すると EDR 2 Mbps の機器で 452 → 595 kbps に上げられる、とある（当時の LineageOS 15.1 のみ）。この名前は各種 Magisk モジュールの `system.prop` にも残っている。
- **AOSP には、この機能もプロパティも存在しない。** Android 17（`android-17.0.0_r2`）と main の `a2dp_sbc.cc` では、送信側の SBC 能力が `MONO | JOINT` だけで Dual Channel を含まない。`persist.bluetooth.sbc_hd_higher_bitrate` を読んでいる箇所もない。[a2dp_sbc.cc（android-17）](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/tags/android-17.0.0_r2/system/stack/a2dp/a2dp_sbc.cc)
- LineageOS でも、ソース上は 18.1 の送信側能力に Dual Channel があったが、20.0 以降（24.2 まで確認）は AOSP と同じ `MONO | JOINT` に戻っている。
- 最近の Android で SBC XQ を入れる例は、root（Magisk / KernelSU）で Bluetooth のライブラリ（APEX 内の `libbluetooth_jni.so`）をバイナリパッチするもの。[xe-ark/sbc-xq-hyperos](https://github.com/xe-ark/sbc-xq-hyperos)。Pixel 向けに動くという情報は確認できていない。
- **Android 18 で標準搭載される可能性**: 2026-12-14 の報道によると、Android 18 Beta 1 の開発者向けオプションに「Bluetooth Audio Channel Mode」の「Dual Channel」が現れたが、機能自体はまだ有効になっていない。Google は 2019 年の要望（[Issue 136342164](https://issuetracker.google.com/issues/136342164)）を修正済みにし「今後のリリースで修正を展開する」と回答している。安定版は 2027 年 Q2 見込み。[Android Authority](https://www.androidauthority.com/android-18-beta-1-sbc-dual-channel-mode-teardown-3745931/)
- アプリから変えられるか: コーデック設定を変える `BluetoothA2dp.setCodecConfigPreference` は `getCodecStatus` と同じ条件（システムアプリか CDM 関連付け）で呼べるが、選べるのは端末と機器が対応しているコーデックと設定だけ。**今の Pixel / Android 17 では、root なしで SBC のビットレートを上げる方法はない。** `setprop` は root が必要で、そもそも AOSP はそのプロパティを見ていない。
- 補足: 現在の公開 `BluetoothCodecConfig` のチャネルモードは MONO / STEREO だけで、Dual Channel は区別できない。Android 18 で `CHANNEL_MODE_DUAL_CHANNEL` が入れば、SBC が Dual Channel かどうか表示できるようになる見込み。

## 3. 動作モード（標準モードと Shizuku モード）

コーデック情報の読み方を 2 通り用意する。ふだんは **標準モード（CDM 関連付け）** を使い、Shizuku が使えるときは **Shizuku モード** に切り替える。

| | 標準モード（既定） | Shizuku モード |
|---|---|---|
| 対象 | 全員 | Shizuku を入れている人 |
| 条件 | 機器ごとに CDM で関連付ける | Shizuku がインストール済み・起動中・このアプリに許可済み |
| コーデックの読み方 | アプリ自身が、リフレクションで `getCodecStatus` を呼ぶ（CDM 関連付けが必要） | Shizuku の権限（shell または root）で動く処理の中で `getCodecStatus` を呼ぶ |
| 事前準備 | 機器ごとにシステムのダイアログで許可 | Shizuku の起動（無線デバッグか PC、root）と、このアプリへの許可 |

- Shizuku は [Shizuku-Next](https://github.com/rushiranpise/Shizuku-Next) を想定する。Shizuku-Next は Shizuku のパッケージ名と API をそのまま使っているので、公式の [Shizuku](https://github.com/RikkaApps/Shizuku) やほかのフォークでも同じ API で動く見込み。
- ADB で起動した Shizuku は shell ユーザーとして動く。AOSP の Shell アプリは `BLUETOOTH_PRIVILEGED`（「テスト目的のみ」とコメントされている）、`BLUETOOTH_CONNECT`、`BLUETOOTH_STACK`、`DUMP` を持っている。[packages/Shell/AndroidManifest.xml](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/packages/Shell/AndroidManifest.xml)。root で起動した場合は root 権限になる。
- そのため Shizuku モードでは、CDM の関連付けなしでコーデックを読める見込み。`BLUETOOTH_PRIVILEGED` が要る LE Audio の情報も読める可能性がある。どちらも **要実機検証（Pixel Fold / Android 17）**。

### 3.1 自動判定

- 起動時と、アプリが前面に戻ったときに次を確かめる。
  1. Shizuku が入っているか（パッケージの有無）
  2. Shizuku が動いているか（`Shizuku.pingBinder()`）
  3. このアプリに Shizuku の利用が許可されているか（`Shizuku.checkSelfPermission()`）
- 3 つとも満たせば Shizuku モード。どれかが欠ければ標準モード（CDM）。
- Shizuku はあるが止まっている場合は標準モードで動かし、「Shizuku を起動すると Shizuku モードになります」と案内する。
- Shizuku が途中で止まったら、標準モードに切り替える。その機器が CDM で関連付けられていなければ、関連付けを案内する。
- 設定で「常に標準モードを使う」を選べるようにする（拡張でもよい）。

### 3.2 モードの表示

- コーデック画面の上部に、いまのモードを小さなラベルで出す（例: 「標準モード」「Shizuku モード」）。
- ラベルをタップすると、モードの説明と切り替え方法を出す。
- 設定画面にも、いまのモードと判定結果（Shizuku が入っているか、動いているか、許可されているか）を出す。

### 3.3 Shizuku モードで増える見込みの機能

すべて **要実機検証（Pixel Fold / Android 17）**。

| 機能 | 見込み | 入れる段階 |
|---|---|---|
| CDM 関連付けなしで `getCodecStatus` を読む | shell が `BLUETOOTH_PRIVILEGED` を持つため可能と思われる | MVP（Shizuku モードの読み取り経路として） |
| LE Audio（LC3）のコーデック情報 | `BluetoothLeAudio.getCodecStatus` は `BLUETOOTH_PRIVILEGED` 必須。shell なら呼べる可能性がある。グループ ID の取得方法も確認が必要 | 拡張 |
| `dumpsys bluetooth_manager` の解析で詳しい状態を見る | shell は `DUMP` を持つ。A2DP の `mCodecConfig` は出力される。形式が OS で変わる可能性がある | 拡張（診断用の「詳細」画面） |
| コーデックや LDAC の音質モードの切り替え（`setCodecConfigPreference`、開発者向けオプションと同じ） | `getCodecStatus` と同じ権限条件。端末と機器が対応している組み合わせしか選べない | 実験的（音が一瞬切れる、機器によっては効かない可能性があるため） |

### 3.4 Shizuku を使ってもできないこと

- **接続中のクラシック Bluetooth の RSSI**: 読む公開 API がない。`dumpsys bluetooth_manager` に接続中の RSSI が出るかは確認できていない。
- **SBC XQ（SBC Dual Channel）**: AOSP の Bluetooth スタックが送信側で Dual Channel に対応していない（2.4）。権限を上げても変わらない。
- **HCI 記録（btsnoop ログ）の読み取り**: AOSP の SELinux 設定では、`/data/misc/bluetooth/logs/` は `bluetooth_logs_data_file` になっていて、読めるのは Bluetooth 本体と `dumpstate`（バグレポート用）だけ。shell には読み取り許可がない（main、Android 16、Android 17 の `private/shell.te` と `private/dumpstate.te` で確認）。[file_contexts](https://android.googlesource.com/platform/system/sepolicy/+/refs/heads/main/private/file_contexts) / [dumpstate.te](https://android.googlesource.com/platform/system/sepolicy/+/refs/heads/main/private/dumpstate.te)。したがって ADB で起動した Shizuku では、btsnoop ログをそのまま読むことはできない見込み。Pixel の実機では未確認。root で起動した Shizuku なら読める可能性があるが、対象外とする。

### 3.5 実装メモ

- 依存ライブラリ: Shizuku API の `dev.rikka.shizuku:api` と `dev.rikka.shizuku:provider`（Maven Central）。[Shizuku-API](https://github.com/RikkaApps/Shizuku-API)
- マニフェストに `rikka.shizuku.ShizukuProvider` を追加する。Shizuku が入っていない端末でも、アプリはそのまま起動できるようにする。
- 処理の置き場所: Shizuku の **UserService** を使う。自分で書いた処理を Shizuku の権限（shell か root）で動かし、その中で `BluetoothA2dp` のプロキシを取って `getCodecStatus` をリフレクションで呼ぶ。結果は AIDL の binder でアプリに返す。`dumpsys` を使う場合も、この UserService の中で実行して出力を返す。
- `INTERNET` 権限は引き続き持たない。
- リスク:
  - 再起動すると Shizuku は止まる。Shizuku-Next の「起動時に開始」を使わない限り、再起動のたびに起動し直す必要がある。その間は標準モードで動く。
  - 隠し API（`getCodecStatus` など）や `dumpsys` の出力形式は、Android のバージョンやアップデートで変わることがある。変わったら標準モードや案内表示に切り替えられるようにする。
  - Shizuku-Next は公式 Shizuku と署名鍵が違うため、入れ替え時は前のアプリのアンインストールが必要（Shizuku-Next の README より）。アプリ側はパッケージ名と API だけを見るので影響はない見込み。
  - `BLUETOOTH_PRIVILEGED` は Shell に「テスト目的のみ」で付いているので、将来外される可能性は否定できない。

## 4. 対象端末と minSdk

- **minSdk 33（Android 13）を推奨。** `BluetoothCodecConfig` などが公開 API になったのが API 33 で、それより前は結果の入れ物まで隠し API になる。テスト端末の Pixel Fold は Android 17 なので、33 で困ることはない。
- targetSdk 37。
- Android 13・14 では CDM 関連付けなしでも動く可能性があるが、対象外として扱い、CDM 関連付けを必須の手順にする。

## 5. 機能

実現性: ◎ 公開 API で確実 / ○ 条件付きで可能（実機確認が必要） / △ 不確実・制限あり / × 通常アプリでは不可

### 5.1 MVP（v0.1）

| # | 機能 | 実現性 | 備考 |
|---|---|---|---|
| M1 | 接続中の A2DP 機器の一覧と、いま音を出している機器の表示 | ◎ | `BluetoothA2dp.getConnectedDevices()`、`isA2dpPlaying()`、`ACTION_CONNECTION_STATE_CHANGED`、`ACTION_PLAYING_STATE_CHANGED` |
| M2 | CDM による機器の関連付け（初回に機器ごとに 1 回） | ○ | 標準モードでコーデック取得に必要。関連付けがない機器は「関連付ける」ボタンを出す |
| M3 | 現在のコーデック名・サンプルレート・ビット深度・チャネルモードの表示 | ○ | 標準モードではリフレクションで `getCodecStatus`（CDM 関連付けが前提）。Shizuku モードでは M10。Pixel / Android 17 で最初に確かめる |
| M4 | LDAC の音質モード表示（音質優先 / 標準 / 接続優先 / ABR） | ○ | `codecSpecific1` |
| M5 | ビットレートの目安表示（2.2 の表に従う） | ○ | 「目安」ラベル付き。AAC などは「可変」 |
| M6 | その機器で選べるコーデック一覧 | ○ | `getCodecsSelectableCapabilities()` |
| M7 | コーデック変更の履歴（時刻・機器・変更前 → 変更後） | ○ | 1〜2 秒ごとの取得とブロードキャスト受信で変化を検出 |
| M8 | 権限がない・関連付けがない・取得に失敗したときの案内 | ◎ | 失敗理由（権限、関連付けなし、非対応）を分けて表示 |
| M9 | 標準モードと Shizuku モードの自動判定と、モードの表示 | ○ | 3 章 |
| M10 | Shizuku モードで CDM 関連付けなしにコーデックを読む | ○ | 要実機検証。UserService 経由で `getCodecStatus` を呼ぶ |

### 5.2 拡張（v0.2 以降）

| # | 機能 | 実現性 | 備考 |
|---|---|---|---|
| E1 | コーデック・ビットレート目安の時間推移グラフ（直近 120 秒〜、記録は端末内） | ○ | M3 が動けば作れる |
| E2 | 履歴の CSV 書き出し（共有シート経由） | ◎ | 端末内のファイルとして書き出すだけ |
| E3 | バックグラウンドでの記録（フォアグラウンドサービスと通知） | ○ | 電池消費との兼ね合いで判断 |
| E4 | ホーム画面ウィジェット（コーデック名だけ） | ○ | |
| E5 | 用語の解説（コーデックごとの特徴、ビットレートの意味） | ◎ | Wi-Fi GOD の用語タブと同じ形 |
| E6 | LE Audio（LC3）のコーデック表示（Shizuku モードのみ） | △ | 要実機検証。`BLUETOOTH_PRIVILEGED` が必要 |
| E7 | `dumpsys bluetooth_manager` の詳細表示（Shizuku モードのみ、診断用） | △ | 要実機検証。出力形式が OS で変わりうる |

### 5.3 実験的

| # | 機能 | 実現性 | 備考 |
|---|---|---|---|
| X1 | BLE リンクの RSSI 推移グラフ | △ | 機器が BLE でもつながる場合のみ。GATT 接続を張る。クラシック接続そのものの RSSI ではないと明記する |
| X2 | コーデックや LDAC 音質モードの切り替え（Shizuku モードのみ） | △ | 要実機検証。開発者向けオプションと同じ `setCodecConfigPreference` |
| X3 | LE Audio（LC3）のコーデック表示（標準モード） | × | 通常アプリ・CDM では不可。Shizuku モードなら E6 |
| X4 | SBC のビットレート変更（SBC XQ / Dual Channel） | × | 2.4 のとおり、今の Pixel では root とパッチが必要。Android 18 で標準機能になったら、表示側で Dual Channel を見分ける対応を検討する |
| X5 | HCI 記録（btsnoop）から接続中 RSSI を読む | × | AOSP の SELinux 設定では shell から読めない（3.4）。root が必要。対象外 |

## 6. 画面（文字だけのラフ）

タブは「コーデック / 履歴 / 設定」の 3 つ。

```
[コーデック]
┌──────────────────────────┐
│ WH-1000XM5      ● 再生中   │
│ [Shizuku モード]           │
│        LDAC                │
│   96 kHz / 24 bit / STEREO │
│                            │
│ 音質モード   音質優先 990kbps │
│ ビットレート  990 kbps（目安）│
│                            │
│ 選べるコーデック            │
│  SBC  AAC  aptX  LDAC      │
└──────────────────────────┘
 機器が複数つながっているときは上部で切り替える

[コーデック・関連付け前]
┌──────────────────────────┐
│ WH-1000XM5                 │
│ コーデックを読むには、この機器 │
│ との関連付けが必要です       │
│      [ 関連付ける ]         │
└──────────────────────────┘

[履歴]
┌──────────────────────────┐
│ 17:02  LDAC 990 → 660 kbps │
│ 16:48  AAC → LDAC          │
│ 16:30  接続 WH-1000XM5     │
│            [ CSV で書き出す ]│  ← 拡張
└──────────────────────────┘

[設定]
┌──────────────────────────┐
│ 更新間隔   1 秒 / 2 秒      │
│ 動作モード  Shizuku モード   │
│  Shizuku: 導入○ 起動○ 許可○ │
│ 関連付けた機器の一覧・解除   │
│ この アプリについて          │
└──────────────────────────┘
```

- 値が取れないときは `---` と理由を表示する。
- Pixel Fold の内画面では、コーデック表示と履歴を左右に並べる。

## 7. 表示するデータと更新間隔

| データ | 取得元 | 更新 |
|---|---|---|
| 機器名 | `BluetoothDevice.getAlias()` / `getName()` | 接続状態が変わったとき |
| 再生中かどうか | `BluetoothA2dp.isA2dpPlaying()` | 再生状態の通知 |
| コーデック名、サンプルレート、ビット深度、チャネルモード | `getCodecStatus()`（リフレクション） | 画面表示中は 1〜2 秒ごと、加えて変更通知 |
| LDAC 音質モード | `codecSpecific1` | 同上 |
| ビットレート目安 | 上の値から計算 | 同上 |
| 選べるコーデック | `getCodecsSelectableCapabilities()` | 接続時と変更時 |

## 8. 履歴とグラフ

- MVP: コーデックや設定が変わったときだけ履歴に残す。端末内に最新 500 件まで保存する。
- 拡張: 一定間隔で記録した値を折れ線グラフにする。表示範囲は直近 120 秒を基本にし、切り替えられるようにする（Wi-Fi GOD のグラフと同じ）。
- 拡張: 履歴を CSV で書き出す。列は 時刻、機器名、コーデック、サンプルレート、ビット深度、チャネルモード、LDAC モード、ビットレート目安、目安かどうか。
- Bluetooth の MAC アドレスは CSV に入れない（機器名だけ）。

## 9. 権限

| 権限 | 理由 |
|---|---|
| `BLUETOOTH_CONNECT`（Android 12 以降の実行時権限、「付近のデバイス」） | 接続中の機器の取得、コーデック情報の取得、変更通知の受信 |
| CDM の関連付け | 権限ではないが、標準モードでは Android 16 以降で `getCodecStatus` を呼ぶのに必要。機器ごとにシステムダイアログで許可する |
| Shizuku の利用許可 | Shizuku モードで使う。Shizuku 側のダイアログで許可する |
| （X1 を入れる場合）`BLUETOOTH_SCAN` など | BLE 接続に必要なら追加。GATT 接続自体は `BLUETOOTH_CONNECT` |

- `INTERNET` は持たない。位置情報も使わない。

## 10. 非機能要件

- 電池: 画面を表示している間だけ定期取得する。バックグラウンド記録（E3）は入れるとしても通知付きのサービスにする。
- プライバシー: 通信しない。記録は端末内だけ。
- 安定性: リフレクションや隠しブロードキャストが使えなくなっても落ちず、「この OS では取得できません」と表示する。
- テスト: コーデック名・LDAC モード・ビットレート目安の変換、履歴の記録条件のユニットテスト。Robolectric で模擬スクリーンショット。

## 11. 技術構成

- Kotlin / Jetpack Compose（Material 3）/ ViewModel / Coroutines / DataStore
- Wi-Fi GOD と同じ AGP・Gradle・Kotlin・Compose BOM・JDK のバージョン
- A2DP プロキシは `BluetoothAdapter.getProfileProxy` で取得
- CDM は `CompanionDeviceManager.associate`
- Shizuku モードは `dev.rikka.shizuku:api` / `dev.rikka.shizuku:provider` と UserService（3.5）
- CI とリリースは Wi-Fi GOD と同じ（`ci.yml`、`v*` タグで署名済み APK を Releases へ）。署名鍵はこのアプリ専用に新しく作る

## 12. 対象外

- 標準モードでのコーデックの切り替え（Shizuku モードでは実験的に検討する）
- SBC のビットレート変更、root が必要な機能
- 標準モードでの LE Audio のコーデック表示（通常アプリでは取れないため）
- Google Play での配布
- iOS 対応

## 13. 決めたこと（2026-12-16 に解決）

v0.1 の実装前に 5 つとも推奨案で決まりました。

| # | 問い | 決定 |
|---|---|---|
| 1 | minSdk | 33（Android 13） |
| 2 | 電波強度 | MVP には入れない 拡張として BLE でつながる機器だけの RSSI グラフ（X1）を後で試す |
| 3 | デザイン | Wi-Fi GOD と同じダーク系の計器デザイン |
| 4 | CSV 書き出しとバックグラウンド記録 | v0.2 に回す（v0.1 には入れない） |
| 5 | Shizuku モード | v0.1 から入れる 標準モード（CDM）と並べて自動判定する |

v0.1 の範囲は 5.1 の M1〜M10 です。

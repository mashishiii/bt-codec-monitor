package io.github.mashishiii.btcodecmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mashishiii.btcodecmonitor.UiActions
import io.github.mashishiii.btcodecmonitor.UiState
import io.github.mashishiii.btcodecmonitor.data.Mode
import io.github.mashishiii.btcodecmonitor.ui.theme.ActionButton
import io.github.mashishiii.btcodecmonitor.ui.theme.Gc
import io.github.mashishiii.btcodecmonitor.ui.theme.InfoRow
import io.github.mashishiii.btcodecmonitor.ui.theme.Note
import io.github.mashishiii.btcodecmonitor.ui.theme.Panel
import io.github.mashishiii.btcodecmonitor.ui.theme.Segmented

private fun yes(v: Boolean) = if (v) "はい" else "いいえ"

/** 設定タブ。 */
@Composable
fun SettingsPane(state: UiState, actions: UiActions) {
    val sz = state.shizuku
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(title = "動作モード", right = state.mode.label) {
            Note(
                if (state.mode == Mode.SHIZUKU) "Shizuku の権限でコーデックを読んでいます。機器との関連付けは要りません。"
                else "アプリの権限だけで読んでいます。Android 16 以降は機器ごとに関連付けが必要です。",
                Gc.Text,
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Shizuku があっても標準モードを使う", color = Gc.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(
                    state.settings.forceStandard, actions.setForceStandard,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Gc.Cyan),
                )
            }
        }
        Panel(title = "Shizuku", right = if (sz.usable) "使えます" else "使えません") {
            InfoRow("インストール", yes(sz.installed), if (sz.installed) Gc.Green else Gc.Dim)
            InfoRow("起動中", yes(sz.running), if (sz.running) Gc.Green else Gc.Dim)
            InfoRow("このアプリへの許可", yes(sz.granted), if (sz.granted) Gc.Green else Gc.Dim)
            InfoRow("読み取りサービス", if (sz.connected) "接続中" else "未接続", if (sz.connected) Gc.Green else Gc.Dim)
            sz.error?.let { Note(it, Gc.Amber) }
            when {
                !sz.installed -> Note("Shizuku か Shizuku-Next を入れて起動すると関連付けなしで読めます。")
                !sz.running -> Note("Shizuku アプリを開いてワイヤレスデバッグか adb で起動してください。")
                !sz.granted -> {
                    Spacer(Modifier.height(4.dp))
                    ActionButton("Shizuku に許可をもらう", actions.requestShizuku)
                }
            }
        }
        Panel(title = "関連付けた機器（標準モード）") {
            if (!state.cdmSupported) Note("この端末は機器の関連付けに対応していません", Gc.Amber)
            else if (state.associations.isEmpty()) Note("まだありません。コーデックタブの「関連付ける」から追加できます。")
            state.associations.forEach { a ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.name ?: state.devices.firstOrNull { it.address == a.address }?.name ?: "名前なし", color = Gc.Text, fontSize = 13.sp)
                        Text(a.address ?: "---", color = Gc.Dim, fontSize = 11.sp)
                    }
                    ActionButton("解除", { actions.disassociate(a.id) })
                }
            }
        }
        Panel(title = "更新間隔") {
            val opts = listOf(1000L, 2000L)
            Segmented(listOf("1 秒", "2 秒"), opts.indexOf(state.settings.pollMs).coerceAtLeast(0), { actions.setPollMs(opts[it]) })
            Note("画面を開いている間だけ読みます。コーデックが変わった通知が来たときはすぐ読み直します。")
        }
        Panel(title = "権限") {
            InfoRow("近くのデバイス", if (state.permission) "許可済み" else "未許可", if (state.permission) Gc.Green else Gc.Amber)
            if (!state.permission) ActionButton("許可する", actions.requestPermission)
            Note("ネットワークの権限は持っていません。記録は端末の中だけに置きます。")
        }
        Panel(title = "このアプリについて", right = state.versionName) {
            Note("つないだイヤホンがいまどのコーデックで鳴っているかをさっと確かめられるアプリ", Gc.Text)
            Note("ビットレートはコーデックの設定から出した目安で実際の通信量ではありません。")
        }
    }
}

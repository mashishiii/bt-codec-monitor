package io.github.mashishiii.btcodecmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mashishiii.btcodecmonitor.UiActions
import io.github.mashishiii.btcodecmonitor.UiState
import io.github.mashishiii.btcodecmonitor.data.CodecKind
import io.github.mashishiii.btcodecmonitor.data.CodecMath
import io.github.mashishiii.btcodecmonitor.data.DeviceReading
import io.github.mashishiii.btcodecmonitor.data.Mode
import io.github.mashishiii.btcodecmonitor.data.Problem
import io.github.mashishiii.btcodecmonitor.ui.theme.ActionButton
import io.github.mashishiii.btcodecmonitor.ui.theme.Badge
import io.github.mashishiii.btcodecmonitor.ui.theme.Gc
import io.github.mashishiii.btcodecmonitor.ui.theme.InfoRow
import io.github.mashishiii.btcodecmonitor.ui.theme.Mono
import io.github.mashishiii.btcodecmonitor.ui.theme.Note
import io.github.mashishiii.btcodecmonitor.ui.theme.Panel
import io.github.mashishiii.btcodecmonitor.ui.theme.Segmented

/** コーデックタブの中身。 */
@Composable
fun CodecPane(state: UiState, actions: UiActions) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            !state.bluetoothAvailable -> Notice("Bluetooth がありません", "この端末では Bluetooth が使えないようです。")
            !state.permission && state.mode == Mode.STANDARD -> Notice(
                "近くのデバイスの権限が必要です",
                "接続中のイヤホンとコーデックを読むために使います。外部への送信はしません。",
                "許可する", actions.requestPermission,
            )
            !state.enabled && state.devices.isEmpty() -> Notice("Bluetooth がオフです", "Bluetooth をオンにしてイヤホンをつないでください。", "Bluetooth 設定", actions.openBluetoothSettings)
            state.devices.isEmpty() -> Notice(
                "オーディオ機器がつながっていません",
                "A2DP でつながったイヤホンやスピーカーがここに出ます。LE Audio は今後対応予定です。",
                "Bluetooth 設定", actions.openBluetoothSettings,
            )
            else -> {
                if (state.devices.size > 1) {
                    val idx = state.devices.indexOf(state.current).coerceAtLeast(0)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        Segmented(state.devices.map { it.name }, idx, { actions.select(state.devices[it].address) })
                    }
                }
                state.current?.let { DeviceView(it, state, actions) }
            }
        }
        state.fallbackReason?.let {
            Panel(title = "Shizuku モードに入れませんでした") { Note("いまは標準モードで読んでいます。${it}", Gc.Amber) }
        }
    }
}

@Composable
private fun Notice(title: String, body: String, button: String? = null, onClick: () -> Unit = {}) {
    Panel(title = title) {
        Note(body, Gc.Text)
        if (button != null) {
            Spacer(Modifier.height(4.dp))
            ActionButton(button, onClick)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceView(d: DeviceReading, state: UiState, actions: UiActions) {
    val codec = d.codec
    val est = codec?.let { CodecMath.estimate(it) }
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(d.name, color = Gc.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Badge(if (d.playing) "再生中" else "待機中", color = if (d.playing) Gc.Green else Gc.Dim)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            BitrateGauge(est, codec?.displayName ?: "---")
            Text(codec?.let { CodecMath.formatLine(it) }?.takeIf { it.isNotEmpty() } ?: " ", color = Gc.Cyan, fontSize = 15.sp, fontFamily = Mono)
        }
    }
    if (codec == null) ProblemPanel(d, state, actions)
    if (codec != null) {
        Panel(title = "コーデック", right = state.mode.label) {
            InfoRow("コーデック", codec.displayName, Gc.Cyan)
            InfoRow("サンプルレート", CodecMath.sampleRateLabel(codec.sampleRateHz))
            InfoRow("ビット深度", codec.bitsPerSample?.let { "${it} bit" })
            InfoRow("チャンネル", CodecMath.channelLabel(codec.channelMode))
            if (codec.kind == CodecKind.LDAC) InfoRow("LDAC 音質", CodecMath.ldacMode(codec.codecSpecific1).label, Gc.Amber)
            InfoRow("ビットレート", est?.let { "${it.label}（目安）" }?.takeIf { est.kbps != null || est.isRange } ?: "可変", kbpsColor(est?.kbps ?: est?.maxKbps))
            est?.let { Note(it.note) }
        }
        if (d.selectable.isNotEmpty()) {
            Panel(title = "切り替えられるコーデック") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    d.selectable.forEach { Badge(it, lit = it == codec.displayName) }
                }
                Note("切り替えは開発者向けオプションか機器のアプリで行います。")
            }
        }
    }
}

@Composable
private fun ProblemPanel(d: DeviceReading, state: UiState, actions: UiActions) {
    when (d.problem) {
        Problem.NOT_ASSOCIATED -> Panel(title = "この機器と関連付けると読めます") {
            Note("Android 16 以降はアプリと機器を関連付けたときだけコーデックを教えてくれます。確認画面で機器名を選んでください。", Gc.Text)
            Spacer(Modifier.height(4.dp))
            if (state.cdmSupported) ActionButton("関連付ける", { actions.associate(d) })
            else Note("この端末は機器の関連付けに対応していません", Gc.Amber)
            Note("Shizuku が動いていれば関連付けなしでも読めます。")
        }
        Problem.ACCESS_DENIED -> Panel(title = "OS に読み取りを断られました") {
            Note("この Android では一般のアプリにコーデックを見せない作りになっているようです。Shizuku モードなら読めます。", Gc.Text)
            d.detail?.let { Note(it, Gc.Faint) }
        }
        Problem.NO_STATUS -> Panel(title = "コーデック情報がまだありません") {
            Note("音を流し始めると読めることがあります。", Gc.Text)
        }
        Problem.ERROR, null -> Panel(title = "読み取りに失敗しました") {
            Note(d.detail ?: "理由はわかりませんでした", Gc.Amber)
        }
    }
}

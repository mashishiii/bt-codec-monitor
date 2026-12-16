package io.github.mashishiii.btcodecmonitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mashishiii.btcodecmonitor.UiActions
import io.github.mashishiii.btcodecmonitor.UiState
import io.github.mashishiii.btcodecmonitor.data.EventKind
import io.github.mashishiii.btcodecmonitor.data.HistoryEntry
import io.github.mashishiii.btcodecmonitor.ui.theme.ActionButton
import io.github.mashishiii.btcodecmonitor.ui.theme.Badge
import io.github.mashishiii.btcodecmonitor.ui.theme.Gc
import io.github.mashishiii.btcodecmonitor.ui.theme.Mono
import io.github.mashishiii.btcodecmonitor.ui.theme.Note
import io.github.mashishiii.btcodecmonitor.ui.theme.Panel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun kindColor(k: EventKind) = when (k) {
    EventKind.CONNECT -> Gc.Green
    EventKind.DISCONNECT -> Gc.Red
    EventKind.CHANGE -> Gc.Amber
    EventKind.OBSERVED -> Gc.Blue
}

/** 履歴タブ（compact は広げた画面の右側に出すとき）。 */
@Composable
fun HistoryPane(state: UiState, actions: UiActions, compact: Boolean = false) {
    val items = state.history.asReversed()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(title = "ビットレートの推移（目安）", right = "最新 ${minOf(state.history.size, 500)} 件") {
            BitrateSteps(state.history.filter { it.address == state.current?.address || state.current == null })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("変化の記録", color = Gc.Cyan, fontSize = 12.sp, modifier = Modifier.weight(1f))
            if (!compact && items.isNotEmpty()) ActionButton("消去", actions.clearHistory)
        }
        if (items.isEmpty()) {
            Note("まだ記録がありません。接続やコーデックの切り替えがあるとここに残ります。")
        } else {
            Panel {
                LazyColumn {
                    items(items, key = { "${it.time}-${it.address}-${it.kind}-${it.text.hashCode()}" }) { e ->
                        HistoryRow(e)
                        HorizontalDivider(color = Gc.Border, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

private val timeFmt = SimpleDateFormat("MM/dd HH:mm:ss", Locale.JAPAN)

@Composable
private fun HistoryRow(e: HistoryEntry) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(timeFmt.format(Date(e.time)), color = Gc.Dim, fontSize = 11.sp, fontFamily = Mono)
            Spacer(Modifier.width(8.dp))
            Badge(e.kind.label, color = kindColor(e.kind))
            Spacer(Modifier.width(8.dp))
            Text(e.device, color = Gc.Text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(e.text, color = Gc.Text, fontSize = 13.sp, fontFamily = Mono, modifier = Modifier.padding(top = 2.dp))
    }
}

/** 記録されたビットレート目安の階段グラフ（0〜1000 kbps）。 */
@Composable
fun BitrateSteps(entries: List<HistoryEntry>) {
    val pts = entries.takeLast(60).map { if (it.kind == EventKind.DISCONNECT) null else it.kbps }
    if (pts.none { it != null }) {
        Note("数値で出せるコーデック（SBC aptX LDAC など）の記録がたまると線が出ます")
        return
    }
    Text("1000 kbps", color = Gc.Faint, fontSize = 10.sp, fontFamily = Mono)
    Canvas(Modifier.fillMaxWidth().height(110.dp).padding(vertical = 4.dp)) {
        for (i in 0..4) {
            val y = size.height * i / 4f
            drawLine(Gc.Border, Offset(0f, y), Offset(size.width, y), 1f)
        }
        val n = pts.size
        val step = size.width / n
        var path: Path? = null
        pts.forEachIndexed { i, v ->
            if (v == null) {
                path?.let { drawPath(it, Gc.Cyan, style = Stroke(3f)) }
                path = null
            } else {
                val y = size.height * (1f - (v / GAUGE_MAX_KBPS).toFloat().coerceIn(0f, 1f))
                val p = path
                if (p == null) path = Path().apply { moveTo(i * step, y); lineTo((i + 1) * step, y) }
                else { p.lineTo(i * step, y); p.lineTo((i + 1) * step, y) }
            }
        }
        path?.let { drawPath(it, Gc.Cyan, style = Stroke(3f)) }
    }
    Row(Modifier.fillMaxWidth()) {
        Text("0", color = Gc.Faint, fontSize = 10.sp, fontFamily = Mono, modifier = Modifier.weight(1f))
        Text("記録順 →", color = Gc.Faint, fontSize = 10.sp)
    }
}

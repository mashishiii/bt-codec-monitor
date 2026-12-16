package io.github.mashishiii.btcodecmonitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mashishiii.btcodecmonitor.data.BitrateEstimate
import io.github.mashishiii.btcodecmonitor.data.CodecMath
import io.github.mashishiii.btcodecmonitor.ui.theme.Gc
import io.github.mashishiii.btcodecmonitor.ui.theme.Mono
import kotlin.math.cos
import kotlin.math.sin

const val GAUGE_MAX_KBPS = 1000.0
private const val START = 150f
private const val SWEEP = 240f

fun kbpsColor(kbps: Double?): Color = when {
    kbps == null -> Gc.Dim
    kbps >= 600 -> Gc.Cyan
    kbps >= 300 -> Gc.Lime
    else -> Gc.Amber
}

/** 0〜1000 kbps の円弧ゲージ。幅があるときは帯で 可変のときは針なし。 */
@Composable
fun BitrateGauge(estimate: BitrateEstimate?, codecName: String, modifier: Modifier = Modifier) {
    val value = estimate?.kbps
    val top = estimate?.maxKbps
    val color = kbpsColor(value ?: top)
    Box(modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1.35f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.35f).padding(12.dp)) {
            val stroke = size.minDimension * 0.07f
            val d = minOf(size.width, size.height / 0.86f) - stroke
            val topLeft = Offset((size.width - d) / 2f, stroke / 2f)
            val arc = Size(d, d)
            drawArc(Gc.PanelHi, START, SWEEP, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            fun ang(k: Double) = (k.coerceIn(0.0, GAUGE_MAX_KBPS) / GAUGE_MAX_KBPS * SWEEP).toFloat()
            when {
                value != null -> drawArc(color, START, ang(value), false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                estimate != null && estimate.isRange -> {
                    val a0 = ang(estimate.minKbps!!)
                    val a1 = ang(estimate.maxKbps!!)
                    drawArc(color.copy(alpha = 0.35f), START, a1, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(color, START + a0, a1 - a0, false, topLeft, arc, style = Stroke(stroke * 0.45f, cap = StrokeCap.Round))
                }
            }
            // 目盛り 0 250 500 750 1000
            val c = Offset(topLeft.x + d / 2f, topLeft.y + d / 2f)
            val r1 = d / 2f - stroke * 1.0f
            val r2 = d / 2f - stroke * 1.6f
            for (i in 0..20) {
                val a = Math.toRadians((START + SWEEP * i / 20f).toDouble())
                val major = i % 5 == 0
                val rr = if (major) r2 - stroke * 0.3f else r2
                drawLine(
                    if (major) Gc.Dim else Gc.Faint,
                    Offset(c.x + r1 * cos(a).toFloat(), c.y + r1 * sin(a).toFloat()),
                    Offset(c.x + rr * cos(a).toFloat(), c.y + rr * sin(a).toFloat()),
                    strokeWidth = if (major) 3f else 1.5f,
                )
            }
            if (value != null) {
                val a = Math.toRadians((START + ang(value)).toDouble())
                // 円弧の内側に短い針（中央の文字と重ねない）
                val ro = d / 2f - stroke * 1.1f
                val ri = d / 2f - stroke * 3.2f
                drawLine(
                    Gc.Amber,
                    Offset(c.x + ri * cos(a).toFloat(), c.y + ri * sin(a).toFloat()),
                    Offset(c.x + ro * cos(a).toFloat(), c.y + ro * sin(a).toFloat()),
                    strokeWidth = 6f, cap = StrokeCap.Round,
                )
            }
        }
        Column(Modifier.padding(top = 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(codecName, color = Gc.Text, fontSize = 30.sp, fontWeight = FontWeight.Black, fontFamily = Mono)
            val big = when {
                estimate == null -> "---"
                value != null -> CodecMath.fmtKbps(value)
                estimate.isRange -> "${CodecMath.fmtKbps(estimate.minKbps!!)}〜${CodecMath.fmtKbps(estimate.maxKbps!!)}"
                else -> "可変"
            }
            Text(big, color = color, fontSize = if (big.length > 6) 20.sp else 26.sp, fontWeight = FontWeight.Bold, fontFamily = Mono)
            Text(if (value != null || estimate?.isRange == true) "kbps（目安）" else "ビットレート", color = Gc.Dim, fontSize = 11.sp)
        }
    }
}

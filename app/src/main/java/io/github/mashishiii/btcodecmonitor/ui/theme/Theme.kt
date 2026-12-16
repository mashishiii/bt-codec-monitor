package io.github.mashishiii.btcodecmonitor.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 計器っぽいダーク配色（Wi-Fi GOD と同じ）。 */
object Gc {
    val Bg = Color(0xFF05080B)
    val Panel = Color(0xFF0E151C)
    val PanelHi = Color(0xFF15202A)
    val Border = Color(0xFF22313E)
    val Text = Color(0xFFE6EDF3)
    val Dim = Color(0xFF7D8B99)
    val Faint = Color(0xFF3A4856)
    val Cyan = Color(0xFF2EE6D6)
    val Green = Color(0xFF3DDC84)
    val Lime = Color(0xFFB4E33D)
    val Amber = Color(0xFFFFB020)
    val Red = Color(0xFFFF4D4D)
    val Blue = Color(0xFF4DA3FF)
    val Magenta = Color(0xFFD46BFF)
    val Orange = Color(0xFFFF8A3D)
}

val Mono = FontFamily.Monospace

@Composable
fun BtCodecTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gc.Cyan,
            onPrimary = Color.Black,
            secondary = Gc.Green,
            background = Gc.Bg,
            onBackground = Gc.Text,
            surface = Gc.Panel,
            onSurface = Gc.Text,
            surfaceContainer = Gc.Panel,
            secondaryContainer = Gc.PanelHi,
            onSecondaryContainer = Gc.Cyan,
            onSurfaceVariant = Gc.Dim,
            outline = Gc.Border,
        ),
        content = content,
    )
}

/** 枠付きのパネル。 */
@Composable
fun Panel(modifier: Modifier = Modifier, title: String? = null, right: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Gc.Panel)
            .border(BorderStroke(1.dp, Gc.Border), RoundedCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (title != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Gc.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (right != null) Text(right, color = Gc.Dim, fontSize = 11.sp, fontFamily = Mono)
            }
        }
        content()
    }
}

/** ラベルと値の 1 行。 */
@Composable
fun InfoRow(label: String, value: String?, valueColor: Color = Gc.Text) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Gc.Dim, fontSize = 12.sp, modifier = Modifier.weight(0.38f))
        Text(
            value ?: "---", color = if (value == null) Gc.Faint else valueColor, fontSize = 13.sp, fontFamily = Mono,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.62f),
        )
    }
}

/** 小さなバッジ。lit=false は消灯表示。 */
@Composable
fun Badge(text: String, lit: Boolean = true, color: Color = Gc.Cyan, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = if (lit) color else Gc.Faint
    Text(
        text,
        color = c,
        fontSize = 11.sp,
        fontFamily = Mono,
        fontWeight = if (lit) FontWeight.Bold else FontWeight.Normal,
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .border(1.dp, c, RoundedCornerShape(3.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** 切り替えボタン群。 */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, Gc.Border, RoundedCornerShape(4.dp)),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Text(
                label,
                color = if (on) Color.Black else Gc.Dim,
                fontSize = 12.sp,
                fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .background(if (on) Gc.Cyan else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

/** 主ボタン。 */
@Composable
fun ActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, active: Boolean = false) {
    val c = when {
        !enabled -> Gc.Faint
        active -> Gc.Amber
        else -> Gc.Cyan
    }
    Text(
        text,
        color = if (active) Color.Black else c,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) c else Color.Transparent)
            .border(1.dp, c, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** 補足の小さな文。 */
@Composable
fun Note(text: String, color: Color = Gc.Dim) {
    Text(text, color = color, fontSize = 11.sp, lineHeight = 15.sp)
}

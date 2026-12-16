package io.github.mashishiii.btcodecmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mashishiii.btcodecmonitor.UiActions
import io.github.mashishiii.btcodecmonitor.UiState
import io.github.mashishiii.btcodecmonitor.data.Mode
import io.github.mashishiii.btcodecmonitor.ui.theme.Gc
import io.github.mashishiii.btcodecmonitor.ui.theme.Mono

enum class Tab(val label: String, val glyph: String) {
    CODEC("コーデック", "◔"),
    HISTORY("履歴", "≣"),
    SETTINGS("設定", "⚙"),
}

/** 画面全体。折りたたみ（狭い）では 1 列 広げたときはコーデックと履歴を横に並べる。 */
@Composable
fun AppContent(state: UiState, actions: UiActions, initialTab: Tab = Tab.CODEC) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    AppScaffold(tab, { tab = it }, state.mode) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val wide = maxWidth >= 600.dp
            when {
                tab == Tab.CODEC && wide -> Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) { CodecPane(state, actions) }
                    Column(Modifier.weight(1f).fillMaxSize().padding(vertical = 8.dp)) { HistoryPane(state, actions, compact = true) }
                }
                tab == Tab.CODEC -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) { CodecPane(state, actions) }
                tab == Tab.HISTORY -> Column(Modifier.fillMaxSize().padding(12.dp)) { HistoryPane(state, actions) }
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { Column(Modifier.then(if (wide) Modifier.width(600.dp) else Modifier.fillMaxWidth())) { SettingsPane(state, actions) } }
            }
            state.message?.let { msg ->
                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomCenter) {
                    Text(
                        msg, color = Color.Black, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Gc.Cyan)
                            .clickable { actions.dismissMessage() }.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(tab: Tab, onTab: (Tab) -> Unit, mode: Mode, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        containerColor = Gc.Bg,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("BT Codec", color = Gc.Cyan, fontWeight = FontWeight.Black, fontSize = 18.sp, fontFamily = Mono)
                        Spacer(Modifier.width(10.dp))
                        Text(tab.label, color = Gc.Dim, fontSize = 13.sp)
                    }
                },
                actions = {
                    Text(
                        mode.label, color = if (mode == Mode.SHIZUKU) Gc.Magenta else Gc.Green, fontSize = 12.sp, fontFamily = Mono,
                        modifier = Modifier.testTag("mode"),
                    )
                    Spacer(Modifier.width(12.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Gc.Bg),
            )
        },
        bottomBar = { TabBar(tab, onTab) },
    ) { padding -> content(padding) }
}

@Composable
fun TabBar(tab: Tab, onTab: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Gc.Panel).navigationBarsPadding()) {
        HorizontalDivider(color = Gc.Border, thickness = 1.dp)
        Row(Modifier.fillMaxWidth()) {
            Tab.entries.forEach { t ->
                val selected = t == tab
                val c = if (selected) Gc.Cyan else Gc.Dim
                Column(
                    Modifier.weight(1f)
                        .testTag("nav-${t.name}")
                        .semantics { role = Role.Tab; this.selected = selected }
                        .clickable { onTab(t) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Gc.PanelHi else Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(t.glyph, color = c, fontSize = 20.sp) }
                    Spacer(Modifier.height(2.dp))
                    Text(t.label, color = c, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
}

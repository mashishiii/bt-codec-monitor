package io.github.mashishiii.btcodecmonitor

import io.github.mashishiii.btcodecmonitor.data.AssocItem
import io.github.mashishiii.btcodecmonitor.data.DeviceReading
import io.github.mashishiii.btcodecmonitor.data.HistoryEntry
import io.github.mashishiii.btcodecmonitor.data.Mode
import io.github.mashishiii.btcodecmonitor.data.Settings
import io.github.mashishiii.btcodecmonitor.data.ShizukuState

/** 画面に出すものを全部まとめた状態。 */
data class UiState(
    val bluetoothAvailable: Boolean = true,
    val permission: Boolean = false,
    val enabled: Boolean = false,
    val mode: Mode = Mode.STANDARD,
    val shizuku: ShizukuState = ShizukuState(),
    val devices: List<DeviceReading> = emptyList(),
    val selected: String? = null,
    val history: List<HistoryEntry> = emptyList(),
    val settings: Settings = Settings(),
    val cdmSupported: Boolean = true,
    val associations: List<AssocItem> = emptyList(),
    /** Shizuku モードを試したが読めず標準モードで読んだときの理由。 */
    val fallbackReason: String? = null,
    val message: String? = null,
    val lastUpdate: Long = 0,
    val versionName: String = "",
) {
    val current: DeviceReading?
        get() = devices.firstOrNull { it.address == selected } ?: devices.firstOrNull { it.playing } ?: devices.firstOrNull()
}

/** 画面からの操作。 */
data class UiActions(
    val requestPermission: () -> Unit = {},
    val select: (String) -> Unit = {},
    val associate: (DeviceReading) -> Unit = {},
    val disassociate: (Int) -> Unit = {},
    val requestShizuku: () -> Unit = {},
    val setForceStandard: (Boolean) -> Unit = {},
    val setPollMs: (Long) -> Unit = {},
    val clearHistory: () -> Unit = {},
    val dismissMessage: () -> Unit = {},
    val openBluetoothSettings: () -> Unit = {},
)

package io.github.mashishiii.btcodecmonitor.ui

import io.github.mashishiii.btcodecmonitor.UiState
import io.github.mashishiii.btcodecmonitor.data.AssocItem
import io.github.mashishiii.btcodecmonitor.data.CodecInfo
import io.github.mashishiii.btcodecmonitor.data.CodecMath
import io.github.mashishiii.btcodecmonitor.data.DeviceReading
import io.github.mashishiii.btcodecmonitor.data.EventKind
import io.github.mashishiii.btcodecmonitor.data.HistoryEntry
import io.github.mashishiii.btcodecmonitor.data.Mode
import io.github.mashishiii.btcodecmonitor.data.Problem
import io.github.mashishiii.btcodecmonitor.data.ShizukuState

object SampleData {
    private const val T0 = 1797400000000L
    private val ldac = CodecInfo(codecType = 4, codecId = 0xaa012dffL, rawName = "LDAC", sampleRateHz = 96000, bitsPerSample = 24, channelMode = 2, codecSpecific1 = 1000)
    private val ldacSq = ldac.copy(codecSpecific1 = 1001)
    private val aac = CodecInfo(codecType = 1, codecId = 2, rawName = "AAC", sampleRateHz = 44100, bitsPerSample = 16, channelMode = 2)

    private fun entry(i: Int, kind: EventKind, c: CodecInfo?, text: String? = null) = HistoryEntry(
        T0 + i * 95_000L, "AA:BB:CC:DD:EE:01", "WF-1000XM5", kind,
        text ?: c?.let { CodecMath.summary(it) } ?: "切断しました", c?.let { CodecMath.signature(it) },
        c?.let { CodecMath.estimate(it).kbps },
    )

    val history = listOf(
        entry(0, EventKind.CONNECT, aac),
        entry(1, EventKind.CHANGE, ldac, "AAC → " + CodecMath.summary(ldac)),
        entry(2, EventKind.CHANGE, ldacSq, "LDAC → " + CodecMath.summary(ldacSq)),
        entry(3, EventKind.CHANGE, ldac, "LDAC → " + CodecMath.summary(ldac)),
        entry(4, EventKind.DISCONNECT, null),
        entry(5, EventKind.CONNECT, ldac),
    )

    val device = DeviceReading("AA:BB:CC:DD:EE:01", "WF-1000XM5", true, ldac, listOf("SBC", "AAC", "LDAC"))

    val shizuku = UiState(
        permission = true, enabled = true, mode = Mode.SHIZUKU,
        shizuku = ShizukuState(installed = true, running = true, granted = true, connected = true),
        devices = listOf(device, DeviceReading("AA:BB:CC:DD:EE:02", "Pixel Buds Pro 2", false, aac, listOf("SBC", "AAC"))),
        history = history, versionName = "0.1.0",
    )

    val notAssociated = UiState(
        permission = true, enabled = true, mode = Mode.STANDARD,
        devices = listOf(DeviceReading("AA:BB:CC:DD:EE:01", "WF-1000XM5", true, problem = Problem.NOT_ASSOCIATED)),
        versionName = "0.1.0",
    )

    val noPermission = UiState(permission = false, enabled = false, versionName = "0.1.0")

    val settings = shizuku.copy(
        mode = Mode.STANDARD,
        shizuku = ShizukuState(installed = true, running = true, granted = false),
        associations = listOf(AssocItem(1, "AA:BB:CC:DD:EE:01", "WF-1000XM5")),
    )
}

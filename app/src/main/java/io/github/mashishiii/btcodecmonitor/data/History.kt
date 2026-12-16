package io.github.mashishiii.btcodecmonitor.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

enum class EventKind(val label: String) { CONNECT("接続"), DISCONNECT("切断"), CHANGE("変更"), OBSERVED("確認") }

/** 履歴の 1 件。 */
@Serializable
data class HistoryEntry(
    val time: Long,
    val address: String,
    val device: String,
    val kind: EventKind,
    val text: String,
    /** コーデックの変化を見分ける値（CodecMath.signature）。 */
    val signature: String? = null,
    /** ビットレートの目安（数値が出せるときだけ 幅のときは上限）。 */
    val kbps: Double? = null,
)

/** 前回と今回の読み取りから履歴に足す出来事を作る（純粋関数）。 */
object HistoryRules {
    const val MAX = 500

    private fun kbpsOf(info: CodecInfo): Double? = CodecMath.estimate(info).let { it.kbps ?: it.maxKbps }

    /**
     * prev が null なら起動直後の 1 回目で 接続・切断は記録せず 前回の記録と違うコーデックだけ残す。
     * lastSig は機器ごとの最後に記録したコーデックの signature。
     */
    fun diff(prev: List<DeviceReading>?, now: List<DeviceReading>, lastSig: Map<String, String>, time: Long): List<HistoryEntry> {
        val out = mutableListOf<HistoryEntry>()
        val before = prev?.associateBy { it.address }
        val nowMap = now.associateBy { it.address }
        for (d in now) {
            val old = before?.get(d.address)
            val codec = d.codec
            val sig = codec?.let { CodecMath.signature(it) }
            val text = codec?.let { CodecMath.summary(it) }
            when {
                before != null && old == null -> out += HistoryEntry(
                    time, d.address, d.name, EventKind.CONNECT, text ?: "コーデックはまだ読めていません", sig, codec?.let(::kbpsOf),
                )
                codec != null && sig != lastSig[d.address] -> {
                    val oldCodec = old?.codec
                    val kind = if (before == null) EventKind.OBSERVED else EventKind.CHANGE
                    val t = if (kind == EventKind.CHANGE && oldCodec != null) "${oldCodec.displayName} → ${text}" else text!!
                    out += HistoryEntry(time, d.address, d.name, kind, t, sig, kbpsOf(codec))
                }
            }
        }
        if (before != null) {
            for (d in before.values) if (d.address !in nowMap) {
                out += HistoryEntry(time, d.address, d.name, EventKind.DISCONNECT, "切断しました")
            }
        }
        return out
    }

    /** 新しいものを後ろに足して最新 MAX 件だけ残す。 */
    fun append(list: List<HistoryEntry>, add: List<HistoryEntry>): List<HistoryEntry> =
        if (add.isEmpty()) list else (list + add).takeLast(MAX)

    /** 機器ごとの最後に記録したコーデックの signature。 */
    fun lastSignatures(list: List<HistoryEntry>): Map<String, String> {
        val m = HashMap<String, String>()
        for (e in list) {
            if (e.signature != null) m[e.address] = e.signature
            if (e.kind == EventKind.DISCONNECT) m.remove(e.address)
        }
        return m
    }
}

/** 履歴を端末内の JSON ファイルに置く（外には送らない）。 */
class HistoryStore(context: Context) {
    private val file = File(context.filesDir, "history.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(HistoryEntry.serializer())

    fun load(): List<HistoryEntry> = runCatching {
        if (file.exists()) json.decodeFromString(serializer, file.readText()) else emptyList()
    }.getOrDefault(emptyList())

    fun save(list: List<HistoryEntry>) {
        runCatching {
            val tmp = File(file.parentFile, "history.json.tmp")
            tmp.writeText(json.encodeToString(serializer, list))
            tmp.renameTo(file)
        }
    }
}

package io.github.mashishiii.btcodecmonitor.data

import kotlinx.serialization.Serializable

/** 読み取ったコーデック設定（BluetoothCodecConfig を素の値にしたもの）。 */
@Serializable
data class CodecInfo(
    /** 旧来のコーデック種別（SBC=0 AAC=1 aptX=2 aptX HD=3 LDAC=4 LC3=5 Opus=6、不明は 1000000）。 */
    val codecType: Int,
    /** BluetoothCodecType#getCodecId（Android 15 以降のみ）。 */
    val codecId: Long? = null,
    /** BluetoothCodecType#getCodecName（Android 15 以降のみ）。 */
    val rawName: String? = null,
    val sampleRateHz: Int? = null,
    val bitsPerSample: Int? = null,
    /** 1=モノラル 2=ステレオ それ以外は不明。 */
    val channelMode: Int = 0,
    val codecSpecific1: Long = 0,
    val codecSpecific2: Long = 0,
    val codecSpecific3: Long = 0,
    val codecSpecific4: Long = 0,
) {
    val kind: CodecKind get() = CodecMath.kindOf(codecId, codecType, rawName)
    val displayName: String get() = CodecMath.displayName(kind, rawName)
}

enum class CodecKind { SBC, AAC, APTX, APTX_HD, APTX_ADAPTIVE, LDAC, LC3, OPUS, LHDC, OTHER }

/** コーデックが読めなかった理由。 */
enum class Problem {
    /** 標準モードでこの機器と関連付けていない。 */
    NOT_ASSOCIATED,
    /** 関連付けていても OS が拒んだ。 */
    ACCESS_DENIED,
    /** OS が null を返した（まだ流れていないなど）。 */
    NO_STATUS,
    /** それ以外の失敗。 */
    ERROR,
}

/** 接続中の 1 台ぶんの読み取り結果。 */
@Serializable
data class DeviceReading(
    val address: String,
    val name: String,
    val playing: Boolean = false,
    val codec: CodecInfo? = null,
    /** 切り替えられるコーデック名。 */
    val selectable: List<String> = emptyList(),
    val problem: Problem? = null,
    val detail: String? = null,
)

/** Shizuku の UserService からの返事。 */
@Serializable
data class ServiceReply(
    val devices: List<DeviceReading> = emptyList(),
    val error: String? = null,
)

enum class Mode(val label: String) { STANDARD("標準モード"), SHIZUKU("Shizuku モード") }

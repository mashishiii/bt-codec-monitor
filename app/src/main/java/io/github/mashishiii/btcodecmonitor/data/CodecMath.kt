package io.github.mashishiii.btcodecmonitor.data

import java.util.Locale

/** ビットレートの目安。kbps が null のときは可変などで数値を出さない。 */
data class BitrateEstimate(
    val kbps: Double? = null,
    /** ABR のように幅があるときの下限。 */
    val minKbps: Double? = null,
    /** ABR のように幅があるときの上限。 */
    val maxKbps: Double? = null,
    val note: String,
) {
    val isRange: Boolean get() = minKbps != null && maxKbps != null
    /** 「990 kbps」「330〜990 kbps」「可変」のような表示。 */
    val label: String
        get() = when {
            kbps != null -> "${CodecMath.fmtKbps(kbps)} kbps"
            isRange -> "${CodecMath.fmtKbps(minKbps!!)}〜${CodecMath.fmtKbps(maxKbps!!)} kbps"
            else -> "可変"
        }
}

/** コーデック情報の読み替えとビットレートの目安（Android の公開定数と AOSP の実装に合わせる）。 */
object CodecMath {
    const val ID_SBC = 0L
    const val ID_AAC = 2L
    const val ID_APTX = 0x1004fffL
    const val ID_APTX_HD = 0x2400d7ffL
    const val ID_LDAC = 0xaa012dffL
    const val ID_OPUS = 0x100e0ffL
    const val ID_LHDC_V5 = 0x4c35053affL

    fun kindOf(codecId: Long?, codecType: Int, rawName: String?): CodecKind {
        when (codecId) {
            ID_SBC -> return CodecKind.SBC
            ID_AAC -> return CodecKind.AAC
            ID_APTX -> return CodecKind.APTX
            ID_APTX_HD -> return CodecKind.APTX_HD
            ID_LDAC -> return CodecKind.LDAC
            ID_OPUS -> return CodecKind.OPUS
            ID_LHDC_V5 -> return CodecKind.LHDC
        }
        if (codecId == null) {
            when (codecType) {
                0 -> return CodecKind.SBC
                1 -> return CodecKind.AAC
                2 -> return CodecKind.APTX
                3 -> return CodecKind.APTX_HD
                4 -> return CodecKind.LDAC
                5 -> return CodecKind.LC3
                6 -> return CodecKind.OPUS
            }
        }
        val n = rawName?.lowercase(Locale.ROOT)?.replace(Regex("[^a-z0-9]"), "") ?: return CodecKind.OTHER
        return when {
            n.startsWith("aptxadaptive") -> CodecKind.APTX_ADAPTIVE
            n.startsWith("aptxhd") -> CodecKind.APTX_HD
            n.startsWith("aptx") -> CodecKind.APTX
            n.startsWith("ldac") -> CodecKind.LDAC
            n.startsWith("lhdc") -> CodecKind.LHDC
            n.startsWith("opus") -> CodecKind.OPUS
            n.startsWith("lc3") -> CodecKind.LC3
            n.startsWith("aac") -> CodecKind.AAC
            n.startsWith("sbc") -> CodecKind.SBC
            else -> CodecKind.OTHER
        }
    }

    fun displayName(kind: CodecKind, rawName: String?): String = when (kind) {
        CodecKind.SBC -> "SBC"
        CodecKind.AAC -> "AAC"
        CodecKind.APTX -> "aptX"
        CodecKind.APTX_HD -> "aptX HD"
        CodecKind.APTX_ADAPTIVE -> "aptX Adaptive"
        CodecKind.LDAC -> "LDAC"
        CodecKind.LC3 -> "LC3"
        CodecKind.OPUS -> "Opus"
        CodecKind.LHDC -> rawName?.takeIf { it.isNotBlank() } ?: "LHDC"
        CodecKind.OTHER -> rawName?.takeIf { it.isNotBlank() } ?: "不明"
    }

    /** BluetoothCodecConfig のサンプルレートのビット値を Hz に。 */
    fun sampleRateHz(bits: Int): Int? = when (bits) {
        0x1 -> 44100
        0x2 -> 48000
        0x4 -> 88200
        0x8 -> 96000
        0x10 -> 176400
        0x20 -> 192000
        else -> null
    }

    fun bitsPerSample(bits: Int): Int? = when (bits) {
        0x1 -> 16
        0x2 -> 24
        0x4 -> 32
        else -> null
    }

    fun channelLabel(mode: Int): String? = when (mode) {
        1 -> "モノラル"
        2 -> "ステレオ"
        else -> null
    }

    fun sampleRateLabel(hz: Int?): String? = hz?.let {
        if (it % 1000 == 0) "${it / 1000} kHz" else String.format(Locale.ROOT, "%.1f kHz", it / 1000.0)
    }

    /** LDAC の音質モード（codecSpecific1 の下 1 桁 AOSP の A2DP_VendorGetBitRateLdac と同じ読み方）。 */
    enum class LdacMode(val label: String) { HQ("音質優先（HQ）"), SQ("標準（SQ）"), MQ("接続優先（MQ）"), ABR("自動（ABR）") }

    fun ldacMode(codecSpecific1: Long): LdacMode = when ((codecSpecific1 % 10).toInt()) {
        0 -> LdacMode.HQ
        1 -> LdacMode.SQ
        2 -> LdacMode.MQ
        else -> LdacMode.ABR
    }

    private fun is441Family(hz: Int?) = hz == 44100 || hz == 88200 || hz == 176400

    fun estimate(info: CodecInfo): BitrateEstimate {
        val hz = info.sampleRateHz
        return when (info.kind) {
            CodecKind.SBC -> BitrateEstimate(328.0, note = "SBC の標準的な設定での値（EDR 非対応の機器では 229 kbps 程度）")
            CodecKind.AAC -> BitrateEstimate(note = "AAC は可変ビットレートなので数値は出しません")
            CodecKind.APTX -> BitrateEstimate((hz ?: 48000) * 16 * 2 / 4.0 / 1000, note = "aptX は 16bit を 4 分の 1 に圧縮する固定レート")
            CodecKind.APTX_HD -> BitrateEstimate((hz ?: 48000) * 24 * 2 / 4.0 / 1000, note = "aptX HD は 24bit を 4 分の 1 に圧縮する固定レート")
            CodecKind.LDAC -> {
                val top = if (is441Family(hz)) 909.0 else 990.0
                when (ldacMode(info.codecSpecific1)) {
                    LdacMode.HQ -> BitrateEstimate(top, note = "LDAC 音質優先の値")
                    LdacMode.SQ -> BitrateEstimate(top * 2 / 3, note = "LDAC 標準の値")
                    LdacMode.MQ -> BitrateEstimate(top / 3, note = "LDAC 接続優先の値")
                    LdacMode.ABR -> BitrateEstimate(minKbps = top / 3, maxKbps = top, note = "ABR は電波の状態で自動に上下するので幅で出します")
                }
            }
            CodecKind.OPUS -> if (info.channelMode == 1) BitrateEstimate(128.0, note = "Opus モノラルの既定値")
            else BitrateEstimate(256.0, note = "Opus ステレオの既定値")
            else -> BitrateEstimate(note = "このコーデックは可変ビットレートか値がわからないので数値は出しません")
        }
    }

    fun fmtKbps(v: Double): String =
        if (Math.abs(v - Math.rint(v)) < 0.05) Math.rint(v).toLong().toString() else String.format(Locale.ROOT, "%.1f", v)

    /** 「96 kHz / 24 bit / ステレオ」のような 1 行。 */
    fun formatLine(info: CodecInfo): String = listOfNotNull(
        sampleRateLabel(info.sampleRateHz),
        info.bitsPerSample?.let { "${it} bit" },
        channelLabel(info.channelMode),
    ).joinToString(" / ")

    /** 履歴に残す 1 行（コーデック名 形式 ビットレート目安）。 */
    fun summary(info: CodecInfo): String {
        val parts = mutableListOf(info.displayName)
        if (info.kind == CodecKind.LDAC) parts += ldacMode(info.codecSpecific1).name
        formatLine(info).takeIf { it.isNotEmpty() }?.let { parts += it }
        val e = estimate(info)
        if (e.kbps != null || e.isRange) parts += "${e.label}（目安）"
        return parts.joinToString("  ")
    }

    /** 変化を見分けるための値（名前と形式と LDAC モード）。 */
    fun signature(info: CodecInfo): String = listOf(
        info.displayName, info.sampleRateHz, info.bitsPerSample, info.channelMode,
        if (info.kind == CodecKind.LDAC) ldacMode(info.codecSpecific1).name else "",
    ).joinToString("|")
}

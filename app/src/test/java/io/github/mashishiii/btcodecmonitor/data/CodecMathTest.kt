package io.github.mashishiii.btcodecmonitor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodecMathTest {
    private fun ldac(cs1: Long, hz: Int = 96000) = CodecInfo(codecType = 4, sampleRateHz = hz, bitsPerSample = 24, channelMode = 2, codecSpecific1 = cs1)

    @Test fun kindFromExtendedId() {
        assertEquals(CodecKind.LDAC, CodecMath.kindOf(0xaa012dffL, 1000000, "LDAC"))
        assertEquals(CodecKind.APTX_HD, CodecMath.kindOf(0x2400d7ffL, 3, null))
        assertEquals(CodecKind.AAC, CodecMath.kindOf(2L, 1, null))
        assertEquals(CodecKind.LHDC, CodecMath.kindOf(0x4c35053affL, 1000000, "LHDC V5"))
    }

    @Test fun kindFromLegacyType() {
        assertEquals(CodecKind.SBC, CodecMath.kindOf(null, 0, null))
        assertEquals(CodecKind.AAC, CodecMath.kindOf(null, 1, null))
        assertEquals(CodecKind.OPUS, CodecMath.kindOf(null, 6, null))
    }

    @Test fun unknownIdFallsBackToName() {
        assertEquals(CodecKind.APTX_ADAPTIVE, CodecMath.kindOf(0x12345L, 1000000, "aptX Adaptive"))
        assertEquals(CodecKind.OTHER, CodecMath.kindOf(0x12345L, 1000000, "Foo"))
        assertEquals("Foo", CodecMath.displayName(CodecKind.OTHER, "Foo"))
    }

    @Test fun sampleRateAndBits() {
        assertEquals(44100, CodecMath.sampleRateHz(0x1))
        assertEquals(96000, CodecMath.sampleRateHz(0x8))
        assertEquals(192000, CodecMath.sampleRateHz(0x20))
        assertNull(CodecMath.sampleRateHz(0))
        assertEquals(24, CodecMath.bitsPerSample(0x2))
        assertEquals("44.1 kHz", CodecMath.sampleRateLabel(44100))
        assertEquals("96 kHz", CodecMath.sampleRateLabel(96000))
    }

    @Test fun ldacModes() {
        assertEquals(CodecMath.LdacMode.HQ, CodecMath.ldacMode(1000))
        assertEquals(CodecMath.LdacMode.SQ, CodecMath.ldacMode(1001))
        assertEquals(CodecMath.LdacMode.MQ, CodecMath.ldacMode(1002))
        assertEquals(CodecMath.LdacMode.ABR, CodecMath.ldacMode(1003))
    }

    @Test fun ldacBitrates() {
        assertEquals(990.0, CodecMath.estimate(ldac(1000)).kbps!!, 0.01)
        assertEquals(660.0, CodecMath.estimate(ldac(1001)).kbps!!, 0.01)
        assertEquals(330.0, CodecMath.estimate(ldac(1002)).kbps!!, 0.01)
        assertEquals(909.0, CodecMath.estimate(ldac(1000, 44100)).kbps!!, 0.01)
        assertEquals(606.0, CodecMath.estimate(ldac(1001, 88200)).kbps!!, 0.01)
        assertEquals(303.0, CodecMath.estimate(ldac(1002, 44100)).kbps!!, 0.01)
        val abr = CodecMath.estimate(ldac(1003))
        assertNull(abr.kbps)
        assertTrue(abr.isRange)
        assertEquals("330〜990 kbps", abr.label)
    }

    @Test fun otherBitrates() {
        assertEquals(328.0, CodecMath.estimate(CodecInfo(codecType = 0)).kbps!!, 0.01)
        assertNull(CodecMath.estimate(CodecInfo(codecType = 1)).kbps)
        assertEquals("可変", CodecMath.estimate(CodecInfo(codecType = 1)).label)
        assertEquals(352.8, CodecMath.estimate(CodecInfo(codecType = 2, sampleRateHz = 44100)).kbps!!, 0.01)
        assertEquals(384.0, CodecMath.estimate(CodecInfo(codecType = 2, sampleRateHz = 48000)).kbps!!, 0.01)
        assertEquals(529.2, CodecMath.estimate(CodecInfo(codecType = 3, sampleRateHz = 44100)).kbps!!, 0.01)
        assertEquals(576.0, CodecMath.estimate(CodecInfo(codecType = 3, sampleRateHz = 48000)).kbps!!, 0.01)
        assertEquals(256.0, CodecMath.estimate(CodecInfo(codecType = 6, channelMode = 2)).kbps!!, 0.01)
        assertEquals(128.0, CodecMath.estimate(CodecInfo(codecType = 6, channelMode = 1)).kbps!!, 0.01)
        assertNull(CodecMath.estimate(CodecInfo(codecType = 5)).kbps)
    }

    @Test fun formatting() {
        assertEquals("352.8", CodecMath.fmtKbps(352.8))
        assertEquals("990", CodecMath.fmtKbps(990.0))
        assertEquals("96 kHz / 24 bit / ステレオ", CodecMath.formatLine(ldac(1000)))
        assertEquals("LDAC  HQ  96 kHz / 24 bit / ステレオ  990 kbps（目安）", CodecMath.summary(ldac(1000)))
    }

    @Test fun signatureTracksLdacModeOnlyForLdac() {
        assertTrue(CodecMath.signature(ldac(1000)) != CodecMath.signature(ldac(1001)))
        val aac1 = CodecInfo(codecType = 1, sampleRateHz = 44100, codecSpecific1 = 1)
        val aac2 = aac1.copy(codecSpecific1 = 2)
        assertEquals(CodecMath.signature(aac1), CodecMath.signature(aac2))
    }
}

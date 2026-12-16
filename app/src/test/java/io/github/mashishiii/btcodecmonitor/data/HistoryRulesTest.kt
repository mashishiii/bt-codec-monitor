package io.github.mashishiii.btcodecmonitor.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryRulesTest {
    private val aac = CodecInfo(codecType = 1, sampleRateHz = 44100, bitsPerSample = 16, channelMode = 2)
    private val ldac = CodecInfo(codecType = 4, sampleRateHz = 96000, bitsPerSample = 24, channelMode = 2, codecSpecific1 = 1000)
    private fun dev(codec: CodecInfo?, addr: String = "AA:BB") = DeviceReading(addr, "WF-1000XM5", true, codec)

    @Test fun firstTickRecordsOnlyNewCodec() {
        val out = HistoryRules.diff(null, listOf(dev(ldac)), emptyMap(), 1)
        assertEquals(1, out.size)
        assertEquals(EventKind.OBSERVED, out[0].kind)
        assertEquals(990.0, out[0].kbps!!, 0.01)
        val again = HistoryRules.diff(null, listOf(dev(ldac)), mapOf("AA:BB" to out[0].signature!!), 2)
        assertTrue(again.isEmpty())
    }

    @Test fun connectChangeDisconnect() {
        val c = HistoryRules.diff(emptyList(), listOf(dev(aac)), emptyMap(), 1)
        assertEquals(listOf(EventKind.CONNECT), c.map { it.kind })
        val sig = HistoryRules.lastSignatures(c)
        val ch = HistoryRules.diff(listOf(dev(aac)), listOf(dev(ldac)), sig, 2)
        assertEquals(listOf(EventKind.CHANGE), ch.map { it.kind })
        assertTrue(ch[0].text.startsWith("AAC → LDAC"))
        val same = HistoryRules.diff(listOf(dev(ldac)), listOf(dev(ldac)), HistoryRules.lastSignatures(c + ch), 3)
        assertTrue(same.isEmpty())
        val d = HistoryRules.diff(listOf(dev(ldac)), emptyList(), HistoryRules.lastSignatures(c + ch), 4)
        assertEquals(listOf(EventKind.DISCONNECT), d.map { it.kind })
        assertTrue(HistoryRules.lastSignatures(c + ch + d).isEmpty())
    }

    @Test fun ldacModeChangeIsRecorded() {
        val sq = ldac.copy(codecSpecific1 = 1001)
        val sig = mapOf("AA:BB" to CodecMath.signature(ldac))
        val out = HistoryRules.diff(listOf(dev(ldac)), listOf(dev(sq)), sig, 1)
        assertEquals(1, out.size)
        assertEquals(660.0, out[0].kbps!!, 0.01)
    }

    @Test fun keepsLatest500() {
        val e = HistoryEntry(0, "A", "x", EventKind.CHANGE, "t")
        var list = emptyList<HistoryEntry>()
        repeat(520) { list = HistoryRules.append(list, listOf(e.copy(time = it.toLong()))) }
        assertEquals(500, list.size)
        assertEquals(20L, list.first().time)
        assertEquals(519L, list.last().time)
    }

    @Test fun serviceReplyRoundTrip() {
        val reply = ServiceReply(listOf(dev(ldac).copy(selectable = listOf("SBC", "AAC", "LDAC"))))
        val s = Json.encodeToString(ServiceReply.serializer(), reply)
        assertEquals(reply, Json.decodeFromString(ServiceReply.serializer(), s))
    }
}

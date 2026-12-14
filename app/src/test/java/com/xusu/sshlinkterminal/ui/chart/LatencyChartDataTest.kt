package com.xusu.sshlinkterminal.ui.chart

import com.xusu.sshlinkterminal.data.ChartWindowRule
import com.xusu.sshlinkterminal.data.RttSample
import com.xusu.sshlinkterminal.data.SessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyChartDataTest {
    @Test
    fun `recycling the previous point retains the line crossing the left window boundary`() {
        val samples = listOf(RttSample(970L, 20L, 1, "a"), RttSample(1000L, 50L, 1, "a"))
        val data = buildLatencyChartData(samples, listOf(session("a")), ChartWindowRule.MINUTE, 1050L)
        val series = data.measuredSeries.single()
        assertEquals(listOf(RttSample(1000L, 50L, 1, "a")), series.samples)
        assertEquals(
            listOf(LatencyChartPoint(990L, 40.0), LatencyChartPoint(1000L, 50.0), LatencyChartPoint(1050L, 50.0)),
            series.points
        )
        assertEquals(2, samples.size)
    }

    @Test
    fun `sliding the minute window moves the clipped endpoint without losing the remaining curve`() {
        val samples = listOf(RttSample(970L, 20L, 1, "a"), RttSample(1000L, 50L, 1, "a"))
        for (now in 1031L..1059L) {
            val series = buildLatencyChartData(samples, listOf(session("a")), ChartWindowRule.MINUTE, now).measuredSeries.single()
            assertEquals(now - 60L, series.points.first().timestampSec)
            assertEquals(now, series.points.last().timestampSec)
            assertEquals(3, series.points.size)
        }
    }

    @Test
    fun `held endpoint disappears immediately on disconnect and does not become a measured sample`() {
        val samples = listOf(RttSample(995L, 12L, 1, "a"))
        val online = buildLatencyChartData(samples, listOf(session("a")), ChartWindowRule.MINUTE, 1000L)
        assertEquals(1, online.measuredSeries.single().samples.size)
        assertEquals(listOf(LatencyChartPoint(995L, 12.0), LatencyChartPoint(1000L, 12.0)), online.measuredSeries.single().points)
        val offline = buildLatencyChartData(samples, listOf(session("a", SessionState.DISCONNECTED)), ChartWindowRule.MINUTE, 1000L)
        assertTrue(offline.sessions.single().points.isEmpty())
        assertTrue(offline.showOfflineBaseline)
    }

    private fun session(id: String, state: SessionState = SessionState.CONNECTED, connectedAt: Long = 900L) =
        LatencyConnection(
            sessionId = id, label = "Host $id",
            state = state, connectedSinceMillis = connectedAt * 1000L
        )

    @Test
    fun `three simultaneous connections produce three measured series rather than a shared average`() {
        val sessions = listOf(session("a"), session("b"), session("c"))
        val samples = sessions.mapIndexed { index, session -> RttSample(995L, (index + 1) * 10L, 1, session.sessionId) }
        val data = buildLatencyChartData(samples, sessions, ChartWindowRule.MINUTE, 1000L)
        assertEquals(3, data.measuredSeries.size)
        assertEquals(listOf(10L, 20L, 30L), data.measuredSeries.map { it.samples.single().rttMs })
        assertFalse(data.showOfflineBaseline)
    }

    @Test
    fun `disconnect immediately removes the measured line and requests a gray offline baseline`() {
        val samples = listOf(RttSample(995L, 20L, 1, "a"))
        val data = buildLatencyChartData(samples, listOf(session("a", SessionState.DISCONNECTED)), ChartWindowRule.MINUTE, 1000L)
        assertTrue(data.measuredSeries.isEmpty())
        assertTrue(data.showOfflineBaseline)
        assertEquals(20L, samples.single().rttMs)
    }

    @Test
    fun `disconnecting one session preserves the other two independent lines`() {
        val sessions = listOf(session("a"), session("b", SessionState.RECONNECTING), session("c"))
        val samples = listOf("a", "b", "c").map { RttSample(995L, 20L, 1, it) }
        val data = buildLatencyChartData(samples, sessions, ChartWindowRule.MINUTE, 1000L)
        assertEquals(listOf("a", "c"), data.measuredSeries.map { it.sessionId })
        assertTrue(data.showOfflineBaseline)
    }

    @Test
    fun `reconnect never joins samples from the previous connection or invents new RTT values`() {
        val oldSamples = listOf(RttSample(970L, 20L, 1, "a"), RttSample(985L, 35L, 1, "a"))
        val reconnected = session("a", connectedAt = 990L)
        val waiting = buildLatencyChartData(oldSamples, listOf(reconnected), ChartWindowRule.MINUTE, 1000L)
        assertTrue(waiting.measuredSeries.isEmpty())
        assertTrue(waiting.sessions.single().connected)
        val measured = buildLatencyChartData(oldSamples + RttSample(995L, 18L, 1, "a"), listOf(reconnected), ChartWindowRule.MINUTE, 1000L)
        assertEquals(listOf(18L), measured.measuredSeries.single().samples.map { it.rttMs })
    }

    @Test
    fun `windows use current time and never fall back to expired or unidentified samples`() {
        val samples = listOf(RttSample(920L, 80L, 1, "a"), RttSample(995L, 25L, 1))
        val minute = buildLatencyChartData(samples, listOf(session("a")), ChartWindowRule.MINUTE, 1000L)
        assertTrue(minute.measuredSeries.isEmpty())
        val hour = buildLatencyChartData(samples, listOf(session("a")), ChartWindowRule.HOUR, 1000L)
        assertEquals(listOf(80L), hour.measuredSeries.single().samples.map { it.rttMs })
    }

    @Test
    fun `no sessions produce only an offline baseline with no synthetic RTT samples`() {
        val data = buildLatencyChartData(emptyList(), emptyList(), ChartWindowRule.DAY, 100_000L)
        assertTrue(data.showOfflineBaseline)
        assertTrue(data.measuredSeries.isEmpty())
        assertEquals(13_600L, data.startSec)
        assertEquals(100_000L, data.endSec)
    }
}

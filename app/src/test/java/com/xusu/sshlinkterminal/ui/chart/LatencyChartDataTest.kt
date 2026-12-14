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
        assertEquals(samples, offline.measuredSeries.single().samples)
        assertEquals(listOf(LatencyChartPoint(995L, 12.0)), offline.measuredSeries.single().points)
        assertFalse(offline.measuredSeries.single().live)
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
    fun `disconnect retains the measured history and requests a gray offline baseline`() {
        val samples = listOf(RttSample(995L, 20L, 1, "a"))
        val data = buildLatencyChartData(samples, listOf(session("a", SessionState.DISCONNECTED)), ChartWindowRule.MINUTE, 1000L)
        assertEquals(samples, data.measuredSeries.single().samples)
        assertEquals(listOf(LatencyChartPoint(995L, 20.0)), data.measuredSeries.single().points)
        assertTrue(data.showOfflineBaseline)
        assertEquals(20L, samples.single().rttMs)
    }

    @Test
    fun `disconnecting one session preserves the other two independent lines`() {
        val sessions = listOf(session("a"), session("b", SessionState.RECONNECTING), session("c"))
        val samples = listOf("a", "b", "c").map { RttSample(995L, 20L, 1, it) }
        val data = buildLatencyChartData(samples, sessions, ChartWindowRule.MINUTE, 1000L)
        assertEquals(listOf("a", "b", "c"), data.measuredSeries.map { it.sessionId })
        assertEquals(listOf(LatencyChartPoint(995L, 20.0)), data.measuredSeries.single { it.sessionId == "b" }.points)
        assertTrue(data.showOfflineBaseline)
    }

    @Test
    fun `reconnect never joins samples from the previous connection or invents new RTT values`() {
        val oldSamples = listOf(RttSample(970L, 20L, 1, "a"), RttSample(985L, 35L, 1, "a"))
        val reconnected = session("a", connectedAt = 990L)
        val waiting = buildLatencyChartData(oldSamples, listOf(reconnected), ChartWindowRule.MINUTE, 1000L)
        assertEquals(oldSamples, waiting.measuredSeries.single().samples)
        assertEquals(985L, waiting.measuredSeries.single().points.last().timestampSec)
        assertFalse(waiting.measuredSeries.single().live)
        assertTrue(waiting.sessions.single().connected)
        val measured = buildLatencyChartData(oldSamples + RttSample(995L, 18L, 1, "a"), listOf(reconnected), ChartWindowRule.MINUTE, 1000L)
        assertEquals(2, measured.measuredSeries.size)
        assertEquals(oldSamples, measured.measuredSeries.single { !it.live }.samples)
        val current = measured.measuredSeries.single { it.live }
        assertEquals(listOf(18L), current.samples.map { it.rttMs })
        assertEquals(995L, current.points.first().timestampSec)
    }

    @Test
    fun `all disconnected sessions keep the measured time window instead of drifting off screen`() {
        val samples = listOf(RttSample(970L, 12L, 1, "a"), RttSample(995L, 18L, 1, "a"))
        val offlineSessions = listOf(session("a", SessionState.DISCONNECTED))
        val first = buildLatencyChartData(samples, offlineSessions, ChartWindowRule.MINUTE, 1000L)
        val later = buildLatencyChartData(samples, offlineSessions, ChartWindowRule.MINUTE, 10_000L)
        assertEquals(first, later)
        assertEquals(995L, later.endSec)
        assertEquals(samples, later.measuredSeries.single().samples)
    }

    @Test
    fun `recorded connection batches stay separate after disconnect and a later reconnect`() {
        val old = listOf(RttSample(970L, 12L, 1, "a", 900_000L), RttSample(980L, 16L, 1, "a", 900_000L))
        val current = listOf(RttSample(995L, 25L, 1, "a", 990_000L))
        val online = buildLatencyChartData(old + current, listOf(session("a", connectedAt = 990L)), ChartWindowRule.MINUTE, 1000L)
        assertEquals(2, online.measuredSeries.size)
        assertEquals(listOf(970L, 980L), online.measuredSeries.single { !it.live }.points.map { it.timestampSec })
        assertEquals(listOf(995L, 1000L), online.measuredSeries.single { it.live }.points.map { it.timestampSec })
        val offline = buildLatencyChartData(old + current, listOf(session("a", SessionState.DISCONNECTED)), ChartWindowRule.MINUTE, 1010L)
        assertEquals(2, offline.measuredSeries.size)
        assertEquals(3, offline.measuredSeries.sumOf { it.samples.size })
        assertTrue(offline.measuredSeries.none { it.live })
    }

    @Test
    fun `left boundary interpolation never bridges an old and a new connection batch`() {
        val samples = listOf(RttSample(970L, 10L, 1, "a", 900_000L), RttSample(1000L, 50L, 1, "a", 990_000L))
        val data = buildLatencyChartData(samples, listOf(session("a", connectedAt = 990L)), ChartWindowRule.MINUTE, 1050L)
        val latest = data.measuredSeries.single()
        assertEquals(listOf(LatencyChartPoint(1000L, 50.0), LatencyChartPoint(1050L, 50.0)), latest.points)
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

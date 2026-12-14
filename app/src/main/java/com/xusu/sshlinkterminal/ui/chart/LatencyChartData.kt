package com.xusu.sshlinkterminal.ui.chart

import com.xusu.sshlinkterminal.data.ChartWindowRule
import com.xusu.sshlinkterminal.data.RttSample
import com.xusu.sshlinkterminal.data.SessionState

internal data class LatencyConnection(
    val sessionId: String,
    val label: String,
    val state: SessionState,
    val connectedSinceMillis: Long?
)

internal data class SessionLatencySeries(
    val sessionId: String,
    val label: String,
    val state: SessionState,
    val samples: List<RttSample>,
    val points: List<LatencyChartPoint>
) {
    val connected: Boolean get() = state == SessionState.CONNECTED
}

/** Render geometry may contain clipped/held endpoints; only RttSample represents an actual probe. */
internal data class LatencyChartPoint(val timestampSec: Long, val rttMs: Double)

internal data class LatencyChartData(
    val startSec: Long,
    val endSec: Long,
    val sessions: List<SessionLatencySeries>
) {
    val measuredSeries: List<SessionLatencySeries> get() = sessions.filter { it.samples.isNotEmpty() }
    val showOfflineBaseline: Boolean get() = sessions.any { !it.connected } || measuredSeries.isEmpty()
}

internal fun buildLatencyChartData(
    samples: List<RttSample>,
    sessions: Collection<LatencyConnection>,
    window: ChartWindowRule,
    nowSec: Long
): LatencyChartData {
    val horizonSec = when (window) {
        ChartWindowRule.MINUTE -> 60L
        ChartWindowRule.HOUR -> 3_600L
        ChartWindowRule.DAY -> 86_400L
    }
    val startSec = nowSec - horizonSec
    val samplesBySession = samples.groupBy { it.sessionId }
    val series = sessions.map { session ->
        val connected = session.state == SessionState.CONNECTED
        // A reconnect starts a new measured interval; never connect a line across an offline period.
        val connectionStart = session.connectedSinceMillis?.div(1000L)
        val connectionSamples = if (connected && connectionStart != null) {
            samplesBySession[session.sessionId].orEmpty()
                .filter { it.timestampSec in connectionStart..nowSec }
                .sortedBy { it.timestampSec }
        } else {
            emptyList()
        }
        val sessionSamples = connectionSamples.filter { it.timestampSec >= startSec }
        val points = buildList {
            val first = sessionSamples.firstOrNull()
            val previous = connectionSamples.lastOrNull { it.timestampSec < startSec }
            if (first != null && previous != null && first.timestampSec > startSec) {
                val fraction = (startSec - previous.timestampSec).toDouble() / (first.timestampSec - previous.timestampSec)
                val boundaryRtt = previous.rttMs + (first.rttMs - previous.rttMs) * fraction
                add(LatencyChartPoint(startSec, boundaryRtt))
            }
            sessionSamples.forEach { add(LatencyChartPoint(it.timestampSec, it.rttMs.toDouble())) }
            val latest = sessionSamples.lastOrNull()
            if (latest != null && latest.timestampSec < nowSec) {
                add(LatencyChartPoint(nowSec, latest.rttMs.toDouble()))
            }
        }
        SessionLatencySeries(
            sessionId = session.sessionId,
            label = session.label,
            state = session.state,
            samples = sessionSamples,
            points = points
        )
    }
    return LatencyChartData(startSec, nowSec, series)
}

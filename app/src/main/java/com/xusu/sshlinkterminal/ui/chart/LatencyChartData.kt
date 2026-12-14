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
    val points: List<LatencyChartPoint>,
    val connectionStartedAtMillis: Long? = null,
    val live: Boolean = false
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
    val sessionIds = sessions.map { it.sessionId }.toSet()
    val knownSamples = samples.filter { it.sessionId in sessionIds && it.timestampSec <= nowSec }
    // Keep the last measured window available for inspection while every connection is offline.
    val endSec = if (sessions.any { it.state == SessionState.CONNECTED }) {
        nowSec
    } else {
        knownSamples.maxOfOrNull { it.timestampSec } ?: nowSec
    }
    val startSec = endSec - horizonSec
    val samplesBySession = knownSamples.groupBy { it.sessionId }
    val series = sessions.flatMap { session ->
        val connected = session.state == SessionState.CONNECTED
        val connectionStart = session.connectedSinceMillis
        val history = samplesBySession[session.sessionId].orEmpty().sortedBy { it.timestampSec }
        val batches = history.groupBy { sample ->
            // Older saved samples lack a batch ID. Only identify their current batch when its start is known.
            sample.connectionStartedAtMillis ?: connectionStart?.takeIf { sample.timestampSec >= it / 1000L }
        }
        if (batches.isEmpty()) {
            return@flatMap listOf(SessionLatencySeries(session.sessionId, session.label, session.state, emptyList(), emptyList()))
        }
        batches.map { (batchStart, connectionSamples) ->
            val live = connected && connectionStart != null && batchStart == connectionStart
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
                if (live && latest != null && latest.timestampSec < endSec) {
                    add(LatencyChartPoint(endSec, latest.rttMs.toDouble()))
                }
            }
            SessionLatencySeries(
                sessionId = session.sessionId,
                label = session.label,
                state = session.state,
                samples = sessionSamples,
                points = points,
                connectionStartedAtMillis = batchStart,
                live = live
            )
        }
    }
    return LatencyChartData(startSec, endSec, series)
}

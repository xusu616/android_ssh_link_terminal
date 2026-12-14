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
    val samples: List<RttSample>
) {
    val connected: Boolean get() = state == SessionState.CONNECTED
}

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
        val sessionSamples = if (connected && connectionStart != null) {
            samplesBySession[session.sessionId].orEmpty()
                .filter { it.timestampSec in maxOf(startSec, connectionStart)..nowSec }
                .sortedBy { it.timestampSec }
        } else {
            emptyList()
        }
        SessionLatencySeries(
            sessionId = session.sessionId,
            label = session.label,
            state = session.state,
            samples = sessionSamples
        )
    }
    return LatencyChartData(startSec, nowSec, series)
}

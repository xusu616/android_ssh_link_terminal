package com.xusu.sshlinkterminal.ui.chart

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.BaseAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.marker.LineCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.Component
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.xusu.sshlinkterminal.data.ChartWindowRule
import com.xusu.sshlinkterminal.data.RttSample
import com.xusu.sshlinkterminal.data.SessionState
import com.xusu.sshlinkterminal.ssh.SessionUiSnapshot
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

private val AXIS_TIME_SECONDS = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)
private val AXIS_TIME_MINUTES = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
private val AXIS_DATE_TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.US)
private val OFFLINE_LINE_COLOR = Color(0xFF64748B)

private fun sessionLatencyColor(sessionId: String): Color {
    // A 137-degree step keeps consecutive session IDs visually distinct without changing colors on removal.
    val hue = Math.floorMod(sessionId.hashCode().toLong() * 137L, 360L).toFloat()
    return Color.hsv(hue, saturation = 0.6f, value = 0.95f)
}

private fun formatLatencyAxisTime(value: Double, spanSec: Double): String {
    val dt = LocalDateTime.ofInstant(Instant.ofEpochSecond(value.toLong()), ZoneId.systemDefault())
    val fmt = when {
        spanSec <= 120.0 -> AXIS_TIME_SECONDS
        spanSec <= 24.0 * 3600.0 -> AXIS_TIME_MINUTES
        else -> AXIS_DATE_TIME
    }
    return dt.format(fmt)
}

private class StableTimeAxisItemPlacer(
    private val labelCount: Int,
    private val edgeInsetFraction: Double
) : HorizontalAxis.ItemPlacer by HorizontalAxis.ItemPlacer.aligned(addExtremeLabelPadding = false) {

    override fun getLabelValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float
    ): List<Double> {
        val start = visibleXRange.start.coerceAtLeast(fullXRange.start)
        val end = visibleXRange.endInclusive.coerceAtMost(fullXRange.endInclusive)
        val length = end - start
        if (!start.isFinite() || !end.isFinite() || length <= 0.0) return emptyList()
        val count = labelCount.coerceAtLeast(2)
        val inset = edgeInsetFraction.coerceIn(0.0, 0.45)
        val usable = 1.0 - inset * 2.0
        return List(count) { idx ->
            val p = idx.toDouble() / (count - 1).toDouble()
            start + length * (inset + usable * p)
        }
    }

    override fun getStartLayerMargin(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        tickThickness: Float,
        maxLabelWidth: Float
    ): Float = 0f

    override fun getEndLayerMargin(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        tickThickness: Float,
        maxLabelWidth: Float
    ): Float = 0f
}

private class PeakLatencyMarker(
    private val halo: Component,
    private val dot: Component,
    private val dotSize: Dp,
    private val haloSize: Dp,
    private val expectedY: Double
) : CartesianMarker {
    override fun drawOverLayers(
        context: CartesianDrawingContext,
        targets: List<CartesianMarker.Target>
    ) {
        val dotHalf = with(context.density) { dotSize.toPx() } / 2f
        val haloHalf = with(context.density) { haloSize.toPx() } / 2f
        targets.forEach { target ->
            val lineTarget = target as? LineCartesianLayerMarkerTarget ?: return@forEach
            val point = lineTarget.points.firstOrNull { abs(it.entry.y - expectedY) < 0.5 } ?: return@forEach
            halo.draw(context, target.canvasX - haloHalf, point.canvasY - haloHalf, target.canvasX + haloHalf, point.canvasY + haloHalf)
            dot.draw(context, target.canvasX - dotHalf, point.canvasY - dotHalf, target.canvasX + dotHalf, point.canvasY + dotHalf)
        }
    }
}

@Composable
fun SshLatencyChart(
    samples: List<RttSample>,
    sessions: Collection<SessionUiSnapshot>,
    windowRule: ChartWindowRule,
    accentColor: Color,
    modifier: Modifier = Modifier,
    animateAxisSwitch: Boolean = true
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    var lastWindowRule by remember { mutableStateOf(windowRule) }
    var isWindowTransition by remember { mutableStateOf(false) }
    if (windowRule != lastWindowRule) {
        lastWindowRule = windowRule
        isWindowTransition = true
    }
    LaunchedEffect(isWindowTransition) {
        if (isWindowTransition) {
            delay(420L)
            isWindowTransition = false
        }
    }
    var nowSec by remember { mutableStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowSec = System.currentTimeMillis() / 1000L
        }
    }
    // Terminal output changes snapshots frequently; only connection metadata can invalidate the chart model.
    val connections = sessions.sortedWith(compareBy<SessionUiSnapshot> { it.hostId }.thenBy { it.sessionIndex }).map {
        LatencyConnection(
            sessionId = it.sessionId,
            label = if (it.sessionIndex <= 1) it.hostName else "${it.hostName} #${it.sessionIndex}",
            state = it.state,
            connectedSinceMillis = it.connectedSinceMillis
        )
    }
    val chartData = remember(samples, connections, windowRule, nowSec) {
        buildLatencyChartData(samples, connections, windowRule, nowSec)
    }
    val measuredSeries = chartData.measuredSeries
    val peakSample = remember(measuredSeries) { measuredSeries.flatMap { it.samples }.maxByOrNull { it.rttMs } }

    LaunchedEffect(chartData) {
        modelProducer.runTransaction {
            lineSeries {
                measuredSeries.forEach { connection ->
                    series(connection.samples.map { it.timestampSec }, connection.samples.map { it.rttMs })
                }
                if (chartData.showOfflineBaseline) {
                    // This is an offline indicator, never a synthetic RTT measurement or persisted sample.
                    series(listOf(chartData.startSec, chartData.endSec), listOf(0, 0))
                }
            }
        }
    }

    val axisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
    val xFormatter = remember {
        CartesianValueFormatter { context, value, _ ->
            formatLatencyAxisTime(value, context.ranges.xLength)
        }
    }
    val yFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            "${value.roundToInt()} ms"
        }
    }
    val rangeProvider = remember(chartData.startSec, chartData.endSec) {
        object : CartesianLayerRangeProvider {
            override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore): Double = chartData.startSec.toDouble()

            override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore): Double = chartData.endSec.toDouble()

            override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = 0.0

            override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore): Double =
                maxOf(5.0, ceil(maxY / 5.0) * 5.0)
        }
    }
    val itemPlacer = remember(windowRule) {
        when (windowRule) {
            ChartWindowRule.MINUTE -> StableTimeAxisItemPlacer(labelCount = 3, edgeInsetFraction = 0.18)
            ChartWindowRule.HOUR -> StableTimeAxisItemPlacer(labelCount = 3, edgeInsetFraction = 0.18)
            ChartWindowRule.DAY -> StableTimeAxisItemPlacer(labelCount = 3, edgeInsetFraction = 0.18)
        }
    }

    val peakColor = peakSample?.let { sessionLatencyColor(it.sessionId) } ?: accentColor
    val peakHalo = rememberShapeComponent(fill = Fill(peakColor.copy(alpha = 0.22f)), shape = CircleShape)
    val peakDot = rememberShapeComponent(fill = Fill(peakColor), shape = CircleShape)
    val peakMarker = remember(peakHalo, peakDot, peakSample) {
        PeakLatencyMarker(
            halo = peakHalo,
            dot = peakDot,
            dotSize = 7.dp,
            haloSize = 18.dp,
            expectedY = peakSample?.rttMs?.toDouble() ?: Double.NaN
        )
    }

    val chartLines = measuredSeries.map { connection ->
        val color = sessionLatencyColor(connection.sessionId)
        val point = rememberShapeComponent(fill = Fill(color), shape = CircleShape)
        LineCartesianLayer.rememberLine(
            fill = LineCartesianLayer.LineFill.single(Fill(color)),
            stroke = LineCartesianLayer.LineStroke.Continuous(thickness = 2.dp, cap = StrokeCap.Round),
            pointProvider = LineCartesianLayer.PointProvider.single(LineCartesianLayer.Point(point, 3.dp))
        )
    }.toMutableList()
    if (chartData.showOfflineBaseline) {
        chartLines += LineCartesianLayer.rememberLine(
            fill = LineCartesianLayer.LineFill.single(Fill(OFFLINE_LINE_COLOR)),
            stroke = LineCartesianLayer.LineStroke.Continuous(thickness = 1.5.dp)
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    rangeProvider = rangeProvider,
                    lineProvider = LineCartesianLayer.LineProvider.series(chartLines)
                ),
                startAxis = VerticalAxis.rememberStart(
                    guideline = null,
                    label = rememberAxisLabelComponent(
                        overflow = TextOverflow.Visible,
                        style = TextStyle(fontSize = 10.sp, color = axisLabelColor)
                    ),
                    size = BaseAxis.Size.Fixed(54.dp),
                    valueFormatter = yFormatter
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    line = null,
                    guideline = null,
                    label = rememberAxisLabelComponent(
                        overflow = TextOverflow.Visible,
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = axisLabelColor)
                    ),
                    itemPlacer = itemPlacer,
                    valueFormatter = xFormatter
                ),
                layerPadding = { CartesianLayerPadding() },
                persistentMarkers = {
                    if (peakSample != null && peakSample.rttMs > 0L) {
                        peakMarker.at(peakSample.timestampSec.toDouble())
                    }
                }
            ),
            modelProducer = modelProducer,
            modifier = Modifier.fillMaxWidth().weight(1f),
            zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
            scrollState = rememberVicoScrollState(scrollEnabled = false),
            // Animate axis compression/expansion on M/H/D switches when enabled, while keeping live sample appends jitter-free.
            animationSpec = if (animateAxisSwitch && isWindowTransition) {
                tween(durationMillis = 360, easing = FastOutSlowInEasing)
            } else {
                null
            },
            animateIn = false
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            chartData.sessions.forEach { connection ->
                val color = if (connection.connected) sessionLatencyColor(connection.sessionId) else OFFLINE_LINE_COLOR
                val status = when {
                    connection.state == SessionState.CONNECTING -> "连接中"
                    connection.state == SessionState.RECONNECTING -> "重连中"
                    connection.state == SessionState.AWAITING_INPUT || connection.state == SessionState.AWAITING_OAUTH -> "等待认证"
                    !connection.connected -> "已断开"
                    connection.samples.isEmpty() -> "等待采样"
                    else -> "${connection.samples.last().rttMs}ms"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).background(color, CircleShape))
                    Spacer(Modifier.width(4.dp))
                    Text("${connection.label} · $status", color = color, fontSize = 10.sp)
                }
            }
            if (chartData.showOfflineBaseline) {
                Text("灰线：离线 / 暂无采样，不代表 0ms", color = OFFLINE_LINE_COLOR, fontSize = 10.sp)
            }
        }
    }
}

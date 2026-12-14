package com.xusu.sshlinkterminal.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun CurveColorButton(color: Color, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(34.dp).semantics { contentDescription = "修改曲线颜色" }) {
        Box(Modifier.size(16.dp).background(color, CircleShape).border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape))
    }
}

/** Reuses Free-Smart-lamp's hue/whiteness rings; only dialog confirmation commits the preview. */
@Composable
internal fun CurveColorDialog(initialColor: Color, onDismiss: () -> Unit, onConfirm: (Color) -> Unit) {
    var selection by remember(initialColor) { mutableStateOf(CurveColorSelection.fromArgb(initialColor.toArgb())) }
    val ringColors = CurveRingColors(
        high = MaterialTheme.colorScheme.surfaceVariant.toArgb(),
        outline = MaterialTheme.colorScheme.outline.toArgb(),
        primary = MaterialTheme.colorScheme.primary.toArgb()
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("曲线颜色") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AndroidView(
                    factory = { CurveColorRings(it, selection, ringColors) },
                    update = { rings ->
                        rings.onPreview = { selection = it }
                        rings.updateSelection(selection)
                    },
                    modifier = Modifier.size(200.dp)
                )
                Text("内圈选色相，外圈调白度")
                Text(String.format("#%06X", selection.argb and 0xFFFFFF))
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(Color(selection.argb)) }) { Text("确认") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private data class CurveRingColors(val high: Int, val outline: Int, val primary: Int)

@SuppressLint("ViewConstructor") // Private AndroidView factory, never inflated from XML.
private class CurveColorRings(context: Context, initial: CurveColorSelection, colors: CurveRingColors) : FrameLayout(context) {
    private val hueRing = ColorRingView(context, initial, RingKind.HUE, colors)
    private val whiteRing = ColorRingView(context, initial, RingKind.WHITENESS, colors)
    var onPreview: (CurveColorSelection) -> Unit = {}

    init {
        val density = resources.displayMetrics.density
        addView(whiteRing, LayoutParams((180 * density).roundToInt(), (180 * density).roundToInt(), Gravity.CENTER))
        addView(hueRing, LayoutParams((128 * density).roundToInt(), (128 * density).roundToInt(), Gravity.CENTER))
        val preview: (CurveColorSelection) -> Unit = {
            updateSelection(it)
            onPreview(it)
        }
        hueRing.onPreview = preview
        whiteRing.onPreview = preview
    }

    fun updateSelection(selection: CurveColorSelection) {
        hueRing.selection = selection
        whiteRing.selection = selection
    }
}

private enum class RingKind { HUE, WHITENESS }

/** Separate accessible range controls share a color preview and commit only on release. */
@SuppressLint("ViewConstructor") // Created by CurveColorDialog, never inflated from XML.
private class ColorRingView(
    context: Context,
    initial: CurveColorSelection,
    private val kind: RingKind,
    private val colors: CurveRingColors,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val density = resources.displayMetrics.density
    private val arcBounds = RectF()
    private var gradient: SweepGradient? = null
    private var gestureStart = initial
    var onPreview: (CurveColorSelection) -> Unit = {}
    var onColorSelected: (CurveColorSelection) -> Unit = {}
    var blockedBySystemColors = false
    var onBlockedInteraction: () -> Unit = {}
    var selection = initial
        set(value) {
            val hueChanged = field.hue != value.hue || field.baseValue != value.baseValue
            field = value
            if (hueChanged && kind == RingKind.WHITENESS) updateGradient()
            updateDescription()
            invalidate()
        }
    private val maximum get() = if (kind == RingKind.HUE) 360f else 100f
    private val value get() = if (kind == RingKind.HUE) selection.hue else selection.whiteness * 100f
    private val radius get() = min(width, height) / 2f - 12 * density

    init { isFocusable = true; isClickable = true; updateDescription() }

    private fun updateDescription() {
        contentDescription = if (kind == RingKind.HUE) {
            "颜色色环，色相 ${value.roundToInt()} 度"
        } else {
            "白度色环，白度 ${value.roundToInt()}%"
        }
    }

    private fun updateGradient() {
        val x = width / 2f
        val y = height / 2f
        gradient = if (kind == RingKind.HUE) {
            SweepGradient(x, y, intArrayOf(AndroidColor.RED, AndroidColor.YELLOW, AndroidColor.GREEN, AndroidColor.CYAN, AndroidColor.BLUE, AndroidColor.MAGENTA, AndroidColor.RED), null)
        } else {
            SweepGradient(x, y, intArrayOf(selection.copy(whiteness = 0f).argb, AndroidColor.WHITE, AndroidColor.WHITE), floatArrayOf(0f, 300f / 360f, 1f)).apply {
                setLocalMatrix(Matrix().apply { setRotate(120f, x, y) })
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { updateGradient() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val x = width / 2f
        val y = height / 2f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 16 * density
        paint.strokeCap = Paint.Cap.ROUND
        paint.shader = gradient
        if (kind == RingKind.HUE) canvas.drawCircle(x, y, radius, paint)
        else {
            paint.strokeCap = Paint.Cap.BUTT
            arcBounds.set(x - radius, y - radius, x + radius, y + radius)
            canvas.drawArc(arcBounds, 120f, 300f, false, paint)
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = selection.copy(whiteness = 0f).argb
            canvas.drawCircle(x - radius * 0.5f, y + radius * 0.8660254f, 8 * density, paint)
            paint.color = AndroidColor.WHITE
            canvas.drawCircle(x + radius * 0.5f, y + radius * 0.8660254f, 8 * density, paint)
        }
        paint.shader = null
        paint.style = Paint.Style.FILL
        if (kind == RingKind.HUE) {
            paint.color = colors.high
            canvas.drawCircle(x, y, radius - 18 * density, paint)
            paint.color = selection.argb
            canvas.drawCircle(x, y, radius - 23 * density, paint)
        }
        val angle = Math.toRadians(if (kind == RingKind.HUE) selection.hue.toDouble() else 120.0 + selection.whiteness * 300.0)
        val px = x + radius * cos(angle).toFloat()
        val py = y + radius * sin(angle).toFloat()
        // A dark outline keeps both handles visible against pale colors and white.
        paint.color = colors.outline
        canvas.drawCircle(px, py, 11 * density, paint)
        paint.color = AndroidColor.WHITE
        canvas.drawCircle(px, py, 9 * density, paint)
        paint.color = if (kind == RingKind.HUE) selection.copy(whiteness = 0f).argb else selection.argb
        canvas.drawCircle(px, py, 6 * density, paint)
        if (isFocused) {
            paint.style = Paint.Style.STROKE
            paint.color = colors.primary
            paint.strokeWidth = 2 * density
            canvas.drawCircle(x, y, min(width, height) / 2f - density, paint)
        }
    }

    private fun angle(x: Float, y: Float) = ((Math.toDegrees(atan2((y - height / 2f).toDouble(), (x - width / 2f).toDouble())) + 360) % 360).toFloat()

    private fun pick(x: Float, y: Float) {
        val hue = angle(x, y)
        val next = if (kind == RingKind.HUE) selection.copy(hue = hue) else {
            val offset = (hue - 120f + 360f) % 360f
            val clamped = when {
                offset <= 300f -> offset
                offset < 330f -> 300f
                else -> 0f
            }
            selection.copy(whiteness = clamped / 300f)
        }
        selection = next
        onPreview(next)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled && !blockedBySystemColors) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val distance = hypot(event.x - width / 2f, event.y - height / 2f)
                if (distance < radius - 13 * density || distance > radius + 12 * density) return false
                if (kind == RingKind.WHITENESS) {
                    val offset = (angle(event.x, event.y) - 120f + 360f) % 360f
                    // Include the rounded end caps so 0% and 100% are easy to touch.
                    if (offset > 315f && offset < 345f) return false
                }
                gestureStart = selection
                parent.requestDisallowInterceptTouchEvent(true)
                if (blockedBySystemColors) onBlockedInteraction()
                else { isPressed = true; pick(event.x, event.y) }
            }
            MotionEvent.ACTION_MOVE -> if (!blockedBySystemColors) pick(event.x, event.y)
            MotionEvent.ACTION_UP -> {
                isPressed = false
                parent.requestDisallowInterceptTouchEvent(false)
                if (!blockedBySystemColors) { pick(event.x, event.y); performClick() }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (!blockedBySystemColors) { selection = gestureStart; onPreview(gestureStart) }
                isPressed = false
                parent.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (blockedBySystemColors) onBlockedInteraction()
        else if (isEnabled) onColorSelected(selection)
        return true
    }

    private fun setValue(newValue: Float) {
        selection = if (kind == RingKind.HUE) selection.copy(hue = (newValue % 360f + 360f) % 360f)
        else selection.copy(whiteness = newValue.coerceIn(0f, 100f) / 100f)
        onPreview(selection)
        onColorSelected(selection)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (isEnabled && keyCode in listOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)) {
            val direction = if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) -1 else 1
            setValue(value + direction * if (kind == RingKind.HUE) 15f else 5f)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    @Suppress("DEPRECATION") // RangeInfo.obtain supports the app's Android 8 minimum.
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.SeekBar"
        info.rangeInfo = AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, 0f, maximum, value)
        if (isEnabled) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        if (!isEnabled) return super.performAccessibilityAction(action, arguments)
        val step = if (kind == RingKind.HUE) 15f else 5f
        val target = when (action) {
            AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id -> arguments?.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)?.coerceIn(0f, maximum) ?: return false
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> value + step
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> value - step
            else -> return super.performAccessibilityAction(action, arguments)
        }
        if (!target.isFinite()) return false
        setValue(target)
        return true
    }
}

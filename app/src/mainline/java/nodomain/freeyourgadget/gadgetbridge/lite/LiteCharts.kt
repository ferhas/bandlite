/*  Copyright (C) 2026 BandLite contributors

    This file is part of BandLite, a simplified front end based on Gadgetbridge.

    BandLite is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as published
    by the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>. */
package nodomain.freeyourgadget.gadgetbridge.lite

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import nodomain.freeyourgadget.gadgetbridge.R
import java.time.Instant
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal fun Context.dp(value: Float): Float = value * resources.displayMetrics.density
internal fun Context.numberFont(): Typeface =
    ResourcesCompat.getFont(this, R.font.lite_numbers) ?: Typeface.DEFAULT_BOLD

/** 图表只画图形，内容由 contentDescription 读出来。 */
abstract class LiteChart(context: Context) : View(context) {
    protected val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint(R.color.lite_text_secondary)
        textSize = context.dp(17f)
        textAlign = Paint.Align.CENTER
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    protected fun tint(id: Int) = ContextCompat.getColor(context, id)
    protected fun dp(value: Float) = context.dp(value)
}

/**
 * 一天的表盘：外圈是 24 小时心率（每 10 分钟一根，越长越快），内圈是睡着的时段，中间是心率数字。
 * 零点在正上方，顺时针走。
 */
class DayDial(
    context: Context,
    private val heart: HeartSummary?,
    private val sleep: SleepSummary?,
    private val number: String,
    private val caption: String,
    private val unit: String,
    private val markLatest: Boolean,
    animate: Boolean,
) : LiteChart(context) {
    private val slots = arrayOfNulls<Float>(SLOTS).also { slots ->
        heart?.points.orEmpty().groupBy { (it.minute / SLOT_MINUTES).coerceIn(0, SLOTS - 1) }
            .forEach { (slot, points) -> slots[slot] = points.map { it.bpm }.average().toFloat() }
    }
    private val numbers = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint(R.color.lite_text)
        typeface = context.numberFont()
        textAlign = Paint.Align.CENTER
    }
    private var progress = 1f
    private val animator = if (!animate) null else ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 900
        interpolator = DecelerateInterpolator(1.6f)
        addUpdateListener { progress = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator?.start()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(width, min(width, dp(360f).toInt()))
    }

    override fun onDraw(canvas: Canvas) {
        val radius = min(width, height) / 2f
        val u = radius / 160f // 以半径 160 为基准画，其余按比例缩放
        canvas.save()
        canvas.translate(width / 2f, height / 2f)

        val inner = 115f * u
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        val low = (heart?.min ?: 0) - 4f
        val high = (heart?.max ?: 1).toFloat()
        val latestSlot = if (markLatest) heart?.latest?.let { it.minute / SLOT_MINUTES } else null
        for (i in 0 until SLOTS) {
            val angle = Math.toRadians((i + 0.5) / SLOTS * 360 - 90)
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            val bpm = slots[i]
            if (bpm == null || i >= progress * SLOTS) {
                paint.color = tint(R.color.lite_track)
                paint.strokeWidth = 2.4f * u
                canvas.drawPoint(dx * inner, dy * inner, paint)
                continue
            }
            val level = ((bpm - low) / (high - low).coerceAtLeast(1f)).coerceIn(0f, 1f)
            val outer = inner + (5f + 36f * level) * u
            val latest = i == latestSlot
            paint.color = if (latest) tint(R.color.lite_text) else
                ColorUtils.blendARGB(tint(R.color.lite_heart_dim), tint(R.color.lite_heart), (level * 1.6f).coerceAtMost(1f))
            paint.strokeWidth = (if (latest) 4.4f else 3.2f) * u
            canvas.drawLine(dx * inner, dy * inner, dx * outer, dy * outer, paint)
        }

        val ring = 104f * u
        val oval = RectF(-ring, -ring, ring, ring)
        paint.strokeWidth = 5f * u
        paint.color = tint(R.color.lite_surface_high)
        canvas.drawCircle(0f, 0f, ring, paint)
        if (sleep != null) {
            val bed = Instant.ofEpochMilli(sleep.bedTime).atZone(ZoneId.systemDefault()).toLocalTime().toSecondOfDay()
            paint.color = tint(R.color.lite_sleep)
            canvas.drawArc(oval, bed / 240f - 90f, (sleep.wakeTime - sleep.bedTime) / 240_000f * progress, false, paint)
        }
        paint.style = Paint.Style.FILL

        label.textSize = 16f * u
        val middle = -(label.ascent() + label.descent()) / 2
        val at = 87f * u
        canvas.drawText("0", 0f, -at + middle, label)
        canvas.drawText("6", at, middle, label)
        canvas.drawText("12", 0f, at + middle, label)
        canvas.drawText("18", -at, middle, label)

        if (heart == null) {
            numbers.textSize = 34f * u
            numbers.color = tint(R.color.lite_text_secondary)
            canvas.drawText(number, 0f, 12f * u, numbers)
        } else {
            numbers.textSize = 92f * u
            canvas.drawText(number, 0f, 32f * u, numbers)
            label.textSize = 18f * u
            canvas.drawText(caption, 0f, -46f * u, label)
            canvas.drawText(unit, 0f, 57f * u, label)
        }
        canvas.restore()
    }

    private companion object {
        const val SLOT_MINUTES = 10
        const val SLOTS = 1440 / SLOT_MINUTES
    }
}

/** 按比例分段的横条，段与段之间留缝。 */
class SegmentBar(context: Context, parts: List<Pair<Int, Int>>) : LiteChart(context) {
    private val parts = parts.filter { it.first > 0 }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(20f).toInt())

    override fun onDraw(canvas: Canvas) {
        if (parts.isEmpty()) return
        val gap = dp(4f)
        val total = parts.sumOf { it.first }.toFloat()
        val usable = width - gap * (parts.size - 1)
        var x = 0f
        for ((value, color) in parts) {
            val w = usable * value / total
            val r = min(dp(7f), w / 2)
            paint.color = color
            canvas.drawRoundRect(x, 0f, x + w, height.toFloat(), r, r, paint)
            x += w + gap
        }
    }
}

/** 目标进度条。 */
class GoalBar(context: Context, private val fraction: Float, private val color: Int) : LiteChart(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(20f).toInt())

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        paint.color = tint(R.color.lite_track)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, paint)
        if (fraction <= 0f) return
        paint.color = color
        canvas.drawRoundRect(0f, 0f, (width * fraction.coerceAtMost(1f)).coerceAtLeast(height.toFloat()), height.toFloat(), r, r, paint)
    }
}

/** 每天一根的图，下面带日期。没有记录的日子只留一个小点。 */
abstract class DailyChart(
    context: Context,
    private val count: Int,
    private val axis: List<Pair<Int, String>>,
) : LiteChart(context) {
    protected val plotBottom get() = height - dp(32f)
    protected val barWidth get() = (width / count.toFloat() * 0.6f).coerceAtMost(dp(22f))

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(172f).toInt())

    protected fun centerX(index: Int) = width / count.toFloat() * (index + 0.5f)

    protected fun drawAxis(canvas: Canvas) {
        for ((index, text) in axis) {
            val last = index == count - 1
            label.color = tint(if (last) R.color.lite_text else R.color.lite_text_secondary)
            label.typeface = if (last) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val half = label.measureText(text) / 2
            canvas.drawText(text, centerX(index).coerceIn(half, width - half), height - dp(5f), label)
        }
    }

    protected fun drawMissing(canvas: Canvas, index: Int) {
        paint.color = tint(R.color.lite_track)
        canvas.drawCircle(centerX(index), plotBottom - dp(3f), min(dp(3f), barWidth / 2), paint)
    }

    protected fun drawBar(canvas: Canvas, index: Int, top: Float, bottom: Float) {
        val half = barWidth / 2
        val r = min(half, dp(8f))
        canvas.drawRoundRect(centerX(index) - half, min(top, bottom - 2 * r), centerX(index) + half, bottom, r, r, paint)
    }
}

/** 从零起的柱图。有目标时，没达标的日子颜色较暗。 */
class DayBars(
    context: Context,
    private val values: List<Int?>,
    axis: List<Pair<Int, String>>,
    private val color: Int,
    private val dimColor: Int,
    private val goal: Int? = null,
) : DailyChart(context, values.size, axis) {
    override fun onDraw(canvas: Canvas) {
        drawAxis(canvas)
        val max = maxOf(values.maxOfOrNull { it ?: 0 } ?: 0, goal ?: 0).coerceAtLeast(1).toFloat()
        val room = plotBottom - dp(4f)
        values.forEachIndexed { i, value ->
            if (value == null) {
                drawMissing(canvas, i)
            } else {
                paint.color = if (goal != null && value < goal) dimColor else color
                drawBar(canvas, i, plotBottom - value / max * room, plotBottom)
            }
        }
        if (goal != null) {
            val y = plotBottom - goal / max * room
            paint.color = tint(R.color.lite_text_secondary)
            paint.strokeWidth = dp(2f)
            var x = 0f
            while (x < width) {
                canvas.drawLine(x, y, x + dp(5f), y, paint)
                x += dp(11f)
            }
        }
    }
}

/** 每天心率从最低到最高的范围，中间的亮点是平均。 */
class RangeBars(
    context: Context,
    private val values: List<HeartSummary?>,
    axis: List<Pair<Int, String>>,
) : DailyChart(context, values.size, axis) {
    override fun onDraw(canvas: Canvas) {
        drawAxis(canvas)
        val present = values.filterNotNull()
        if (present.isEmpty()) return
        val low = present.minOf { it.min } - 3f
        val high = present.maxOf { it.max }.toFloat()
        val room = plotBottom - dp(4f)
        fun y(bpm: Int) = plotBottom - (bpm - low) / (high - low) * room
        values.forEachIndexed { i, day ->
            if (day == null) return@forEachIndexed drawMissing(canvas, i)
            paint.color = tint(R.color.lite_heart_dim)
            drawBar(canvas, i, y(day.max), y(day.min))
            paint.color = tint(R.color.lite_heart)
            canvas.drawCircle(centerX(i), y(day.average), (barWidth / 2).coerceAtLeast(dp(3f)), paint)
        }
    }
}

package com.example.habittracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.habittracker.R
import com.example.habittracker.domain.MonthPoint
import com.example.habittracker.domain.YearProgress
import com.example.habittracker.ui.theme.LocalGridColors
import java.time.YearMonth
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.floor
import kotlinx.coroutines.delay

/** The year's plot on Insights, and alone on a habit's page (011 R13, R23). The band and labels add to it. */
internal val YearPlotHeight = 96.dp
internal val HabitPageYearPlotHeight = 160.dp
/** Room above the plot for "100 %" and for the current month's value at 100 % (R14). */
private val YearBandHeight = 16.dp
private val YearLabelsHeight = 24.dp

/**
 * Where things go on the year's chart (011 R14 to R17): 12 equal slots, each month's point at its slot's centre and
 * as high as its percentage of 100 %. Mirrored in right-to-left languages, the current month on the left (R16).
 */
internal object YearGeometry {
    const val MONTHS = 12

    fun x(index: Int, width: Float, rtl: Boolean): Float {
        val ltr = (index + 0.5f) / MONTHS * width
        return if (rtl) width - ltr else ltr
    }

    /** 0 % at the plot's bottom, 100 % at its top; [top] is where the plot starts, under the band. */
    fun y(percentage: Int, top: Float, height: Float): Float = top + height - percentage / 100f * height

    /** The month under a finger at [x]: the nearest slot (R17). */
    fun monthAt(x: Float, width: Float, rtl: Boolean): Int {
        val ltr = if (rtl) width - x else x
        return floor(ltr / width * MONTHS).toInt().coerceIn(0, MONTHS - 1)
    }

    /** The runs of months that have a point, as indexes: the line breaks between them (R15). */
    fun runs(values: List<Int?>): List<List<Int>> {
        val runs = mutableListOf<MutableList<Int>>()
        values.forEachIndexed { i, value ->
            if (value == null) return@forEachIndexed
            if (runs.isEmpty() || runs.last().last() != i - 1) runs += mutableListOf(i) else runs.last() += i
        }
        return runs
    }

    /** The current month's value goes below its dot when the month before was higher, off the line coming in (R14). */
    fun valueBelow(values: List<Int?>): Boolean {
        val now = values.lastOrNull() ?: return false
        val before = values.getOrNull(values.size - 2) ?: return false
        return before > now
    }

    /** What sits under a slot: a dash for a month that didn't track the habit, nothing before the app's data (R15). */
    fun showsDash(point: MonthPoint): Boolean = !point.beforeData && point.percentage == null

    /** The months that get a dash: none for a habit not tracked in any of the 12 months, whose chart is empty (R30). */
    fun dashes(year: YearProgress): List<Int> =
        if (year.trackedMonths == 0) emptyList() else year.months.indices.filter { showsDash(year.months[it]) }

    /** The month's first letter, as the language writes it: "J F M A M J J A S O N D" (R16). */
    fun letter(month: YearMonth, locale: Locale = Locale.getDefault()): String =
        month.month.getDisplayName(DateTextStyle.NARROW, locale)
}

/** One habit over the last 12 months: its head and its line (011 R13 to R17). */
@Composable
internal fun YearCardView(title: String, year: YearProgress, plotHeight: Dp, modifier: Modifier = Modifier) {
    val percentage = year.percentage
    val now = year.current
    val sentence = when {
        year.trackedMonths == 0 -> stringResource(R.string.insights_year_none_a11y, title)
        percentage == null -> stringResource(R.string.insights_year_a11y_no_percent, title, year.done, year.finished)
        now.percentage == null -> stringResource(R.string.insights_year_a11y_no_now, title, year.done, year.finished, percentage)
        else -> stringResource(R.string.insights_year_a11y, title, year.done, year.finished, percentage, now.month.format(monthNameFormat), now.percentage!!)
    }
    // The name alone: no "214 of 293 days" under it (011 T1, R28).
    InsightsCard(title, percentage, subtitle = null, sentence = sentence, modifier = modifier) { YearChart(year, plotHeight) }
}

/** A line through the months, broken where a month didn't track the habit (011 R14 to R17). */
@Composable
private fun YearChart(year: YearProgress, plotHeight: Dp) {
    val colors = MaterialTheme.colorScheme
    val chart = LocalGridColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val measurer = rememberTextMeasurer()
    val small = TextStyle(fontSize = 11.sp, color = colors.onSurfaceVariant)
    val nowStyle = small.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold)
    val valueStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
    // In the phone's percent format, like every value (R29).
    val ceiling = formatPercent(100)
    val none = stringResource(R.string.insights_year_none)
    val dashes = YearGeometry.dashes(year)
    val points = year.months
    val values = points.map { it.percentage }
    val last = points.lastIndex

    var width by remember { mutableStateOf(0f) }
    var reading by remember(year) { mutableStateOf<Int?>(null) }
    var released by remember { mutableStateOf(0) }
    LaunchedEffect(released) {
        if (released > 0) {
            delay(ReadoutMillis)
            reading = null
        }
    }
    fun read(x: Float) {
        if (width > 0) reading = YearGeometry.monthAt(x, width, rtl)
    }

    Box(Modifier.fillMaxWidth().height(YearBandHeight + plotHeight + YearLabelsHeight).onSizeChanged { width = it.width.toFloat() }) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(year) {
                    detectTapGestures(onPress = { at ->
                        read(at.x)
                        tryAwaitRelease()
                        released++
                    })
                }
                .pointerInput(year) {
                    detectHorizontalDragGestures(
                        onDragStart = { read(it.x) },
                        onHorizontalDrag = { change, _ -> change.consume(); read(change.position.x) },
                        onDragEnd = { released++ },
                        onDragCancel = { released++ },
                    )
                },
        ) {
            val top = YearBandHeight.toPx()
            val h = plotHeight.toPx()
            val bottom = top + h
            val w = size.width
            val line = 1.dp.toPx()
            fun x(i: Int) = YearGeometry.x(i, w, rtl)
            fun y(value: Int) = YearGeometry.y(value, top, h)

            // 100 %, labelled just above its start, outside the plot; a hairline at 0 (R14).
            drawLine(chart.chartCeiling, Offset(0f, top + line / 2), Offset(w, top + line / 2), line)
            drawLine(chart.chartBase, Offset(0f, bottom - line / 2), Offset(w, bottom - line / 2), line)
            val ceilingText = measurer.measure(ceiling, small)
            drawText(ceilingText, topLeft = Offset(if (rtl) w - ceilingText.size.width else 0f, top - ceilingText.size.height - 1.dp.toPx()))

            // Not tracked in any of these months: an empty plot that says so, no line, no dashes (R30).
            if (year.trackedMonths == 0) {
                val text = measurer.measure(none, small.copy(fontSize = 13.sp))
                drawText(text, topLeft = Offset((w - text.size.width) / 2f, top + (h - text.size.height) / 2f))
            }

            // Each run of tracked months: the sage area, then the emerald line (R14). A run of one is just its dot.
            for (run in YearGeometry.runs(values)) {
                val at = run.map { Offset(x(it), y(values[it]!!)) }
                if (at.size > 1) {
                    val area = Path().apply {
                        moveTo(at.first().x, bottom)
                        at.forEach { lineTo(it.x, it.y) }
                        lineTo(at.last().x, bottom)
                        close()
                    }
                    drawPath(area, chart.chartArea)
                    val path = Path().apply {
                        moveTo(at.first().x, at.first().y)
                        at.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(path, chart.chartLine, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            // A dot on each past month, a gold one on the current month; a dash for a month not tracked (R14, R15).
            points.forEachIndexed { i, point ->
                val value = point.percentage
                when {
                    value != null && i == last -> {
                        drawCircle(colors.surfaceContainerLowest, radius = 6.dp.toPx(), center = Offset(x(i), y(value)))
                        drawCircle(chart.chartDot, radius = 4.dp.toPx(), center = Offset(x(i), y(value)))
                    }
                    value != null -> drawCircle(chart.chartLine, radius = 2.dp.toPx(), center = Offset(x(i), y(value)))
                    i in dashes -> {
                        val half = 3.dp.toPx()
                        drawLine(chart.chartLine, Offset(x(i) - half, bottom - line), Offset(x(i) + half, bottom - line), 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
            // The current month's value, its end at the dot: above it, or below when the month before was higher (R14).
            values[last]?.let { value ->
                val text = measurer.measure(formatPercent(value), valueStyle)
                val dot = Offset(x(last), y(value))
                val left = if (rtl) dot.x else dot.x - text.size.width
                val textTop = if (YearGeometry.valueBelow(values)) dot.y + 20.dp.toPx() - text.size.height / 2f
                else dot.y - 10.dp.toPx() - text.size.height
                drawValue(text, Offset(left.coerceIn(0f, (w - text.size.width).coerceAtLeast(0f)), textTop), colors.surfaceContainerLowest)
            }

            // The months' first letters, the current one in ink (R16).
            val labelTop = bottom + 6.dp.toPx()
            points.forEachIndexed { i, point ->
                val text = measurer.measure(YearGeometry.letter(point.month), if (i == last) nowStyle else small)
                drawText(text, topLeft = Offset(x(i) - text.size.width / 2f, labelTop))
            }

            reading?.let { i -> drawLine(colors.onSurface.copy(alpha = 0.5f), Offset(x(i), top), Offset(x(i), bottom), line) }
        }

        reading?.let { i -> YearReadout(points[i], i == last, x = YearGeometry.x(i, width, rtl), width = width) }

        // TalkBack moves month by month (R17). The drawing itself says nothing.
        MonthsForTalkBack(points, Modifier.fillMaxWidth().height(YearBandHeight + plotHeight))
    }
}

/** "Mar · 19 of 31 days" and "60 %", "Dec so far · 8 of 18 days", or "Jul · not tracked" (R17). */
@Composable
private fun YearReadout(point: MonthPoint, isNow: Boolean, x: Float, width: Float) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val name = point.month.format(shortMonthNameFormat)
    var bubble by remember { mutableStateOf(0) }
    val left = (x - bubble / 2f).coerceIn(0f, (width - bubble).coerceAtLeast(0f))
    Column(
        Modifier
            .offset { IntOffset(left.toInt(), with(density) { 2.dp.roundToPx() }) }
            .onSizeChanged { bubble = it.width }
            .widthIn(max = 180.dp)
            .background(colors.inverseSurface, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clearAndSetSemantics { },
    ) {
        val head = when {
            !point.tracked -> stringResource(R.string.insights_month_not_tracked, name)
            isNow -> stringResource(R.string.insights_month_now, name, point.done, point.finished)
            else -> stringResource(R.string.insights_month_readout, name, point.done, point.finished)
        }
        Text(head, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = colors.inverseOnSurface)
        point.percentage?.let {
            Text(formatPercent(it), fontSize = 12.sp, lineHeight = 16.sp, color = colors.inverseOnSurface)
        }
    }
}

/** One invisible slot per month, read as "March, 19 of 31 days, 60 percent" (R17), in reading order. */
@Composable
private fun MonthsForTalkBack(points: List<MonthPoint>, modifier: Modifier) {
    // The Row mirrors itself in right to left, so the oldest month is always first in reading order.
    Row(modifier) {
        points.forEachIndexed { i, point ->
            val name = point.month.format(monthNameFormat)
            val percentage = point.percentage
            val text = when {
                !point.tracked -> stringResource(R.string.insights_month_not_tracked_a11y, name)
                i == points.lastIndex -> stringResource(R.string.insights_month_now_a11y, name, point.done, point.finished)
                else -> stringResource(R.string.insights_month_a11y, name, point.done, point.finished, percentage ?: 0)
            }
            Box(Modifier.weight(1f).fillMaxSize().semantics { contentDescription = text })
        }
    }
}

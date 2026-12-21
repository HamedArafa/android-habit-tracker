package com.example.habittracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import com.example.habittracker.domain.GoalLine
import com.example.habittracker.domain.MonthPoint
import com.example.habittracker.domain.Progress
import com.example.habittracker.domain.YearProgress
import com.example.habittracker.ui.theme.LocalGridColors
import com.example.habittracker.ui.theme.LocalIsDark
import java.time.YearMonth
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.math.floor
import kotlinx.coroutines.delay

/**
 * The year's plot on Insights, and alone on a habit's page (011 R13, R23); "6 months" uses the same (014 R26). The
 * band and labels add to it.
 */
internal val YearPlotHeight = 96.dp
internal val HabitPageYearPlotHeight = 160.dp
/** Room above the plot for "100 %" (R14). The readout needs more: see [readoutBand] (013 R11). */
private val YearBandHeight = 16.dp
/**
 * The readout's pill: 12 sp on a 16 sp line, 4 dp above and below (013 R10); 2 dp under the chart's top, and 14 dp
 * above the 100 % line, so 8 dp stay clear of the largest marker there, the gold dot with its ring, 6 dp (014 R29).
 */
private val ReadoutLine = 16.sp
private val ReadoutPadding = 4.dp
internal val ReadoutTop = 2.dp
internal val ReadoutGap = 14.dp
/** How far the largest marker reaches above its point: the current month's 4 dp gold dot in its 6 dp ring (014 R29). */
internal val LargestMarker = 6.dp
private val YearLabelsHeight = 24.dp
/** Above the band, the names of goals where they start, on a chart with more than one goal (012 R41a). */
private val GoalLabelsHeight = 16.dp

/**
 * Where things go on the year's chart (011 R14 to R17): 12 equal slots, or 6 on "6 months" (014 R26), each month's
 * point at its slot's centre and as high as its percentage of 100 %. Mirrored in right-to-left languages, the current
 * month on the left (R16).
 */
internal object YearGeometry {
    const val MONTHS = 12

    fun x(index: Int, width: Float, rtl: Boolean, months: Int = MONTHS): Float {
        val ltr = (index + 0.5f) / months * width
        return if (rtl) width - ltr else ltr
    }

    /**
     * The band above the plot (013 R11, 014 R29): the readout's pill [pill] tall, 2 dp under the chart's top and 14 dp
     * above the 100 % line; never less than the goal labels ([labels]) and "100 %" need.
     */
    fun band(pill: Dp, labels: Dp): Dp = maxOf(labels + YearBandHeight, ReadoutTop + pill + ReadoutGap)

    /** 0 % at the plot's bottom, 100 % at its top; [top] is where the plot starts, under the band. */
    fun y(percentage: Int, top: Float, height: Float): Float = top + height - percentage / 100f * height

    /** The month under a finger at [x]: the nearest slot (R17). */
    fun monthAt(x: Float, width: Float, rtl: Boolean, months: Int = MONTHS): Int {
        val ltr = if (rtl) width - x else x
        return floor(ltr / width * months).toInt().coerceIn(0, months - 1)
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

    /** What sits under a slot: a dash for a month that didn't track the habit, nothing before the app's data (R15). */
    fun showsDash(point: MonthPoint): Boolean = !point.beforeData && point.percentage == null

    /** The months that get a dash: none for a habit not tracked in any of the 12 months, whose chart is empty (R30). */
    fun dashes(year: YearProgress): List<Int> =
        if (year.trackedMonths == 0) emptyList() else year.months.indices.filter { showsDash(year.months[it]) }

    /** The month's first letter, as the language writes it: "J F M A M J J A S O N D" (R16). */
    fun letter(month: YearMonth, locale: Locale = Locale.getDefault()): String =
        month.month.getDisplayName(DateTextStyle.NARROW, locale)

    /** A slot's label: the first letter on 12 months, the short name on 6, "Jul Aug Sep Oct Nov Dec" (014 R26). */
    fun label(month: YearMonth, months: Int, locale: Locale = Locale.getDefault()): String =
        if (months > 6) letter(month, locale) else month.month.getDisplayName(DateTextStyle.SHORT, locale)

    /** The four colours and markers; from the 5th goal they repeat from the 1st (012 R41). */
    const val GOAL_STYLES = 4

    fun style(line: GoalLine): Int = line.index % GOAL_STYLES

    /** The line each month is on, by index, or null when it wasn't tracked (012 R17). */
    fun lineIndexes(year: YearProgress): List<Int?> = year.months.map { year.lineOf(it.month)?.index }

    /**
     * Between two months that follow each other and both have a point: solid when they are at the same goal, a
     * dashed hand-over in the new goal's colour when it changes (012 R41). [Segment.line] is the colour's line.
     */
    data class Segment(val from: Int, val to: Int, val dashed: Boolean, val line: Int)

    fun segments(values: List<Int?>, lines: List<Int?>): List<Segment> = (0 until values.size - 1).mapNotNull { i ->
        if (values[i] == null || values[i + 1] == null) return@mapNotNull null
        val a = lines[i] ?: return@mapNotNull null
        val b = lines[i + 1] ?: return@mapNotNull null
        Segment(i, i + 1, dashed = a != b, line = b)
    }

    /**
     * The months where a goal first appears and gets its name above the plot (012 R41a), as (line, month index):
     * not goal 1, not a goal coming back, and only where the month has a point.
     */
    fun labelled(year: YearProgress): List<Pair<GoalLine, Int>> = year.lines.drop(1).mapNotNull { line ->
        val index = year.months.indexOfFirst { it.month == line.months.first() }
        if (index < 0 || year.months[index].percentage == null) null else line to index
    }

    /**
     * Which labels are drawn, given where each starts and its width, in drawing order: one that would come within
     * [gap] of the ones before is left out (012 R41a). Positions are in pixels from the left, in either direction.
     */
    fun keepLabels(starts: List<Float>, widths: List<Float>, gap: Float): List<Boolean> {
        var end = Float.NEGATIVE_INFINITY
        var start = Float.POSITIVE_INFINITY
        return starts.indices.map { i ->
            val s = starts[i]
            val e = s + widths[i]
            val clear = s >= end + gap || e <= start - gap
            if (clear) {
                end = maxOf(end, e)
                start = minOf(start, s)
            }
            clear
        }
    }
}

/**
 * TalkBack's sentence for a year's card: the month its figure is for, and that month's days, ticks and percentage
 * (013 R4): "Quran. December so far, 18 of 18 days, 100 percent." or "Meditate. October, 27 of 30 days, 90 percent."
 * On the 1st and 2nd: "Quran. December so far. Percentage from Dec 3." (R3). The templates are the strings'.
 */
internal fun yearSentence(
    title: String,
    year: YearProgress,
    none: String,
    now: String,
    month: String,
    from: String,
    monthName: (YearMonth) -> String,
    fromDay: (YearMonth) -> String,
): String {
    val figure = year.figure ?: return none.format(title)
    val percentage = figure.percentage
    return when {
        percentage == null -> from.format(title, monthName(figure.month), fromDay(figure.month))
        figure.month == year.current.month -> now.format(title, monthName(figure.month), figure.done, figure.finished, percentage)
        else -> month.format(title, monthName(figure.month), figure.done, figure.finished, percentage)
    }
}

/** The short month the head names before its figure when it isn't this month's: "Oct" of "Oct 90%" (013 R14). */
internal fun YearProgress.figureMonth(): YearMonth? = figure?.month?.takeIf { it != current.month && figure?.percentage != null }

/** The readout's parts, one line (013 R6, R10): "Sep" or "Dec so far", " · 2 rubʿ", "80%"; "Jul not tracked". */
internal data class Readout(val lead: String, val goal: String?, val percentage: Int?)

internal fun readout(point: MonthPoint, isNow: Boolean, monthName: String, soFar: String, notTracked: String): Readout = when {
    !point.tracked -> Readout(notTracked.format(monthName), null, null)
    else -> Readout(if (isNow) soFar.format(monthName) else monthName, point.goal?.written, point.percentage)
}

/**
 * One habit over the last 12 months, or 6 (014 R12): its head, its lines and their legend (011 R13 to R17, 012 R17,
 * R40 to R42).
 */
@Composable
internal fun YearCardView(title: String, year: YearProgress, plotHeight: Dp, modifier: Modifier = Modifier) {
    // The last month's figure (013 R1), with its month when it isn't this one (R14), or when it starts (R3).
    val percentage = year.percentage
    val fromDay = { month: YearMonth -> month.atDay(Progress.FIRST_PERCENTAGE_DAY).format(shortDayFormat) }
    val base = yearSentence(
        title, year,
        none = stringResource(if (year.months.size > 6) R.string.insights_year_none_a11y else R.string.insights_half_year_none_a11y),
        now = stringResource(R.string.insights_year_a11y_now),
        month = stringResource(R.string.insights_year_a11y_month),
        from = stringResource(R.string.insights_year_a11y_from),
        monthName = { it.format(monthNameFormat) },
        fromDay = fromDay,
    )
    val figure = year.figure
    val startsLater = figure?.takeIf { it.percentage == null }?.let { stringResource(R.string.insights_percentage_from, fromDay(it.month)) }
    // With two goals or more, TalkBack lists them in order: "Fajr January to June, in the mosque July to December." (R17)
    val and = stringResource(R.string.runs_and)
    val runTemplate = stringResource(R.string.month_run_a11y) // "%1$s to %2$s", filled in below
    val goals = year.lines.takeIf { it.size > 1 }?.map { line ->
        val runs = line.runs.joinToString(and) { run ->
            if (run.start == run.endInclusive) run.start.format(monthNameFormat)
            else runTemplate.format(run.start.format(monthNameFormat), run.endInclusive.format(monthNameFormat))
        }
        stringResource(R.string.goal_months_a11y, line.goal?.written ?: title, runs)
    }
    val sentence = goals?.let { "$base ${it.joinToString(", ")}." } ?: base
    // The goal now, and since when it has run (R40). The name alone otherwise (011 T1, R28).
    val goalLine = year.goalNow?.let { goal ->
        year.goalSince?.let { stringResource(R.string.goal_since, goal.written, it.format(shortMonthNameFormat)) } ?: goal.written
    }
    InsightsCard(
        title, percentage, subtitle = startsLater, sentence = sentence, modifier = modifier, goal = goalLine,
        figureMonth = year.figureMonth()?.format(shortMonthNameFormat),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YearChart(year, plotHeight, title)
            if (year.lines.size > 1) GoalLegend(year, title)
        }
    }
}

/** The colour of [line] on this theme (012 R41). */
@Composable
private fun goalColor(line: GoalLine): Color {
    val lines = LocalGridColors.current.goalLines
    return lines.getOrElse(YearGeometry.style(line)) { LocalGridColors.current.chartLine }
}

/** A goal's marker: circle 6 dp, square 6 dp, diamond 8 dp, triangle 8 dp (012 R41). [scale] for the labels. */
private fun DrawScope.drawMarker(style: Int, center: Offset, color: Color, scale: Float = 1f) {
    when (style) {
        0 -> drawCircle(color, radius = 3.dp.toPx() * scale, center = center)
        1 -> {
            val half = 3.dp.toPx() * scale
            drawRect(color, topLeft = Offset(center.x - half, center.y - half), size = Size(half * 2, half * 2))
        }
        2 -> {
            val half = 4.dp.toPx() * scale
            drawPath(Path().apply {
                moveTo(center.x, center.y - half); lineTo(center.x + half, center.y)
                lineTo(center.x, center.y + half); lineTo(center.x - half, center.y); close()
            }, color)
        }
        else -> {
            val half = 4.dp.toPx() * scale
            drawPath(Path().apply {
                moveTo(center.x, center.y - half); lineTo(center.x + half, center.y + half * 0.75f)
                lineTo(center.x - half, center.y + half * 0.75f); close()
            }, color)
        }
    }
}

/** Under the month letters, one entry per goal: its line and marker, its name and its months (012 R42). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalLegend(year: YearProgress, title: String) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        Modifier.fillMaxWidth().clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        year.lines.forEach { line ->
            val color = goalColor(line)
            val style = YearGeometry.style(line)
            val months = line.runs.joinToString(", ") { run ->
                if (run.start == run.endInclusive) run.start.format(shortMonthNameFormat)
                else run.start.format(shortMonthNameFormat) + "–" + run.endInclusive.format(shortMonthNameFormat)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(Modifier.size(width = 14.dp, height = 10.dp)) {
                    val y = size.height / 2
                    drawLine(color, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
                    drawMarker(style, Offset(size.width / 2, y), color)
                }
                Text(
                    line.goal?.written ?: title,
                    Modifier.widthIn(max = 200.dp),
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(months, fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** A line through the months, broken where a month didn't track the habit (011 R14 to R17). */
@Composable
private fun YearChart(year: YearProgress, plotHeight: Dp, title: String) {
    val colors = MaterialTheme.colorScheme
    val chart = LocalGridColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val measurer = rememberTextMeasurer()
    val small = TextStyle(fontSize = 11.sp, color = colors.onSurfaceVariant)
    val nowStyle = small.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold)
    val valueStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
    // In the phone's percent format, like every value (R29).
    val ceiling = formatPercent(100)
    val none = stringResource(if (year.months.size > 6) R.string.insights_year_none else R.string.insights_half_year_none)
    val dashes = YearGeometry.dashes(year)
    val points = year.months
    val values = points.map { it.percentage }
    val last = points.lastIndex
    val count = points.size

    // A line per goal (012 R41): with one goal, or none, the chart is as in 011.
    val manyGoals = year.lines.size > 1
    val lineIndexes = YearGeometry.lineIndexes(year)
    val lineColors = year.lines.map { goalColor(it) }
    val isDark = LocalIsDark.current
    val labelled = if (manyGoals) YearGeometry.labelled(year) else emptyList()
    val labelBand = if (labelled.isNotEmpty()) GoalLabelsHeight else 0.dp
    // Above the 100 % line: the readout's height plus 16 dp, measured from the text, so 40 dp at 100 % font and 56 dp
    // at 200 % (014 R29); never less than the goal labels and "100 %" need. Touching never moves the plot (013 R11).
    val density = LocalDensity.current
    val pillHeight = with(density) { ReadoutLine.toDp() } + ReadoutPadding * 2
    val band = YearGeometry.band(pillHeight, labelBand)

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
        if (width > 0) reading = YearGeometry.monthAt(x, width, rtl, count)
    }

    Box(Modifier.fillMaxWidth().height(band + plotHeight + YearLabelsHeight).onSizeChanged { width = it.width.toFloat() }) {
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
            val top = band.toPx()
            val h = plotHeight.toPx()
            val bottom = top + h
            val w = size.width
            val line = 1.dp.toPx()
            fun x(i: Int) = YearGeometry.x(i, w, rtl, count)
            fun y(value: Int) = YearGeometry.y(value, top, h)

            // 100 %, labelled just above its start, outside the plot; a hairline at 0 (R14).
            drawLine(chart.chartCeiling, Offset(0f, top + line / 2), Offset(w, top + line / 2), line)
            drawLine(chart.chartBase, Offset(0f, bottom - line / 2), Offset(w, bottom - line / 2), line)
            // While a month is touched, the readout covers "100 %" and the goal labels; they come back on release (R11).
            val ceilingText = measurer.measure(ceiling, small)
            if (reading == null) drawText(ceilingText, topLeft = Offset(if (rtl) w - ceilingText.size.width else 0f, top - ceilingText.size.height - 1.dp.toPx()))

            // Not tracked in any of these months: an empty plot that says so, no line, no dashes (R30).
            if (year.trackedMonths == 0) {
                val text = measurer.measure(none, small.copy(fontSize = 13.sp))
                drawText(text, topLeft = Offset((w - text.size.width) / 2f, top + (h - text.size.height) / 2f))
            }

            // Each run of tracked months: the sage area (R14). With more than one goal, one area for all of them,
            // lighter (012 R41). A run of one has no area, just its dot.
            val area = if (manyGoals) chart.chartArea.copy(alpha = chart.chartArea.alpha * if (isDark) 0.5f else 0.7f) else chart.chartArea
            for (run in YearGeometry.runs(values)) {
                val at = run.map { Offset(x(it), y(values[it]!!)) }
                if (at.size < 2) continue
                drawPath(Path().apply {
                    moveTo(at.first().x, bottom)
                    at.forEach { lineTo(it.x, it.y) }
                    lineTo(at.last().x, bottom)
                    close()
                }, area)
            }

            // The touched month's hairline, 1 dp moss from the 100 % line to the baseline, at any value and for a
            // month not tracked: over the area, under the line and its dots, as on This month's chart (014 R15, R28).
            reading?.let { i -> drawLine(colors.onSurfaceVariant, Offset(x(i), top), Offset(x(i), bottom), line) }

            // Then the emerald line, or a line per goal (R14, 012 R41).
            if (manyGoals) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()))
                for (segment in YearGeometry.segments(values, lineIndexes)) {
                    val from = Offset(x(segment.from), y(values[segment.from]!!))
                    val to = Offset(x(segment.to), y(values[segment.to]!!))
                    val color = lineColors[segment.line]
                    if (segment.dashed) drawLine(color, from, to, 1.5.dp.toPx(), pathEffect = dash)
                    else drawLine(color, from, to, 2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            for (run in if (manyGoals) emptyList() else YearGeometry.runs(values)) {
                val at = run.map { Offset(x(it), y(values[it]!!)) }
                if (at.size > 1) {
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
                    value != null && manyGoals -> {
                        val line = year.lines[lineIndexes[i]!!]
                        drawMarker(YearGeometry.style(line), Offset(x(i), y(value)), lineColors[line.index])
                    }
                    value != null -> drawCircle(chart.chartLine, radius = 2.dp.toPx(), center = Offset(x(i), y(value)))
                    i in dashes -> {
                        val half = 3.dp.toPx()
                        drawLine(chart.chartLine, Offset(x(i) - half, bottom - line), Offset(x(i) + half, bottom - line), 2.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
            // No value beside the gold dot: the head's figure is the same number (013 R15).

            // The months' first letters, or on 6 months their short names (014 R26), the current one in ink (R16).
            val labelTop = bottom + 6.dp.toPx()
            points.forEachIndexed { i, point ->
                val text = measurer.measure(YearGeometry.label(point.month, count), if (i == last) nowStyle else small)
                drawText(text, topLeft = Offset(x(i) - text.size.width / 2f, labelTop))
            }

            // Where a goal first appears, its name above the plot with its marker, and a dotted guide down to its first
            // point (012 R41a). Hidden from TalkBack, which reads the card's sentence.
            if (labelled.isNotEmpty() && reading == null) {
                val gap = 6.dp.toPx()
                val markerRoom = 10.dp.toPx()
                val texts = labelled.map { (line, _) ->
                    // The months with no goal are labelled with the habit's name, as in the legend (012 R41a).
                    measurer.measure(line.goal?.written ?: title, small.copy(color = lineColors[line.index], fontWeight = FontWeight.SemiBold))
                }
                val widths = texts.map { it.size.width + markerRoom }
                val starts = labelled.mapIndexed { n, (_, i) ->
                    val w0 = widths[n]
                    val start = if (rtl) x(i) + gap - w0 else x(i) - gap
                    start.coerceIn(0f, (w - w0).coerceAtLeast(0f))
                }
                // In the order the goals start; right to left, the labels go leftwards and keepLabels sees that too.
                val keep = YearGeometry.keepLabels(starts, widths, gap)
                val guide = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 2.dp.toPx()))
                labelled.forEachIndexed { n, (line, i) ->
                    if (!keep[n]) return@forEachIndexed
                    val color = lineColors[line.index]
                    val text = texts[n]
                    val labelTop = (GoalLabelsHeight.toPx() - text.size.height) / 2f
                    val markerX = if (rtl) starts[n] + widths[n] - markerRoom / 2 else starts[n] + markerRoom / 2
                    drawMarker(YearGeometry.style(line), Offset(markerX, labelTop + text.size.height / 2f), color, scale = 0.8f)
                    drawText(text, topLeft = Offset(if (rtl) starts[n] else starts[n] + markerRoom, labelTop))
                    drawLine(
                        color.copy(alpha = 0.6f),
                        Offset(x(i), labelTop + text.size.height),
                        Offset(x(i), y(values[i]!!) - 5.dp.toPx()),
                        1.dp.toPx(),
                        pathEffect = guide,
                    )
                }
            }

        }

        reading?.let { i -> YearReadout(points[i], i == last, x = YearGeometry.x(i, width, rtl, count), width = width) }

        // TalkBack moves month by month (R17). The drawing itself says nothing.
        MonthsForTalkBack(points, Modifier.fillMaxWidth().height(band + plotHeight))
    }
}

/**
 * The readout on one line, in a pill above the plot (013 R6, R10, R11, R13): "Sep 80%", "Sep · 2 rubʿ 80%",
 * "Dec so far 44%", "Jul not tracked". Centred on the month and kept inside the chart; a goal too long ellipsizes,
 * the month and the percentage are never cut. Mirrored with the chart in right-to-left languages.
 */
@Composable
private fun YearReadout(point: MonthPoint, isNow: Boolean, x: Float, width: Float) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val parts = readout(
        point, isNow, point.month.format(shortMonthNameFormat),
        soFar = stringResource(R.string.insights_month_now),
        notTracked = stringResource(R.string.insights_month_not_tracked),
    )
    var pill by remember { mutableStateOf(0) }
    val left = (x - pill / 2f).coerceIn(0f, (width - pill).coerceAtLeast(0f))
    val text = TextStyle(fontSize = 12.sp, lineHeight = ReadoutLine, fontWeight = FontWeight.Medium, color = colors.inverseOnSurface)
    Row(
        Modifier
            .offset { IntOffset(left.toInt(), with(density) { ReadoutTop.roundToPx() }) }
            .onSizeChanged { pill = it.width }
            .widthIn(max = with(density) { width.toDp() })
            .background(colors.inverseSurface, RoundedCornerShape(percent = 50))
            .padding(horizontal = 10.dp, vertical = ReadoutPadding)
            .clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(parts.lead, style = text, maxLines = 1, softWrap = false)
        parts.goal?.let {
            Text(" · $it", Modifier.weight(1f, fill = false), style = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        parts.percentage?.let {
            Spacer(Modifier.width(8.dp))
            Text(
                formatPercent(it),
                style = text.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** One invisible slot per month, read as "March, 19 of 31 days, 60 percent" (R17), in reading order. */
@Composable
private fun MonthsForTalkBack(points: List<MonthPoint>, modifier: Modifier) {
    // The Row mirrors itself in right to left, so the oldest month is always first in reading order.
    Row(modifier) {
        points.forEachIndexed { i, point ->
            // "March, 2 rubʿ, 19 of 31 days, 60 percent": the goal after the month, with a comma (012 R19).
            val month = point.month.format(monthNameFormat)
            val name = point.goal?.let { stringResource(R.string.name_goal_a11y, month, it.written) } ?: month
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

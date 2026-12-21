package com.example.habittracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.habittracker.R
import com.example.habittracker.domain.MonthProgress
import com.example.habittracker.ui.theme.LocalGridColors
import com.example.habittracker.ui.theme.markDrawable
import java.text.NumberFormat
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.delay

/** The plot's height on Insights, and alone on a habit's page (010 R6, R19). The day labels add [LabelsHeight]. */
internal val InsightsPlotHeight = 112.dp
internal val HabitPagePlotHeight = 200.dp
private val LabelsHeight = 24.dp

/** How long a day's readout stays after the finger is lifted (010 R13). */
internal const val ReadoutMillis = 2_000L

/**
 * Where things go on the chart (010 R8, R11, R12, R13). The month's start is at 0 and each day ends at its own
 * point, so day [day] of [days] is at [day] / [days] of the [width]. Mirrored in right-to-left languages (AC10).
 */
internal object ChartGeometry {
    fun x(day: Int, days: Int, width: Float, rtl: Boolean): Float {
        val ltr = day.toFloat() / days * width
        return if (rtl) width - ltr else ltr
    }

    /** The middle of a day's slot, where its label goes (010 R12). */
    fun labelX(day: Int, days: Int, width: Float, rtl: Boolean): Float {
        val ltr = (day - 0.5f) / days * width
        return if (rtl) width - ltr else ltr
    }

    /** 0 at the bottom of the plot, the month's length at the top: the ceiling (010 R11). */
    fun y(value: Int, days: Int, height: Float): Float = height - value.toFloat() / days * height

    /**
     * The day under a finger at [x], or null if it is a day still to come, which shows nothing (010 R13). [lastDay]
     * is the last day drawn; today, the day after it in the current month, can be read too (011 R26).
     */
    fun dayAt(x: Float, days: Int, width: Float, rtl: Boolean, lastDay: Int, today: Int? = null): Int? {
        val ltr = if (rtl) width - x else x
        val day = ceil(ltr / width * days).toInt().coerceIn(1, days)
        return day.takeIf { it <= lastDay || it == today }
    }

    /** The day label in ink: the dot's day, yesterday; none on the 1st or under a past month (011 R25). */
    fun boldDay(progress: MonthProgress): Int? = progress.lastDay.takeIf { progress.today != null && it > 0 }

    /** The 1st: nothing is finished, so the chart says when the line starts (011 R27). */
    fun startsTomorrow(progress: MonthProgress): Boolean = progress.today != null && progress.totals.isEmpty()

    /**
     * The gold dot's "8 / 19" (011 R10) from `insights_dot_out_of`: the text, and where the days ticked are in it, so
     * they can be drawn in ink and the rest in moss. One template, so a language can put the numbers in its order.
     */
    fun outOf(template: String, done: String, possible: String): Pair<String, IntRange> {
        val at = template.indexOf("%1\$d")
        val text = template.replace("%1\$d", done).replace("%2\$d", possible)
        if (at < 0) return text to IntRange.EMPTY
        val start = template.substring(0, at).replace("%2\$d", possible).length
        return text to (start until start + done.length)
    }

    /** The dot's label goes after it, unless the dot is in the plot's last [edge] pixels (011 R10). */
    fun labelAfter(dotX: Float, width: Float, rtl: Boolean, edge: Float): Boolean =
        (if (rtl) dotX else width - dotX) >= edge

    /** The day labels under the plot: 1, 8, 15, 22 and the last day (010 R12). Today is written apart. */
    fun labelDays(days: Int): List<Int> = listOf(1, 8, 15, 22, days)
}

/** One habit over one month: the head with its numbers, and the chart (010 R6 to R14). */
@Composable
internal fun HabitCardView(
    title: String,
    progress: MonthProgress,
    plotHeight: Dp,
    modifier: Modifier = Modifier,
    /** Before the numbers, on a habit's page when its month isn't the current one (010 R20). */
    note: String? = null,
    /** The month's goal, on a line under the title (012 R39, R44). */
    goal: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val percentage = progress.percentage
    // TalkBack reads the goal after the title, with a comma (012 R19, R22).
    val heard = goal?.let { stringResource(R.string.name_goal_a11y, title, it) } ?: title
    val daysOf = pluralStringResource(R.plurals.insights_days_of, progress.finished, progress.done, progress.finished)
    // No "12 of 18 days" under the name: the dot's "12 / 18" says it (011 T1). Only the 1st and 2nd keep a line, which
    // says why there's a "—"; a habit's page says "Not tracked in December" in its intro (R28).
    val subtitle = if (percentage == null) {
        stringResource(R.string.insights_percentage_from, progress.percentageFrom.format(shortDayFormat))
    } else null
    val sentence = when {
        percentage == null -> stringResource(R.string.insights_card_from_a11y, heard, progress.percentageFrom.format(fullDayFormat))
        // TalkBack still hears the days, which the screen shows by the dot.
        else -> pluralStringResource(R.plurals.insights_card_past_a11y, percentage, heard, listOfNotNull(note, daysOf).joinToString(", "), percentage)
    }
    InsightsCard(title, percentage, subtitle, sentence, modifier, goal) { ProgressChart(progress, plotHeight) }
}

/**
 * A card of Insights, month or year: paper, 18 dp corners, the head in one row (the name and the percentage on one
 * baseline, 011 R28), then its chart 12 dp below. [subtitle] only on the 1st and 2nd, under the name.
 */
@Composable
internal fun InsightsCard(
    title: String,
    percentage: Int?,
    subtitle: String?,
    sentence: String,
    modifier: Modifier = Modifier,
    /** A line under the name in moss, ending "…": the goal (012 R39), or "1 h since Nov" (R40). */
    goal: String? = null,
    /** "Oct" before the figure when it is another month's (013 R14): 13 sp, medium, muted, on its baseline. */
    figureMonth: String? = null,
    chart: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLowest, RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = sentence },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = if (subtitle == null && goal == null) Alignment.Bottom else Alignment.Top,
        ) {
            // One row only without a line under the name (011 T1); with one, the name and the number top-aligned.
            val oneRow = subtitle == null && goal == null
            val name = Modifier.weight(1f).let { if (oneRow) it.alignByBaseline() else it }
            Column(name, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                goal?.let { Text(it, fontSize = 13.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                subtitle?.let { Text(it, fontSize = 13.sp, color = colors.onSurfaceVariant) }
            }
            // The em dash before the 3rd: nothing to say yet (010 R17).
            Row(
                Modifier.let { if (oneRow) it.alignByBaseline() else it },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                figureMonth?.let {
                    Text(it, Modifier.alignByBaseline(), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
                }
                Text(
                    percentage?.let { formatPercent(it) } ?: "—",
                    Modifier.alignByBaseline(),
                    fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        chart()
    }
}

/** The running total, day by day, up to the ceiling of the month's length (010 R8 to R13). */
@Composable
private fun ProgressChart(progress: MonthProgress, plotHeight: Dp) {
    val colors = MaterialTheme.colorScheme
    val chart = LocalGridColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val measurer = rememberTextMeasurer()
    val small = TextStyle(fontSize = 11.sp, color = colors.onSurfaceVariant)
    val todayStyle = small.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold)
    val valueStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
    val startsTomorrow = stringResource(R.string.insights_starts_tomorrow)
    // Raw, to be filled in below: "%1$d / %2$d" (011 R10).
    val outOfTemplate = stringResource(R.string.insights_dot_out_of)
    val ceiling = pluralStringResource(R.plurals.insights_ceiling, progress.days, progress.days)
    val days = progress.days
    // Digits as the language writes them, like the texts' (AC10).
    val numbers = remember { NumberFormat.getIntegerInstance() }

    var width by remember { mutableStateOf(0f) }
    // The day being read, and when it was let go: it hides 2 s later (R13).
    var reading by remember(progress.month) { mutableStateOf<Int?>(null) }
    var released by remember { mutableStateOf(0) }
    LaunchedEffect(released) {
        if (released > 0) {
            delay(ReadoutMillis)
            reading = null
        }
    }
    fun read(x: Float) {
        if (width > 0) reading = ChartGeometry.dayAt(x, days, width, rtl, progress.lastDay, progress.today?.dayOfMonth)
    }

    Box(Modifier.fillMaxWidth().height(plotHeight + LabelsHeight).onSizeChanged { width = it.width.toFloat() }) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(progress) {
                    detectTapGestures(onPress = { at ->
                        read(at.x)
                        tryAwaitRelease()
                        released++
                    })
                }
                .pointerInput(progress) {
                    detectHorizontalDragGestures(
                        onDragStart = { read(it.x) },
                        onHorizontalDrag = { change, _ -> change.consume(); read(change.position.x) },
                        onDragEnd = { released++ },
                        onDragCancel = { released++ },
                    )
                },
        ) {
            val h = plotHeight.toPx()
            val w = size.width
            val line = 1.dp.toPx()
            fun x(day: Int) = ChartGeometry.x(day, days, w, rtl)
            fun y(value: Int) = ChartGeometry.y(value, days, h)

            // The ceiling, labelled at its start, and the hairline at 0 (R11, R12). The line starts at 0 in the
            // opposite corner and can never reach the top of the start, so the label never meets today's number.
            drawLine(chart.chartCeiling, Offset(0f, line / 2), Offset(w, line / 2), line)
            drawLine(chart.chartBase, Offset(0f, h - line / 2), Offset(w, h - line / 2), line)
            val ceilingText = measurer.measure(ceiling, small)
            drawText(ceilingText, topLeft = Offset(if (rtl) w - ceilingText.size.width else 0f, 4.dp.toPx()))

            // The line from 0 at the month's start, and the area under it (R8). Nothing after today (R10).
            if (progress.totals.isNotEmpty()) {
                val points = listOf(Offset(x(0), y(0))) + progress.totals.mapIndexed { i, total -> Offset(x(i + 1), y(total)) }
                val area = Path().apply {
                    moveTo(points.first().x, h)
                    points.forEach { lineTo(it.x, it.y) }
                    lineTo(points.last().x, h)
                    close()
                }
                drawPath(area, chart.chartArea)
                // The day being read: a 1 dp moss hairline from the ceiling to the baseline, over the area and under
                // the line and the dot, as on the year's chart (R13, 014 R28).
                reading?.let { day -> drawLine(colors.onSurfaceVariant, Offset(x(day), 0f), Offset(x(day), h), line) }
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, chart.chartLine, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

                // Today: a gold dot with a paper ring, and its value beside it (R9). A past month just ends (R20).
                val end = points.last()
                val value = measurer.measure(numbers.format(progress.total), valueStyle)
                if (progress.today != null) {
                    drawCircle(colors.surfaceContainerLowest, radius = 6.dp.toPx(), center = end)
                    drawCircle(chart.chartDot, radius = 4.dp.toPx(), center = end)
                    // "8 / 19": the days ticked in ink semibold, " / 19" in moss regular (011 R10).
                    val (text, first) = ChartGeometry.outOf(outOfTemplate, numbers.format(progress.total), numbers.format(progress.lastDay))
                    val label = buildAnnotatedString {
                        append(text)
                        addStyle(SpanStyle(fontWeight = FontWeight.Normal, color = colors.onSurfaceVariant), 0, text.length)
                        if (!first.isEmpty()) addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colors.onSurface), first.first, first.last + 1)
                    }
                    val outOf = measurer.measure(label, valueStyle)
                    val gap = 10.dp.toPx()
                    // Right of the dot, or left of it in the plot's last 40 dp (mirrored in Arabic).
                    val after = if (rtl) end.x - gap - outOf.size.width else end.x + gap
                    val before = if (rtl) end.x + gap else end.x - gap - outOf.size.width
                    val fits = if (rtl) after >= 0 else after + outOf.size.width <= w
                    val goesAfter = fits && ChartGeometry.labelAfter(end.x, w, rtl, 40.dp.toPx())
                    val topLeft = Offset(if (goesAfter) after else before, end.y - outOf.size.height / 2f)
                    // The halo is drawn from a copy without the colours, which would win over the ring's.
                    drawValue(measurer.measure(AnnotatedString(text), valueStyle), topLeft, colors.surfaceContainerLowest, haloOnly = true)
                    drawText(outOf, topLeft = topLeft)
                } else {
                    val left = if (rtl) end.x + 6.dp.toPx() else end.x - 6.dp.toPx() - value.size.width
                    drawValue(value, Offset(left, end.y - value.size.height - 4.dp.toPx()), colors.surfaceContainerLowest)
                }
            }

            // The 1st: an empty chart that says when it starts (011 R27).
            if (ChartGeometry.startsTomorrow(progress)) {
                val text = measurer.measure(startsTomorrow, small.copy(fontSize = 13.sp))
                drawText(text, topLeft = Offset((w - text.size.width) / 2f, (h - text.size.height) / 2f))
            }

            // The day labels, and the dot's day in ink; a label that would touch it makes way (010 R12, 011 R25).
            val labelTop = h + 6.dp.toPx()
            val today = ChartGeometry.boldDay(progress)
            val todayText = today?.let { measurer.measure(numbers.format(it), todayStyle) }
            val todayX = today?.let { ChartGeometry.labelX(it, days, w, rtl) }
            for (day in ChartGeometry.labelDays(days)) {
                if (day == today) continue
                val text = measurer.measure(numbers.format(day), small)
                val cx = ChartGeometry.labelX(day, days, w, rtl)
                if (todayText != null && todayX != null && abs(cx - todayX) < (text.size.width + todayText.size.width) / 2f + 4.dp.toPx()) continue
                drawText(text, topLeft = Offset(cx - text.size.width / 2f, labelTop))
            }
            if (todayText != null && todayX != null) drawText(todayText, topLeft = Offset(todayX - todayText.size.width / 2f, labelTop))
        }

        reading?.let { day -> if (day == progress.today?.dayOfMonth) TodayReadout(progress, day, width, rtl) else Readout(progress, day, width, rtl) }

        // TalkBack moves day by day, up to today (R14). The drawing itself says nothing.
        DaysForTalkBack(progress, Modifier.fillMaxWidth().height(plotHeight))
    }
}

/** A number on the chart, with a ring of the card's colour so a line under it doesn't cross it. */
internal fun DrawScope.drawValue(text: TextLayoutResult, topLeft: Offset, ring: Color, haloOnly: Boolean = false) {
    val r = 2.dp.toPx()
    for ((dx, dy) in listOf(-r to 0f, r to 0f, 0f to -r, 0f to r)) {
        drawText(text, color = ring, topLeft = topLeft + Offset(dx, dy))
    }
    if (!haloOnly) drawText(text, topLeft = topLeft)
}

/** "Dec 12 · 8 days" and "ticked", above the day being read (R13). */
@Composable
private fun Readout(progress: MonthProgress, day: Int, width: Float, rtl: Boolean) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val date = progress.month.atDay(day)
    val total = progress.totals[day - 1]
    var bubble by remember { mutableStateOf(0) }
    val centre = ChartGeometry.labelX(day, progress.days, width, rtl)
    val left = (centre - bubble / 2f).coerceIn(0f, (width - bubble).coerceAtLeast(0f))
    Column(
        Modifier
            .offset { IntOffset(left.toInt(), with(density) { 4.dp.roundToPx() }) }
            .onSizeChanged { bubble = it.width }
            .widthIn(max = 160.dp)
            .background(colors.inverseSurface, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clearAndSetSemantics { },
    ) {
        Text(
            pluralStringResource(R.plurals.insights_readout, total, date.format(shortDayFormat), total),
            fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = colors.inverseOnSurface,
        )
        Text(
            stringResource(if (day in progress.ticked) R.string.insights_ticked else R.string.insights_not_ticked),
            fontSize = 12.sp, lineHeight = 16.sp, color = colors.inverseOnSurface,
        )
    }
}

/** "Dec 19 · today" and "Counts tomorrow", so a tick that doesn't move the line yet isn't a surprise (011 R26). */
@Composable
private fun TodayReadout(progress: MonthProgress, day: Int, width: Float, rtl: Boolean) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var bubble by remember { mutableStateOf(0) }
    val centre = ChartGeometry.labelX(day, progress.days, width, rtl)
    val left = (centre - bubble / 2f).coerceIn(0f, (width - bubble).coerceAtLeast(0f))
    Column(
        Modifier
            .offset { IntOffset(left.toInt(), with(density) { 4.dp.roundToPx() }) }
            .onSizeChanged { bubble = it.width }
            .widthIn(max = 160.dp)
            .background(colors.inverseSurface, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clearAndSetSemantics { },
    ) {
        Text(
            stringResource(R.string.insights_readout_today, progress.month.atDay(day).format(shortDayFormat)),
            fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, color = colors.inverseOnSurface,
        )
        Text(stringResource(R.string.insights_readout_counts_tomorrow), fontSize = 12.sp, lineHeight = 16.sp, color = colors.inverseOnSurface)
    }
}

/** One invisible slot per day up to today, each read as "December 12, 8 days, ticked" (R14); today counts tomorrow. */
@Composable
private fun DaysForTalkBack(progress: MonthProgress, modifier: Modifier) {
    val ticked = stringResource(R.string.insights_ticked)
    val notTicked = stringResource(R.string.insights_not_ticked)
    Row(modifier) {
        for (day in 1..progress.days) {
            val slot = Modifier.weight(1f).fillMaxSize()
            if (day == progress.today?.dayOfMonth) {
                val text = stringResource(R.string.insights_day_today_a11y, progress.month.atDay(day).format(fullDayFormat))
                Box(slot.semantics { contentDescription = text })
            } else if (day > progress.lastDay) {
                Box(slot)
            } else {
                val total = progress.totals[day - 1]
                val text = pluralStringResource(
                    R.plurals.insights_day_a11y, total,
                    progress.month.atDay(day).format(fullDayFormat), total, if (day in progress.ticked) ticked else notTicked,
                )
                Box(slot.semantics { contentDescription = text })
            }
        }
    }
}

/** The mark, a line, its explanation and one button: an Insights or a habit's page with nothing to draw (R16, R21). */
@Composable
internal fun NothingToDraw(title: String, hint: String, button: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 32.dp).padding(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(markDrawable),
            contentDescription = null,
            Modifier.width(63.dp).height(40.dp),
        )
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(hint, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Button(onClick, Modifier.height(48.dp)) {
            Text(button, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

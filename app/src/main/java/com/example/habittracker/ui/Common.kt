package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.composed
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.habittracker.R
import com.example.habittracker.ui.theme.markDrawable
import java.time.YearMonth
import java.time.format.DateTimeFormatter

internal val monthNameFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM")

/** "January 3", for TalkBack (010 R14, R17). */
internal val fullDayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM d")

/** "Jan 3", on screen (010 R13, R17). */
/** A percentage in the phone's own format: "44%" in English, Arabic's form when translated (011 R29). */
internal fun formatPercent(value: Int, locale: java.util.Locale = java.util.Locale.getDefault()): String =
    java.text.NumberFormat.getPercentInstance(locale).format(value / 100.0)

/** "Oct": a pill's last month on Habits (011 R20). */
internal val shortMonthNameFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM")

internal val shortDayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d")
private val monthYearFormat = DateTimeFormatter.ofPattern("MMMM yyyy")

@Composable
internal fun SaveFailedBanner() {
    Text(
        stringResource(R.string.save_failed),
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(12.dp),
        color = MaterialTheme.colorScheme.onErrorContainer,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
internal fun LoadFailedMessage(onRetry: () -> Unit) {
    CenteredMessage(stringResource(R.string.loading_failed)) {
        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
internal fun CenteredMessage(text: String, action: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        Box(Modifier.padding(top = 16.dp)) { action() }
    }
}

/**
 * One row of a white card that spans several list items: rounded at its ends, divided inside. An
 * [outlined] card has a thin line around the whole card, not around each row.
 */
@Composable
internal fun CardItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val first = index == 0
    val last = index == count - 1
    fun shape(radius: Dp): Shape {
        val top = if (first) radius else 0.dp
        val bottom = if (last) radius else 0.dp
        return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    }
    val outline = if (outlined) {
        Modifier
            .background(MaterialTheme.colorScheme.outlineVariant, shape(18.dp))
            .padding(start = 1.dp, end = 1.dp, top = if (first) 1.dp else 0.dp, bottom = if (last) 1.dp else 0.dp)
    } else {
        Modifier
    }
    Column(
        modifier
            .then(outline)
            .clip(shape(if (outlined) 17.dp else 18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, shape(if (outlined) 17.dp else 18.dp)),
    ) {
        content()
        if (!last) {
            HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** The app's snackbar: a message and, if [actionLabel] is set, one action. */
@Composable
internal fun ActionSnackbar(message: String, actionLabel: String?, onAction: () -> Unit) {
    Snackbar(
        Modifier.padding(12.dp),
        shape = RoundedCornerShape(14.dp),
        action = actionLabel?.let { label ->
            {
                TextButton(
                    onClick = onAction,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary),
                ) { Text(label, fontWeight = FontWeight.Bold) }
            }
        },
    ) { Text(message) }
}

/** A habit's name and subtitle, with its action at the end. */
@Composable
internal fun HabitRowLayout(name: String, subtitle: String, trailing: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

/**
 * The arch at the end of a top bar: the app's quiet signature on every screen (008 R24). Not a button, and
 * without a description, so TalkBack skips it. Never mirrored (006 R15). [end] puts it 16 dp from the screen's edge.
 */
@Composable
internal fun BrandMark(end: Dp) {
    Image(
        painterResource(markDrawable),
        contentDescription = null,
        Modifier.padding(start = 12.dp, end = end).size(width = 38.dp, height = 24.dp),
    )
}

/** "October", or "October 2025" when it isn't this year. */
internal fun monthLabel(month: YearMonth, current: YearMonth): String =
    month.format(if (month.year == current.year) monthNameFormat else monthYearFormat)

@Composable
internal fun lastTrackedText(month: YearMonth, current: YearMonth): String =
    stringResource(R.string.status_last_tracked, monthLabel(month, current))

/** What a long press and a drag on something that can be moved do (009 R21, R22). */
internal class LiftAndDrag(
    /** False where nothing can move: then a long press only calls [onDisabledPress]. */
    val enabled: Boolean,
    val onDisabledPress: () -> Unit,
    val onStart: () -> Unit,
    /** How far the finger moved since the last call, in pixels on screen. */
    val onDrag: (Offset) -> Unit,
    val onEnd: () -> Unit,
    val onCancel: () -> Unit,
    /** True when something else is already moving: then a long press does nothing and takes no events. */
    val busy: () -> Boolean = { false },
)

/**
 * Holding a finger still lifts at once, without waiting for it to move, and the lifted thing then follows the finger
 * until it is let go (009 R21, R22). Once lifted, every event is taken before the children and the parents see it,
 * so letting go is never also a tap, on this or on a button inside it, and a scrolling parent doesn't scroll. Before
 * that, a tap and a scroll work as usual. Place it after `clickable`, so it sees the events first.
 */
internal fun Modifier.liftAndDrag(key: Any, gesture: LiftAndDrag): Modifier = composed {
    // The gesture outlives recompositions, so it calls the latest callbacks: the order changes while it lasts.
    val latest by rememberUpdatedState(gesture)
    pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pressed = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            val handled = latest
            if (handled.busy()) return@awaitEachGesture
            if (!handled.enabled) {
                handled.onDisabledPress()
                takeUntilUp()
                return@awaitEachGesture
            }
            handled.onStart()
            followUntilUp(
                next = {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val step = event.changes.firstOrNull { it.id == pressed.id }?.let(::dragStep)
                    event.changes.forEach { it.consume() }
                    step
                },
                onDrag = { latest.onDrag(it) },
                onEnd = { latest.onEnd() },
                onCancel = { latest.onCancel() },
            )
        }
    }
}

/** One pointer event, as a lifted thing sees it: how far the finger moved, and whether it was let go. */
internal data class DragStep(val moved: Offset, val up: Boolean)

/**
 * [change] as a [DragStep]. The move is read from the positions, so it is there whether or not the change was
 * consumed: a consumed change's `positionChange()` is zero, which left a long-pressed row lifted but still (014 R8).
 */
internal fun dragStep(change: PointerInputChange): DragStep =
    DragStep(change.position - change.previousPosition, change.changedToUpIgnoreConsumed())

/**
 * Moves a lifted thing with the finger until the finger leaves the screen, then drops it with [onEnd] (009 R22,
 * 014 R8). A finger held still, however long, keeps it lifted: nothing here ends on time. [next] gives null when the
 * pointer is gone, and a cancelled gesture calls [onCancel].
 */
internal inline fun followUntilUp(
    // Inline, so [next] can wait for pointer events in the gesture's own scope.
    next: () -> DragStep?,
    onDrag: (Offset) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit,
) {
    var lifted = true
    try {
        while (true) {
            val step = next() ?: break
            if (step.up) {
                lifted = false
                onEnd()
                return
            }
            if (step.moved != Offset.Zero) onDrag(step.moved)
        }
    } finally {
        if (lifted) onCancel()
    }
}

private suspend fun AwaitPointerEventScope.takeUntilUp() {
    do {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}


/**
 * A top bar's title on one line. A bar is 64 dp tall, so a second line is cut in half: at 200 % font on a 360 dp phone
 * "December habits" was. The text shrinks just enough to fit, down to [titleScale]'s floor, and only past that ends
 * in "…".
 */
@Composable
internal fun BarTitle(text: String) {
    val style = LocalTextStyle.current.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints {
        val room = with(LocalDensity.current) { maxWidth.toPx() }
        val scale = titleScale(room) { s ->
            measurer.measure(text, style.copy(fontSize = style.fontSize * s), maxLines = 1, softWrap = false).size.width.toFloat()
        }
        Text(
            text,
            style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * How much a title shrinks to fit in [room] pixels, given its [width] at a scale: 1 when it fits, never below 0.5
 * (then "…"). Measured again at each try, because Android 14 scales big text less than small text at large font
 * sizes, so halving the sp doesn't halve the width.
 */
internal inline fun titleScale(room: Float, width: (Float) -> Float): Float {
    var scale = 1f
    repeat(6) {
        val w = width(scale)
        if (w <= room || w <= 0f) return scale
        scale = (scale * room / w * 0.98f).coerceAtLeast(0.5f)
        if (scale == 0.5f) return scale
    }
    return scale
}

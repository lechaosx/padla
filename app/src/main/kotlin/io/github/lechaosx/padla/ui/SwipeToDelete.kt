package io.github.lechaosx.padla.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.MutableState
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.lechaosx.padla.R
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Sets [touching] while a finger is on this element, seen before anything inside handles it, so that what it shows can
 * wait to change until it is let go.
 */
fun Modifier.touching(touching: MutableState<Boolean>): Modifier = pointerInput(touching) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        touching.value = true
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
        } while (event.changes.any { it.pressed })
        touching.value = false
    }
}

/** A row's swipe either way, so that it suits either hand, which deletes the row. */
@Stable
class Swipe(val state: AnchoredDraggableState<SwipeToDismissBoxValue>, val fling: FlingBehavior)

@Composable
fun rememberSwipe(): Swipe {
    // Remembered, not saved: a list restores saved item state by key, so a row put back by Undo would come back swiped
    // away and delete itself again.
    val state = remember { AnchoredDraggableState(SwipeToDismissBoxValue.Settled) }
    val fling = AnchoredDraggableDefaults.flingBehavior(state, SwipeToDismissBoxDefaults.positionalThreshold)
    return remember(state, fling) { Swipe(state, fling) }
}

/** Lets a sideways drag anywhere on this element move [swipe], while [enabled] and until the row is swiped away. */
fun Modifier.swipeable(swipe: Swipe, enabled: Boolean = true): Modifier = anchoredDraggable(
    swipe.state,
    Orientation.Horizontal,
    enabled = enabled && swipe.state.settledValue == SwipeToDismissBoxValue.Settled,
    flingBehavior = swipe.fling,
)

/**
 * The part of a row that [swipe] slides away, over a Delete slot that fills what it uncovers; [onDelete] runs once it
 * is gone. Only this part slides, so the rest of the row can stay in place.
 */
@Composable
fun SwipedAway(swipe: Swipe, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = swipe.state
    LaunchedEffect(state.settledValue) { if (state.settledValue != SwipeToDismissBoxValue.Settled) onDelete() }
    val direction by remember(state) { derivedStateOf { state.offset.takeUnless { it.isNaN() }?.sign ?: 0f } }
    Box(
        modifier
            .clipToBounds()
            .onSizeChanged {
                val width = it.width.toFloat()
                state.updateAnchors(
                    DraggableAnchors {
                        SwipeToDismissBoxValue.Settled at 0f
                        SwipeToDismissBoxValue.StartToEnd at width
                        SwipeToDismissBoxValue.EndToStart at -width
                    },
                )
            },
    ) {
        if (direction != 0f) DeleteBehind(end = direction < 0, offset = { state.offset }, Modifier.matchParentSize())
        Box(Modifier.offset { IntOffset(state.offset.takeUnless { it.isNaN() }?.roundToInt() ?: 0, 0) }) { content() }
    }
}

/**
 * The Delete slot, at the row's [end] when swiped toward the start, else at its start. It fills what the row has
 * uncovered by its [offset], short of the row, so that its corners stay round on both sides.
 */
@Composable
private fun DeleteBehind(end: Boolean, offset: () -> Float, modifier: Modifier) {
    Box(modifier.padding(horizontal = 4.dp), contentAlignment = if (end) Alignment.CenterEnd else Alignment.CenterStart) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxHeight()
                .layout { measurable, constraints ->
                    val width = (abs(offset()) - 8.dp.toPx()).roundToInt().coerceIn(0, constraints.maxWidth)
                    val slot = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(width, slot.height) { slot.place(0, 0) }
                }
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.errorContainer)
                .wrapContentWidth(if (end) Alignment.End else Alignment.Start, unbounded = true)
                .padding(horizontal = 20.dp),
        ) {
            Icon(painterResource(R.drawable.ic_delete), null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                stringResource(R.string.delete),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

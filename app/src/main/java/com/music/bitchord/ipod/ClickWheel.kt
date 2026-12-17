package com.music.bitchord.ipod

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

enum class WheelButton { Menu, Next, PlayPause, Previous, Select }

private const val STEP_RADIANS = (PI / 9).toFloat() // one tick every 20 degrees

@Composable
fun ClickWheel(
    diameter: Dp,
    body: BodyColor,
    onScroll: (Int) -> Unit,
    onButton: (WheelButton) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scroll by rememberUpdatedState(onScroll)
    val press by rememberUpdatedState(onButton)

    fun feedback() {
        if (IPodSettings.clicks) view.playSoundEffect(SoundEffectConstants.CLICK)
        if (IPodSettings.haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    Box(
        modifier
            .size(diameter)
            .background(body.wheel, CircleShape)
            .border(1.dp, body.wheelText.copy(alpha = 0.25f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.width / 2f
                    val startDistance = hypot(down.position.x - cx, down.position.y - cy)
                    if (startDistance > radius) return@awaitEachGesture
                    val inCenter = startDistance < radius * 0.38f
                    var last = atan2(down.position.y - cy, down.position.x - cx)
                    var travelled = 0f
                    var pending = 0f
                    var moved = 0f
                    var previous = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) {
                            if (moved < 14.dp.toPx() && abs(travelled) < STEP_RADIANS) {
                                val dx = down.position.x - cx
                                val dy = down.position.y - cy
                                val button = when {
                                    inCenter -> WheelButton.Select
                                    abs(dx) > abs(dy) -> if (dx > 0) WheelButton.Next else WheelButton.Previous
                                    dy > 0 -> WheelButton.PlayPause
                                    else -> WheelButton.Menu
                                }
                                feedback()
                                press(button)
                            }
                            break
                        }
                        moved += (change.position - previous).getDistance()
                        previous = change.position
                        if (inCenter) continue
                        val angle = atan2(change.position.y - cy, change.position.x - cx)
                        var delta = angle - last
                        if (delta > PI) delta -= (2 * PI).toFloat()
                        if (delta < -PI) delta += (2 * PI).toFloat()
                        last = angle
                        travelled += delta
                        pending += delta
                        while (abs(pending) >= STEP_RADIANS) {
                            val direction = if (pending > 0) 1 else -1
                            pending -= direction * STEP_RADIANS
                            feedback()
                            scroll(direction)
                        }
                    }
                }
            },
    ) {
        val tint = body.wheelText
        Text(
            "MENU",
            color = tint,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = diameter * 0.07f),
        )
        val icon = Modifier.size(diameter * 0.1f)
        Row(Modifier.align(Alignment.CenterStart).padding(start = diameter * 0.06f)) {
            Icon(Icons.Rounded.FastRewind, "Previous", tint = tint, modifier = icon)
        }
        Row(Modifier.align(Alignment.CenterEnd).padding(end = diameter * 0.06f)) {
            Icon(Icons.Rounded.FastForward, "Next", tint = tint, modifier = icon)
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = diameter * 0.06f)) {
            Icon(Icons.Rounded.PlayArrow, "Play or pause", tint = tint, modifier = icon)
            Icon(Icons.Rounded.Pause, null, tint = tint, modifier = icon)
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(diameter * 0.38f)
                    .background(Brush.verticalGradient(listOf(body.bottom, body.top)), CircleShape)
                    .border(1.dp, tint.copy(alpha = 0.25f), CircleShape),
            )
        }
    }
}

package com.aircast.ui.cast

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Gesture-driven touchpad overlay.
 *
 * Each gesture detector runs in its own pointerInput block — stacking them in
 * one block causes the second detector to never execute (each suspends forever).
 *
 * Gesture mapping:
 *  - Tap              → onTap (play/pause toggle)
 *  - Double-tap left  → onDoubleTapLeft (seek -10s)
 *  - Double-tap right → onDoubleTapRight (seek +10s)
 *  - Horizontal drag  → onSeekDelta (accumulated; callers apply threshold logic)
 *  - Vertical drag    → onVolumeDelta (positive = volume up)
 */
@Composable
fun GestureTouchpad(
    onTap: () -> Unit,
    onDoubleTapLeft: () -> Unit,
    onDoubleTapRight: () -> Unit,
    onSeekDelta: (Float) -> Unit,
    onVolumeDelta: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    // Seek accumulator — only fires seekRelative when threshold crossed
    var seekAccumulator by remember { mutableFloatStateOf(0f) }
    val seekThresholdPx = 60f

    // Feedback hint overlay — briefly shows what gesture was detected
    var feedbackText by remember { mutableStateOf("") }
    var showFeedback by remember { mutableStateOf(false) }

    fun showHint(text: String) {
        feedbackText = text
        showFeedback = true
    }

    Box(
        modifier = modifier
            // Block 1: tap + double-tap (MUST be separate from drag blocks)
            .pointerInput(onTap, onDoubleTapLeft, onDoubleTapRight) {
                detectTapGestures(
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showHint("Play / Pause")
                        onTap()
                    },
                    onDoubleTap = { offset ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (offset.x > size.width / 2f) {
                            showHint("+10s")
                            onDoubleTapRight()
                        } else {
                            showHint("-10s")
                            onDoubleTapLeft()
                        }
                    }
                )
            }
            // Block 2: horizontal drag → seek (accumulate; fire on threshold)
            .pointerInput(onSeekDelta) {
                detectHorizontalDragGestures(
                    onDragEnd = { seekAccumulator = 0f }
                ) { change, dragAmount ->
                    change.consume()
                    seekAccumulator += dragAmount
                    if (kotlin.math.abs(seekAccumulator) >= seekThresholdPx) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val direction = if (seekAccumulator > 0) 1 else -1
                        showHint(if (direction > 0) ">> Seek" else "<< Seek")
                        onSeekDelta(direction * seekThresholdPx)
                        seekAccumulator = 0f
                    }
                }
            }
            // Block 3: vertical drag → volume (negative dragAmount = finger moving up = louder)
            .pointerInput(onVolumeDelta) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    // dragAmount is positive going DOWN; invert so swipe-up = increase volume
                    onVolumeDelta(-dragAmount / size.height.toFloat())
                }
            }
    ) {
        // Gesture feedback hint — fades in, auto-hides after 800ms
        LaunchedEffect(showFeedback, feedbackText) {
            if (showFeedback) {
                delay(800)
                showFeedback = false
            }
        }

        AnimatedVisibility(
            visible = showFeedback,
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(300)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = feedbackText,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

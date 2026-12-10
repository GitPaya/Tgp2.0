package com.example.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset

/**
 * Apple/iOS-calibrated motion curve (matches UINavigationController / fluid spring physics).
 */
val IosEasing = CubicBezierEasing(0.28f, 0.0f, 0.16f, 1.0f)

val IosSpringSnappy = spring<Float>(
    dampingRatio = 0.78f,
    stiffness = 520f
)

val IosSpringBouncy = spring<Float>(
    dampingRatio = 0.62f,
    stiffness = 440f
)

val IosSpringFluid = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 380f
)

val IosOffsetSpring = spring<IntOffset>(
    dampingRatio = 0.88f,
    stiffness = 380f
)

/**
 * Authentic iOS push/pop transition:
 * Push: new screen glides in from the right while the underlying screen parallaxes slightly left & scales down.
 * Pop: underlying screen emerges from -26% parallax while top screen slides out right.
 */
fun iosPushTransition(isPush: Boolean): ContentTransform {
    return if (isPush) {
        (slideInHorizontally(
            animationSpec = tween(durationMillis = 340, easing = IosEasing),
            initialOffsetX = { fullWidth -> fullWidth }
        ) + fadeIn(
            animationSpec = tween(durationMillis = 220)
        )) togetherWith (slideOutHorizontally(
            animationSpec = tween(durationMillis = 340, easing = IosEasing),
            targetOffsetX = { fullWidth -> -(fullWidth * 0.24f).toInt() }
        ) + scaleOut(
            animationSpec = tween(durationMillis = 340, easing = IosEasing),
            targetScale = 0.96f
        ) + fadeOut(
            animationSpec = tween(durationMillis = 260)
        ))
    } else {
        (slideInHorizontally(
            animationSpec = tween(durationMillis = 320, easing = IosEasing),
            initialOffsetX = { fullWidth -> -(fullWidth * 0.24f).toInt() }
        ) + scaleIn(
            animationSpec = tween(durationMillis = 320, easing = IosEasing),
            initialScale = 0.96f
        ) + fadeIn(
            animationSpec = tween(durationMillis = 240)
        )) togetherWith (slideOutHorizontally(
            animationSpec = tween(durationMillis = 320, easing = IosEasing),
            targetOffsetX = { fullWidth -> fullWidth }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 200)
        ))
    }
}

/**
 * Crisp directional tab switch with subtle iOS parallax glide and micro-scale.
 */
fun iosTabTransition(isForward: Boolean): ContentTransform {
    val direction = if (isForward) 1 else -1
    return (slideInHorizontally(
        animationSpec = tween(durationMillis = 260, easing = IosEasing),
        initialOffsetX = { fullWidth -> direction * (fullWidth * 0.12f).toInt() }
    ) + fadeIn(
        animationSpec = tween(durationMillis = 220)
    ) + scaleIn(
        animationSpec = tween(durationMillis = 260, easing = IosEasing),
        initialScale = 0.985f
    )) togetherWith (slideOutHorizontally(
        animationSpec = tween(durationMillis = 240, easing = IosEasing),
        targetOffsetX = { fullWidth -> -direction * (fullWidth * 0.10f).toInt() }
    ) + fadeOut(
        animationSpec = tween(durationMillis = 160)
    ))
}

/**
 * Fluid question-card swipe transition inside QuizScreen.
 */
fun iosQuestionTransition(isForward: Boolean): ContentTransform {
    val direction = if (isForward) 1 else -1
    return (slideInHorizontally(
        animationSpec = IosOffsetSpring,
        initialOffsetX = { fullWidth -> direction * (fullWidth * 0.28f).toInt() }
    ) + fadeIn(
        animationSpec = tween(durationMillis = 200)
    )) togetherWith (slideOutHorizontally(
        animationSpec = IosOffsetSpring,
        targetOffsetX = { fullWidth -> -direction * (fullWidth * 0.22f).toInt() }
    ) + fadeOut(
        animationSpec = tween(durationMillis = 150)
    ))
}

val IosExpandVertically: EnterTransition = expandVertically(
    animationSpec = spring(
        dampingRatio = 0.84f,
        stiffness = 400f
    )
) + fadeIn(animationSpec = tween(220))

val IosShrinkVertically: ExitTransition = shrinkVertically(
    animationSpec = spring(
        dampingRatio = 0.9f,
        stiffness = 420f
    )
) + fadeOut(animationSpec = tween(160))

/**
 * Tactile iOS press scale-down + optional micro-haptic feedback.
 */
fun Modifier.iosPressable(
    enabled: Boolean = true,
    pressedScale: Float = 0.968f,
    enableHaptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = IosSpringSnappy,
        label = "ios_press_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.92f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "ios_press_alpha"
    )

    LaunchedEffect(isPressed) {
        if (isPressed && enabled && enableHaptic) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

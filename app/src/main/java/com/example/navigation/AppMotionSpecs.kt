package com.example.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import kotlin.math.roundToInt

/**
 * Unified shared-axis depth, glide, and orbital bloom motion specifications
 * across every screen, tab bar, modal sheet, and root stage in GymChal.
 */
object AppMotionSpecs {
    private val SmoothDecelerate = CubicBezierEasing(0.18f, 0.92f, 0.24f, 1f)
    private val CrispExit = CubicBezierEasing(0.4f, 0f, 0.68f, 0.9f)
    private const val TAB_DURATION_MS = 280
    private const val PUSH_DURATION_MS = 320
    private const val FADE_DURATION_MS = 230

    fun tabEnter(direction: Int): EnterTransition {
        val sign = if (direction >= 0) 1 else -1
        return slideInHorizontally(
            animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.16f).roundToInt() * sign } +
            scaleIn(
                initialScale = 0.97f,
                animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = SmoothDecelerate)
            ) +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))
    }

    fun tabExit(direction: Int): ExitTransition {
        val sign = if (direction >= 0) -1 else 1
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.12f).roundToInt() * sign } +
            scaleOut(
                targetScale = 0.97f,
                animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = CrispExit)
            ) +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 40, easing = CrispExit))
    }

    fun pushEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.28f).roundToInt() } +
            scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
            ) +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))

    fun pushExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> -(fullWidth * 0.12f).roundToInt() } +
            scaleOut(
                targetScale = 0.95f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = CrispExit)
            ) +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 20, easing = CrispExit))

    fun popEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> -(fullWidth * 0.12f).roundToInt() } +
            scaleIn(
                initialScale = 0.95f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
            ) +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))

    fun popExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.28f).roundToInt() } +
            scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = CrispExit)
            ) +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 20, easing = CrispExit))

    /** Top-right bell/ring reveal motion for Activity Hub. */
    fun ringHubEnter(): EnterTransition =
        slideInVertically(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullHeight -> -(fullHeight * 0.08f).roundToInt() } +
            scaleIn(
                initialScale = 0.93f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
            ) +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))

    fun ringHubExit(): ExitTransition =
        slideOutVertically(
            animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = CrispExit)
        ) { fullHeight -> -(fullHeight * 0.06f).roundToInt() } +
            scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = CrispExit)
            ) +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 30, easing = CrispExit))

    /** Luminous upward bloom transition for opening Ask AI from floating orb or FAB. */
    fun aiOrbEnter(): EnterTransition =
        slideInVertically(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullHeight -> (fullHeight * 0.14f).roundToInt() } +
            scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
            ) +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))

    fun aiOrbExit(): ExitTransition =
        slideOutVertically(
            animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = CrispExit)
        ) { fullHeight -> (fullHeight * 0.12f).roundToInt() } +
            scaleOut(
                targetScale = 0.93f,
                animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = CrispExit)
            ) +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 30, easing = CrispExit))

    fun modalSheetEnter(): EnterTransition =
        slideInVertically(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullHeight -> (fullHeight * 0.16f).roundToInt() } +
            scaleIn(
                initialScale = 0.97f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
            ) +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))

    fun modalSheetExit(): ExitTransition =
        slideOutVertically(
            animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = CrispExit)
        ) { fullHeight -> (fullHeight * 0.16f).roundToInt() } +
            scaleOut(
                targetScale = 0.97f,
                animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = CrispExit)
            ) +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 30, easing = CrispExit))

    fun rootStageTransform(forward: Boolean = true): ContentTransform {
        val dir = if (forward) 1 else -1
        val enter = slideInHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.08f).roundToInt() * dir } +
            scaleIn(
                initialScale = 0.97f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
            ) +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))
        val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = CrispExit)
        ) { fullWidth -> -(fullWidth * 0.06f).roundToInt() * dir } +
            scaleOut(
                targetScale = 0.98f,
                animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = CrispExit)
            ) +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 30, easing = CrispExit))
        return enter togetherWith exit
    }
}

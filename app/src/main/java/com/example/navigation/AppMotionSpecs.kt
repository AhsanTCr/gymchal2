package com.example.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import kotlin.math.roundToInt

/**
 * Unified shared-horizontal glide + soft fade motion specifications used across all navigators
 * and top-level stage transitions in GymChal.
 */
object AppMotionSpecs {
    private val SmoothDecelerate = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    private const val TAB_DURATION_MS = 280
    private const val PUSH_DURATION_MS = 300
    private const val FADE_DURATION_MS = 230

    fun tabEnter(direction: Int): EnterTransition {
        val sign = if (direction >= 0) 1 else -1
        return slideInHorizontally(
            animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.18f).roundToInt() * sign } +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))
    }

    fun tabExit(direction: Int): ExitTransition {
        val sign = if (direction >= 0) -1 else 1
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.14f).roundToInt() * sign } +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 30, easing = SmoothDecelerate))
    }

    fun pushEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.28f).roundToInt() } +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))

    fun pushExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> -(fullWidth * 0.10f).roundToInt() } +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 20, easing = SmoothDecelerate))

    fun popEnter(): EnterTransition =
        slideInHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> -(fullWidth * 0.10f).roundToInt() } +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))

    fun popExit(): ExitTransition =
        slideOutHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.28f).roundToInt() } +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 20, easing = SmoothDecelerate))

    fun modalSheetEnter(): EnterTransition =
        slideInVertically(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullHeight -> (fullHeight * 0.16f).roundToInt() } +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))

    fun modalSheetExit(): ExitTransition =
        slideOutVertically(
            animationSpec = tween(durationMillis = TAB_DURATION_MS, easing = SmoothDecelerate)
        ) { fullHeight -> (fullHeight * 0.16f).roundToInt() } +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 30, easing = SmoothDecelerate))

    fun rootStageTransform(forward: Boolean = true): ContentTransform {
        val dir = if (forward) 1 else -1
        val enter = slideInHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> (fullWidth * 0.14f).roundToInt() * dir } +
            fadeIn(animationSpec = tween(durationMillis = FADE_DURATION_MS, easing = SmoothDecelerate))
        val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = PUSH_DURATION_MS, easing = SmoothDecelerate)
        ) { fullWidth -> -(fullWidth * 0.10f).roundToInt() * dir } +
            fadeOut(animationSpec = tween(durationMillis = FADE_DURATION_MS - 30, easing = SmoothDecelerate))
        return enter togetherWith exit
    }
}

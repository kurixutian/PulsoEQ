package com.kurixutian.pulso.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

object PulsoMotion {
    val EmphasizedEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    val SnappySpring = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    val SmoothSpring = spring<Float>(
        dampingRatio = 0.85f,
        stiffness = 380f
    )

    val NavIndicatorSpring = spring<Float>(
        dampingRatio = 0.55f,
        stiffness = 480f
    )

    fun <T> standardTween(durationMillis: Int = 320) = tween<T>(
        durationMillis = durationMillis,
        easing = EmphasizedEasing
    )
}

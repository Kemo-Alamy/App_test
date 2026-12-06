package com.tasks3d.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.tasks3d.app.ui.theme.CosmicBgDark
import com.tasks3d.app.ui.theme.DeepCobalt
import com.tasks3d.app.ui.theme.ElectricCyan
import com.tasks3d.app.ui.theme.IndigoAccent
import com.tasks3d.app.ui.theme.NeonViolet
import com.tasks3d.app.ui.theme.PearlBgLight
import kotlin.math.cos
import kotlin.math.sin

private data class Vec3(val x: Float, val y: Float, val z: Float)

@Composable
fun Motion3DBackground(
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "motion3d_bg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_phase"
    )

    val baseBg = if (darkTheme) CosmicBgDark else PearlBgLight
    val cyanGlow = if (darkTheme) ElectricCyan else DeepCobalt
    val violetGlow = if (darkTheme) NeonViolet else IndigoAccent

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val orb1 = Offset(w * (0.22f + 0.1f * cos(phase)), h * (0.16f + 0.06f * sin(phase)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cyanGlow.copy(alpha = if (darkTheme) 0.25f else 0.15f), Color.Transparent),
                    center = orb1,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = orb1
            )

            val orb2 = Offset(w * (0.82f + 0.08f * sin(phase)), h * (0.76f + 0.08f * cos(phase)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(violetGlow.copy(alpha = if (darkTheme) 0.26f else 0.15f), Color.Transparent),
                    center = orb2,
                    radius = w * 0.75f
                ),
                radius = w * 0.75f,
                center = orb2
            )

            val horizonY = h * 0.62f
            val gridColor = cyanGlow.copy(alpha = if (darkTheme) 0.10f else 0.08f)
            for (i in -6..6) {
                val topX = w * 0.5f + i * (w * 0.04f)
                val bottomX = w * 0.5f + i * (w * 0.22f)
                drawLine(
                    color = gridColor,
                    start = Offset(topX, horizonY),
                    end = Offset(bottomX, h),
                    strokeWidth = 1.4f
                )
            }
            for (row in 0..7) {
                val t = row / 7f
                val y = horizonY + (h - horizonY) * (t * t)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.4f
                )
            }

            drawRotating3DCube(
                center = Offset(w * 0.80f, h * 0.20f),
                scale = w * 0.14f,
                angleX = phase * 0.9f,
                angleY = phase * 1.3f,
                color = cyanGlow.copy(alpha = if (darkTheme) 0.28f else 0.20f)
            )

            drawRotating3DOctahedron(
                center = Offset(w * 0.18f, h * 0.78f),
                scale = w * 0.13f,
                angleX = -phase * 0.7f,
                angleY = phase * 1.1f,
                color = violetGlow.copy(alpha = if (darkTheme) 0.28f else 0.20f)
            )
        }
    }
}

@Composable
fun Floating3DCrystalBadge(
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "crystal_badge")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "crystal_angle"
    )
    val primary = if (darkTheme) ElectricCyan else DeepCobalt
    val secondary = if (darkTheme) NeonViolet else IndigoAccent

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.42f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.28f), Color.Transparent),
                center = center,
                radius = radius * 1.4f
            ),
            radius = radius * 1.4f,
            center = center
        )
        drawRotating3DOctahedron(
            center = center,
            scale = radius,
            angleX = 0.45f,
            angleY = angle,
            color = primary,
            accentColor = secondary
        )
    }
}

private fun project3D(v: Vec3, angleX: Float, angleY: Float, center: Offset, scale: Float): Offset {
    val cosY = cos(angleY)
    val sinY = sin(angleY)
    val x1 = v.x * cosY - v.z * sinY
    val z1 = v.x * sinY + v.z * cosY

    val cosX = cos(angleX)
    val sinX = sin(angleX)
    val y2 = v.y * cosX - z1 * sinX
    val z2 = v.y * sinX + z1 * cosX

    val fov = 3.2f
    val factor = fov / (fov + z2)
    return Offset(
        x = center.x + x1 * scale * factor,
        y = center.y + y2 * scale * factor
    )
}

private fun DrawScope.drawRotating3DCube(
    center: Offset,
    scale: Float,
    angleX: Float,
    angleY: Float,
    color: Color
) {
    val vertices = listOf(
        Vec3(-1f, -1f, -1f), Vec3(1f, -1f, -1f),
        Vec3(1f, 1f, -1f), Vec3(-1f, 1f, -1f),
        Vec3(-1f, -1f, 1f), Vec3(1f, -1f, 1f),
        Vec3(1f, 1f, 1f), Vec3(-1f, 1f, 1f)
    ).map { project3D(it, angleX, angleY, center, scale) }

    val edges = listOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 0,
        4 to 5, 5 to 6, 6 to 7, 7 to 4,
        0 to 4, 1 to 5, 2 to 6, 3 to 7
    )
    edges.forEach { (a, b) ->
        drawLine(
            color = color,
            start = vertices[a],
            end = vertices[b],
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRotating3DOctahedron(
    center: Offset,
    scale: Float,
    angleX: Float,
    angleY: Float,
    color: Color,
    accentColor: Color = color
) {
    val vertices = listOf(
        Vec3(0f, -1.25f, 0f),
        Vec3(1f, 0f, 0f),
        Vec3(0f, 0f, 1f),
        Vec3(-1f, 0f, 0f),
        Vec3(0f, 0f, -1f),
        Vec3(0f, 1.25f, 0f)
    ).map { project3D(it, angleX, angleY, center, scale) }

    val topEdges = listOf(0 to 1, 0 to 2, 0 to 3, 0 to 4)
    val midEdges = listOf(1 to 2, 2 to 3, 3 to 4, 4 to 1)
    val botEdges = listOf(5 to 1, 5 to 2, 5 to 3, 5 to 4)

    topEdges.forEach { (a, b) ->
        drawLine(color = color, start = vertices[a], end = vertices[b], strokeWidth = 2.6f, cap = StrokeCap.Round)
    }
    midEdges.forEach { (a, b) ->
        drawLine(color = accentColor, start = vertices[a], end = vertices[b], strokeWidth = 2.6f, cap = StrokeCap.Round)
    }
    botEdges.forEach { (a, b) ->
        drawLine(color = color, start = vertices[a], end = vertices[b], strokeWidth = 2.6f, cap = StrokeCap.Round)
    }
}

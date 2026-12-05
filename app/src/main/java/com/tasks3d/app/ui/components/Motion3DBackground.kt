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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.tasks3d.app.ui.theme.CosmicBgDark
import com.tasks3d.app.ui.theme.DeepCobalt
import com.tasks3d.app.ui.theme.ElectricCyan
import com.tasks3d.app.ui.theme.IndigoAccent
import com.tasks3d.app.ui.theme.NeonViolet
import com.tasks3d.app.ui.theme.PearlBgLight
import kotlin.math.cos
import kotlin.math.sin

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
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_phase"
    )

    val baseBg = if (darkTheme) CosmicBgDark else PearlBgLight
    val orb1Color = if (darkTheme) ElectricCyan.copy(alpha = 0.22f) else DeepCobalt.copy(alpha = 0.14f)
    val orb2Color = if (darkTheme) NeonViolet.copy(alpha = 0.24f) else IndigoAccent.copy(alpha = 0.14f)
    val waveColor = if (darkTheme) ElectricCyan.copy(alpha = 0.08f) else DeepCobalt.copy(alpha = 0.07f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val orb1Center = Offset(
                x = w * (0.25f + 0.12f * cos(phase)),
                y = h * (0.18f + 0.08f * sin(phase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb1Color, Color.Transparent),
                    center = orb1Center,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = orb1Center
            )

            val orb2Center = Offset(
                x = w * (0.78f + 0.10f * sin(phase)),
                y = h * (0.72f + 0.10f * cos(phase * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb2Color, Color.Transparent),
                    center = orb2Center,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = orb2Center
            )

            for (layer in 0..2) {
                val path = Path()
                val baseY = h * (0.35f + layer * 0.18f)
                val amplitude = 28f + layer * 14f
                path.moveTo(0f, baseY)
                var x = 0f
                while (x <= w) {
                    val norm = x / w
                    val y = baseY + sin(norm * 4.5f + phase + layer * 1.1f) * amplitude
                    path.lineTo(x, y)
                    x += 24f
                }
                drawPath(
                    path = path,
                    color = waveColor,
                    style = Stroke(width = 2f)
                )
            }
        }
    }
}

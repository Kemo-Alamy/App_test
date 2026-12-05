package com.tasks3d.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun Animated3DCheckbox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (checked) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "check_scale"
    )

    val checkProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "check_progress"
    )

    val fillColor by animateColorAsState(
        targetValue = if (checked) primary else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "check_fill"
    )

    val borderColor by animateColorAsState(
        targetValue = if (checked) primary else outline,
        animationSpec = tween(durationMillis = 180),
        label = "check_border"
    )

    Box(
        modifier = modifier
            .size(36.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCheckedChange()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            val radius = this.size.minDimension / 2f
            drawCircle(
                color = fillColor,
                radius = radius
            )
            drawCircle(
                color = borderColor,
                radius = radius,
                style = Stroke(width = 2.dp.toPx())
            )

            if (checkProgress > 0f) {
                val p1 = Offset(this.size.width * 0.28f, this.size.height * 0.52f)
                val p2 = Offset(this.size.width * 0.44f, this.size.height * 0.68f)
                val p3 = Offset(this.size.width * 0.74f, this.size.height * 0.34f)

                val firstSeg = (checkProgress * 2f).coerceIn(0f, 1f)
                val secondSeg = ((checkProgress - 0.5f) * 2f).coerceIn(0f, 1f)

                drawLine(
                    color = Color.White,
                    start = p1,
                    end = Offset(
                        p1.x + (p2.x - p1.x) * firstSeg,
                        p1.y + (p2.y - p1.y) * firstSeg
                    ),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                if (secondSeg > 0f) {
                    drawLine(
                        color = Color.White,
                        start = p2,
                        end = Offset(
                            p2.x + (p3.x - p2.x) * secondSeg,
                            p2.y + (p3.y - p2.y) * secondSeg
                        ),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

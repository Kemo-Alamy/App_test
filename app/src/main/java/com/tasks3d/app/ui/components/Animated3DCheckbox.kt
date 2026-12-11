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
fun Animated3DCheckbox(checked: Boolean, onCheckedChange: () -> Unit, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f)
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (checked) 1.15f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "check_scale")
    val checkProgress by animateFloatAsState(if (checked) 1f else 0f, tween(220), label = "check_progress")
    val fillColor by animateColorAsState(if (checked) primary else Color.Transparent, tween(180), label = "check_fill")
    val borderColor by animateColorAsState(if (checked) primary else outline, tween(180), label = "check_border")

    Box(
        modifier = modifier.size(36.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress); onCheckedChange()
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }) {
            val radius = this.size.minDimension / 2f
            drawCircle(color = fillColor, radius = radius)
            drawCircle(color = borderColor, radius = radius, style = Stroke(width = 2.dp.toPx()))
            if (checkProgress > 0f) {
                val p1 = Offset(this.size.width * 0.28f, this.size.height * 0.52f)
                val p2 = Offset(this.size.width * 0.44f, this.size.height * 0.68f)
                val p3 = Offset(this.size.width * 0.74f, this.size.height * 0.34f)
                val firstSeg = (checkProgress * 2f).coerceIn(0f, 1f)
                val secondSeg = ((checkProgress - 0.5f) * 2f).coerceIn(0f, 1f)
                drawLine(Color.White, p1, Offset(p1.x + (p2.x - p1.x) * firstSeg, p1.y + (p2.y - p1.y) * firstSeg), 2.4.dp.toPx(), StrokeCap.Round)
                if (secondSeg > 0f) drawLine(Color.White, p2, Offset(p2.x + (p3.x - p2.x) * secondSeg, p2.y + (p3.y - p2.y) * secondSeg), 2.4.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

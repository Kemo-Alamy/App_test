package com.tasks3d.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

@Composable
fun Glass3DCard(
    darkTheme: Boolean,
    isHighlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_3d_scale"
    )

    val tiltX by animateFloatAsState(
        targetValue = if (isPressed) 6f else 1.5f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_3d_tilt_x"
    )

    val shape = RoundedCornerShape(22.dp)

    val surfaceBrush = if (darkTheme) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1F2B52).copy(alpha = 0.92f),
                Color(0xFF121A34).copy(alpha = 0.84f),
                Color(0xFF0B1022).copy(alpha = 0.94f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.98f),
                Color(0xFFF3F7FF).copy(alpha = 0.92f),
                Color(0xFFE4ECFA).copy(alpha = 0.94f)
            )
        )
    }

    val borderBrush = if (isHighlighted) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF38BDF8).copy(alpha = 0.9f),
                Color(0xFFA855F7).copy(alpha = 0.7f)
            )
        )
    } else if (darkTheme) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White,
                Color(0xFF94A3B8).copy(alpha = 0.45f)
            )
        )
    }

    val bevelColor = if (darkTheme) {
        if (isHighlighted) Color(0xFF38BDF8).copy(alpha = 0.35f) else Color(0xFF040712)
    } else {
        if (isHighlighted) Color(0xFF2563EB).copy(alpha = 0.25f) else Color(0xFFCBD5E1)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationX = tiltX
                cameraDistance = 12f * density
            }
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 5.dp)
                .shadow(
                    elevation = if (darkTheme) 18.dp else 12.dp,
                    shape = shape,
                    ambientColor = if (darkTheme) Color(0xFF38BDF8) else Color(0xFF2563EB),
                    spotColor = if (darkTheme) Color(0xFFA855F7) else Color(0xFF7C3AED)
                )
                .background(bevelColor, shape)
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 5.dp)
                .pointerInput(onClick) {
                    detectTapGestures(
                        onPress = {
                            isPressed = true
                            tryAwaitRelease()
                            isPressed = false
                        },
                        onTap = { onClick() }
                    )
                },
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.2.dp, borderBrush)
        ) {
            Column(modifier = Modifier.background(surfaceBrush)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (darkTheme) 0.42f else 0.85f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Box(content = content)
            }
        }
    }
}

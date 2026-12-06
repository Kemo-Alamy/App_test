package com.tasks3d.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.tasks3d.app.ui.theme.CafeBgLight
import com.tasks3d.app.ui.theme.CharcoalBgDark

@Composable
fun Motion3DBackground(
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val bgBrush = if (darkTheme) {
        Brush.verticalGradient(
            colors = listOf(
                CharcoalBgDark,
                Color(0xFF17191E),
                CharcoalBgDark
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                CafeBgLight,
                Color(0xFFFDFBF7),
                Color(0xFFEFE6DA)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    )
}

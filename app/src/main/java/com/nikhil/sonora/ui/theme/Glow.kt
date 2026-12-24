package com.nikhil.sonora.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * A soft glow behind an element: a circle of light that fades out towards its edge.
 * It is drawn outside the element's own size, so give it room (and do not clip the parent).
 */
fun Modifier.glow(color: Color, radius: Dp, alpha: Float = 0.45f): Modifier =
    drawBehind {
        val glowRadius = radius.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                center = center,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = center,
        )
    }

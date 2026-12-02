package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Custom geometric DAYORA brand badge + wordmark drawn using Material Theme tokens.
 */
@Composable
fun DayoraLogo(
    modifier: Modifier = Modifier,
    badgeSize: Dp = 32.dp,
    showWordmark: Boolean = true
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Row(
        modifier = modifier.semantics { contentDescription = "DAYORA logo" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(modifier = Modifier.size(badgeSize)) {
            val w = size.width
            val h = size.height
            val corner = w * 0.28f

            // Soft layered offset back-card in lavender secondary
            drawRoundRect(
                color = secondary.copy(alpha = 0.26f),
                topLeft = Offset(w * 0.14f, h * 0.04f),
                size = Size(w * 0.82f, h * 0.82f),
                cornerRadius = CornerRadius(corner, corner)
            )

            // Main rounded calendar badge
            drawRoundRect(
                color = primary,
                topLeft = Offset(w * 0.04f, h * 0.14f),
                size = Size(w * 0.82f, h * 0.82f),
                cornerRadius = CornerRadius(corner, corner)
            )

            // Minimal crisp checkmark inside badge
            val path = Path().apply {
                moveTo(w * 0.27f, h * 0.56f)
                lineTo(w * 0.41f, h * 0.70f)
                lineTo(w * 0.65f, h * 0.43f)
            }
            drawPath(
                path = path,
                color = onPrimary,
                style = Stroke(
                    width = w * 0.095f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        if (showWordmark) {
            Text(
                text = "DAYORA",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

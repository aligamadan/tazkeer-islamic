package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PrayerName
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.IslamicGoldBright
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PrayerCountdownRing(
    nextPrayer: PrayerName,
    remainingHours: Long,
    remainingMinutes: Long,
    remainingSeconds: Long,
    progressFraction: Float, // 0.0 to 1.0
    modifier: Modifier = Modifier,
    size: Dp = 196.dp,
    onDarkHero: Boolean = true
) {
    val activeStart = if (onDarkHero) IslamicGoldBright else MaterialTheme.colorScheme.primary
    val activeEnd = if (onDarkHero) Color(0xFFFFE7A6) else MaterialTheme.colorScheme.secondary
    val trackColor = if (onDarkHero) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    val innerRimColor = if (onDarkHero) IslamicGoldBright.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outline

    val labelColor = if (onDarkHero) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val prayerTitleColor = if (onDarkHero) IslamicGoldBright else MaterialTheme.colorScheme.primary
    val timeColor = if (onDarkHero) Color.White else MaterialTheme.colorScheme.onBackground
    val subColor = if (onDarkHero) Color(0xFFA7E8D6) else MaterialTheme.colorScheme.secondary

    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0.02f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "prayer_progress"
    )

    Box(
        modifier = modifier
            .size(size)
            .testTag("prayer_countdown_ring"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 10.dp.toPx()
            val inset = strokeWidth / 2f + 4.dp.toPx()
            val diameter = this.size.minDimension - inset * 2f
            val topLeft = Offset(inset, inset)
            val arcSize = Size(diameter, diameter)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = diameter / 2f

            // Subtle inner ornamental ring
            drawCircle(
                color = innerRimColor,
                radius = radius - 11.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Background Track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Luminous Active Progress Arc
            val sweep = 360f * animatedProgress
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(activeStart, activeEnd, activeStart)
                ),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Luminous tip dot at the end of the progress arc
            val angleRad = Math.toRadians((-90f + sweep).toDouble())
            val tipX = center.x + (radius * cos(angleRad)).toFloat()
            val tipY = center.y + (radius * sin(angleRad)).toFloat()
            drawCircle(
                color = activeEnd.copy(alpha = 0.35f),
                radius = 9.dp.toPx(),
                center = Offset(tipX, tipY)
            )
            drawCircle(
                color = Color.White,
                radius = 4.dp.toPx(),
                center = Offset(tipX, tipY)
            )
        }

        // Inner Content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "الصلاة القادمة",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor
            )

            Text(
                text = nextPrayer.arabicName,
                fontFamily = AmiriFontFamily,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = prayerTitleColor
            )

            Spacer(modifier = Modifier.height(2.dp))

            val timeFormatted = String.format(
                "%02d:%02d:%02d",
                remainingHours,
                remainingMinutes,
                remainingSeconds
            )
            Text(
                text = timeFormatted,
                fontFamily = CairoFontFamily,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = timeColor
            )

            Text(
                text = "متبقٍ للأذان",
                style = MaterialTheme.typography.labelSmall,
                color = subColor
            )
        }
    }
}

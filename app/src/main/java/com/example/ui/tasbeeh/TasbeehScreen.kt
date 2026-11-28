package com.example.ui.tasbeeh

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppPreferences
import com.example.ui.components.BotanicalDivider
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasbeehScreen(
    appPreferences: AppPreferences,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentCount by remember { mutableStateOf(appPreferences.tasbeehCurrentCount) }
    var totalCount by remember { mutableStateOf(appPreferences.tasbeehTotalCount) }
    var selectedTarget by remember { mutableStateOf(appPreferences.tasbeehTarget) }
    var selectedDhikr by remember { mutableStateOf(appPreferences.tasbeehSelectedDhikr) }
    var showResetDialog by remember { mutableStateOf(false) }

    val presets = remember {
        listOf(
            "سُبْحَانَ اللَّهِ",
            "الْحَمْدُ لِلَّهِ",
            "اللَّهُ أَكْبَرُ",
            "لَا إِلَهَ إِلَّا اللَّهُ",
            "أَسْتَغْفِرُ اللَّهَ",
            "اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ ﷺ",
            "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
            "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ"
        )
    }

    fun triggerHaptic(isTarget: Boolean) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (isTarget) {
                    vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 90, 70, 140), -1))
                } else {
                    vibrator?.vibrate(VibrationEffect.createOneShot(28, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(if (isTarget) 180 else 28)
            }
        } catch (_: Exception) {}
    }

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeArcColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "السبحة الإلكترونية الذكية",
                    fontFamily = CairoFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            },
            actions = {
                IconButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tasbeeh_reset_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "إعادة ضبط العداد")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(presets) { preset ->
                    val isSelected = preset == selectedDhikr
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedDhikr = preset
                            currentCount = 0
                            appPreferences.tasbeehSelectedDhikr = preset
                            appPreferences.tasbeehCurrentCount = 0
                        },
                        label = {
                            Text(
                                text = preset,
                                fontFamily = CairoFontFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = selectedDhikr,
                        fontFamily = AmiriFontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "المستهدف: $selectedTarget تسبيحة • إجمالي التسبيحات: $totalCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val progress = (currentCount.toFloat() / selectedTarget.toFloat()).coerceIn(0f, 1f)
            val animatedProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = spring(stiffness = 300f),
                label = "tasbeeh_progress"
            )

            Box(
                modifier = Modifier
                    .size(236.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable {
                        val next = currentCount + 1
                        totalCount++
                        appPreferences.tasbeehTotalCount = totalCount
                        if (next >= selectedTarget) {
                            triggerHaptic(isTarget = true)
                            currentCount = 0
                            appPreferences.tasbeehCurrentCount = 0
                        } else {
                            triggerHaptic(isTarget = false)
                            currentCount = next
                            appPreferences.tasbeehCurrentCount = next
                        }
                    }
                    .testTag("tasbeeh_tap_button"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    val strokeW = 10.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = activeArcColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$currentCount",
                        fontFamily = CairoFontFamily,
                        fontSize = 54.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "انقر للتسبيح",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(33, 99, 100).forEach { target ->
                    val isTargetSelected = selectedTarget == target
                    Button(
                        onClick = {
                            selectedTarget = target
                            currentCount = 0
                            appPreferences.tasbeehTarget = target
                            appPreferences.tasbeehCurrentCount = 0
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTargetSelected) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "$target",
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (isTargetSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            BotanicalDivider()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("تصفير العداد", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
            text = { Text("اختر ما تود إعادة ضبطه في السبحة:") },
            confirmButton = {
                Button(
                    onClick = {
                        currentCount = 0
                        appPreferences.tasbeehCurrentCount = 0
                        showResetDialog = false
                    }
                ) { Text("تصفير الجولة الحالية") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            currentCount = 0
                            totalCount = 0
                            appPreferences.tasbeehCurrentCount = 0
                            appPreferences.tasbeehTotalCount = 0
                            showResetDialog = false
                        }
                    ) { Text("تصفير الكل") }
                    TextButton(onClick = { showResetDialog = false }) { Text("إلغاء") }
                }
            }
        )
    }
}

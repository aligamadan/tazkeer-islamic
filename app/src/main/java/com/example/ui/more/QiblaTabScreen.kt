package com.example.ui.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppPreferences
import com.example.ui.theme.CairoFontFamily

/**
 * Tab 4 ("القبلة") in the 4-tab bottom navigation matching the mockup:
 * Shows the live Qibla Compass immediately, plus a sleek top quick-bar to open
 * Names of Allah, Hijri Calendar, Tasbeeh, AI Recitation, or Settings so no tool is ever hidden.
 */
@Composable
fun QiblaTabScreen(
    appPreferences: AppPreferences,
    onOpenSettings: () -> Unit,
    onOpenTasbeeh: () -> Unit,
    onOpenRecitation: () -> Unit,
    onSubToolVisibilityChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTool by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeSubTool) {
        onSubToolVisibilityChanged(activeSubTool != null)
    }

    DisposableEffect(Unit) {
        onDispose { onSubToolVisibilityChanged(false) }
    }

    when (activeSubTool) {
        "NAMES" -> NamesOfAllahView(onBack = { activeSubTool = null })
        "CALENDAR" -> IslamicCalendarView(
            hijriAdjustment = appPreferences.hijriAdjustment,
            onBack = { activeSubTool = null }
        )
        else -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Quick Islamic Tools strip at top of Qibla tab
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        QuickToolChip(
                            label = "تسميع القرآن",
                            icon = Icons.Default.Mic,
                            tag = "qibla_tab_recitation_chip",
                            onClick = onOpenRecitation
                        )
                    }
                    item {
                        QuickToolChip(
                            label = "المسبحة",
                            icon = Icons.Default.TouchApp,
                            tag = "qibla_tab_tasbeeh_chip",
                            onClick = onOpenTasbeeh
                        )
                    }
                    item {
                        QuickToolChip(
                            label = "أسماء الله الحسنى",
                            icon = Icons.Default.AutoAwesome,
                            tag = "qibla_tab_names_chip",
                            onClick = { activeSubTool = "NAMES" }
                        )
                    }
                    item {
                        QuickToolChip(
                            label = "التقويم الهجري",
                            icon = Icons.Default.Event,
                            tag = "qibla_tab_calendar_chip",
                            onClick = { activeSubTool = "CALENDAR" }
                        )
                    }
                    item {
                        QuickToolChip(
                            label = "الإعدادات",
                            icon = Icons.Default.Settings,
                            tag = "qibla_tab_settings_chip",
                            onClick = onOpenSettings
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    QiblaCompassView(
                        cityName = appPreferences.selectedCityName,
                        userLat = appPreferences.customLatitude,
                        userLng = appPreferences.customLongitude,
                        onBack = {},
                        showBackButton = false
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickToolChip(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

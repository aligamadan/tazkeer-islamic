package com.example.ui.home

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.adhkar.DhikrCategory
import com.example.data.audio.AdhanAudioManager
import com.example.data.local.AppPreferences
import com.example.data.model.NotificationMode
import com.example.data.model.PrayerName
import com.example.data.notification.PrayerAlarmScheduler
import com.example.data.notification.PrayerNotificationManager
import com.example.data.quran.QuranAudioPlayer
import com.example.data.quran.QuranData
import com.example.data.quran.QuranReciter
import com.example.data.sync.RemoteContentSyncManager
import com.example.ui.adhan.AdhanAlertActivity
import com.example.ui.components.FloralWreathLogo
import com.example.ui.components.YouTubeChannelBannerCard
import com.example.ui.prayer.DidYouPrayDialog
import com.example.ui.prayer.PostPrayerDhikrSheet
import com.example.ui.theme.*
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    appPreferences: AppPreferences,
    audioManager: AdhanAudioManager,
    onOpenSettings: () -> Unit,
    onOpenQuranTab: () -> Unit,
    onOpenAdhkarCategory: (DhikrCategory) -> Unit,
    onOpenQiblaTab: () -> Unit,
    onOpenTasbeeh: () -> Unit,
    onOpenRecitation: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by RemoteContentSyncManager.state.collectAsStateWithLifecycle()
    val isAudioPlaying by audioManager.isPlaying.collectAsStateWithLifecycle()

    val ayahPlayer = remember {
        QuranAudioPlayer(context, QuranReciter.fromId(appPreferences.quranReciterId))
    }
    val ayahPlaybackState by ayahPlayer.state.collectAsStateWithLifecycle()

    var manualPrayerForDialog by remember { mutableStateOf<PrayerName?>(null) }
    var showPostPrayerDhikr by remember { mutableStateOf(false) }
    var dismissedAnnouncementId by remember { mutableStateOf(appPreferences.dismissedAnnouncementId) }

    LaunchedEffect(Unit) {
        viewModel.refreshDynamicCounters()
    }

    DisposableEffect(Unit) {
        onDispose { ayahPlayer.stop() }
    }

    LaunchedEffect(ayahPlaybackState.errorMessage) {
        ayahPlaybackState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            ayahPlayer.clearError()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            PrayerAlarmScheduler.scheduleAllPrayers(context, appPreferences)
            PrayerNotificationManager.showPrayerNotification(
                context = context,
                prayer = uiState.nextPrayer,
                cityName = uiState.cityName,
                mode = NotificationMode.ADHAN
            )
            Toast.makeText(context, "تم تفعيل إشعارات مواقيت الصلاة والأذان بنجاح", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "يرجى السماح بالإشعارات لتصلك تنبيهات الصلاة", Toast.LENGTH_LONG).show()
        }
    }

    val activeDialogPrayer = uiState.promptPrayer ?: manualPrayerForDialog
    val isEveningTime = LocalTime.now().hour >= 14
    val formatArabic12h: (LocalTime) -> String = remember {
        { time ->
            time.format(DateTimeFormatter.ofPattern("hh:mm a"))
                .replace("AM", "ص")
                .replace("PM", "م")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Custom Clean Header matching mockup: Logo + Name | Hijri Gold Pill | Bell + Emerald Settings Circle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                FloralWreathLogo(size = 42.dp, showSubtitle = false, circular = false)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "تذكير",
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        lineHeight = 25.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = uiState.greeting,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Warm Champagne Hijri Date Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))
            ) {
                Text(
                    text = uiState.hijriDateText,
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Bell icon (triggers prayer notification test)
            IconButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !PrayerNotificationManager.hasNotificationPermission(context)
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val shown = PrayerNotificationManager.showPrayerNotification(
                            context = context,
                            prayer = uiState.nextPrayer,
                            cityName = uiState.cityName,
                            mode = NotificationMode.ADHAN
                        )
                        if (shown) {
                            Toast.makeText(
                                context,
                                "تم إرسال إشعار صلاة ${uiState.nextPrayer.arabicName} بنجاح ✓",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                modifier = Modifier
                    .size(40.dp)
                    .testTag("test_prayer_notification_button")
            ) {
                Icon(
                    Icons.Default.NotificationsNone,
                    contentDescription = "تجربة إشعار الصلاة",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            // Deep Emerald Circular Settings Button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { onOpenSettings() }
                    .testTag("settings_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "الإعدادات",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
        ) {
            // Optional Play-Compliant App Update Banner
            syncState.availableUpdate?.let { updateInfo ->
                item(key = "app_update_banner") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_update_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "تحديث جديد متاح (${updateInfo.latestVersionName})",
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    if (updateInfo.releaseNotes.isNotBlank()) {
                                        Text(text = updateInfo.releaseNotes, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateInfo.updateUrl))
                                            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {}
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("تحديث", fontFamily = CairoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Optional Live Synced Announcement Card
            syncState.announcement?.takeIf { it.id != dismissedAnnouncementId }?.let { ann ->
                item(key = "live_announcement_${ann.id}") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_announcement_card")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = ann.title, fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                IconButton(
                                    onClick = {
                                        dismissedAnnouncementId = ann.id
                                        appPreferences.dismissedAnnouncementId = ann.id
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "إغلاق", modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(text = ann.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // 1. Deep Forest Emerald Prayer Hero Card with 6-Prayer Golden Timeline Strip
            item(key = "emerald_hero_card") {
                EmeraldPrayerHeroCard(
                    uiState = uiState,
                    isAdhanPlaying = isAudioPlaying,
                    onCityClick = onOpenSettings,
                    onAdhanPillClick = {
                        if (isAudioPlaying) {
                            audioManager.stopAdhan()
                        } else {
                            val targetPrayer = if (uiState.nextPrayer.isFard) uiState.nextPrayer else PrayerName.DHUHR
                            val intent = AdhanAlertActivity.createIntent(
                                context = context,
                                prayer = targetPrayer,
                                cityName = uiState.cityName,
                                prayerTimeText = formatArabic12h(uiState.nextPrayerTime),
                                autoPlayAdhan = true
                            )
                            context.startActivity(intent)
                        }
                    },
                    onPrayerColumnClick = { clickedPrayer ->
                        if (clickedPrayer.isFard) {
                            manualPrayerForDialog = clickedPrayer
                        }
                    }
                )
            }

            // 2. Quick Access Section ("الوصول السريع" — 2x2 Grid matching mockup)
            item(key = "quick_access_section") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الوصول السريع",
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "٤ أبواب مباركة",
                            fontFamily = CairoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickAccessTileCard(
                            title = "ختمة القرآن",
                            subtitle = "سورة ${uiState.lastReadSurahName}",
                            badgeText = "ورد اليوم",
                            badgeIsGold = true,
                            icon = Icons.Default.MenuBook,
                            testTagName = "quick_quran_card",
                            onClick = onOpenQuranTab,
                            modifier = Modifier.weight(1f)
                        )
                        QuickAccessTileCard(
                            title = if (isEveningTime) "أذكار المساء" else "أذكار الصباح",
                            subtitle = "قراءة الآن وحصّن نفسك",
                            badgeText = "حان وقتها",
                            badgeIsGold = false,
                            icon = if (isEveningTime) Icons.Default.NightsStay else Icons.Default.WbSunny,
                            testTagName = "quick_adhkar_card",
                            onClick = {
                                onOpenAdhkarCategory(
                                    if (isEveningTime) DhikrCategory.EVENING else DhikrCategory.MORNING
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickAccessTileCard(
                            title = "المسبحة",
                            subtitle = "الاستغفار والتسبيح",
                            badgeText = if (uiState.tasbeehTotalCount > 0) "${uiState.tasbeehTotalCount} مرة" else "١٠٠ مرة",
                            badgeIsGold = false,
                            icon = Icons.Default.TouchApp,
                            testTagName = "quick_tasbeeh_card",
                            onClick = onOpenTasbeeh,
                            modifier = Modifier.weight(1f)
                        )
                        QuickAccessTileCard(
                            title = "القبلة",
                            subtitle = "تحديد الاتجاه بدقة",
                            badgeText = "${uiState.qiblaBearingDegrees}°",
                            badgeIsGold = false,
                            icon = Icons.Default.Explore,
                            testTagName = "quick_qibla_card",
                            onClick = onOpenQiblaTab,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Featured AI Voice Quran Recitation & Mistake Checker Banner
            item(key = "ai_recitation_featured_card") {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { onOpenRecitation(uiState.lastReadSurahNumber) }
                        .testTag("home_ai_recitation_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(IslamicEmerald, IslamicEmeraldDeepest)
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(IslamicGoldBright),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Mic,
                                        contentDescription = "تسميع القرآن بالصوت",
                                        tint = IslamicEmeraldDeepest,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = IslamicGoldBright.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "ميزة ذكية جديدة ✨",
                                            fontFamily = CairoFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IslamicGoldBright,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "تسميع القرآن وكشف الأخطاء بالصوت",
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "اتلُ بصوتك ويظهر الصواب بالأخضر والخطأ بالأحمر فوراً",
                                        fontFamily = CairoFontFamily,
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }
                            Icon(
                                Icons.Default.ChevronLeft,
                                contentDescription = null,
                                tint = IslamicGoldBright
                            )
                        }
                    }
                }
            }

            // 4. Verse of the Day & Reflection Card ("آية اليوم وتدبر")
            item(key = "verse_of_the_day") {
                VerseOfTheDayCard(
                    dailyAyah = uiState.dailyAyah,
                    playbackState = ayahPlaybackState,
                    onListenClick = {
                        val isPlayingThis = ayahPlaybackState.surahNumber == uiState.dailyAyah.surahNumber &&
                            ayahPlaybackState.ayahInSurah == uiState.dailyAyah.ayahNumber &&
                            (ayahPlaybackState.isPlaying || ayahPlaybackState.isLoading)
                        if (isPlayingThis) {
                            ayahPlayer.stop()
                        } else {
                            audioManager.stopAdhan()
                            val surahAyahs = QuranData.SURAHS.find { it.number == uiState.dailyAyah.surahNumber }?.ayahsCount
                                ?: uiState.dailyAyah.ayahNumber
                            ayahPlayer.playAyah(
                                surahNumber = uiState.dailyAyah.surahNumber,
                                ayahInSurah = uiState.dailyAyah.ayahNumber,
                                totalAyahsInSurah = surahAyahs,
                                continuousPlay = false
                            )
                        }
                    },
                    onBookmarkClick = {
                        val surah = QuranData.SURAHS.find { it.number == uiState.dailyAyah.surahNumber }
                        if (surah != null) {
                            appPreferences.lastReadSurahNumber = surah.number
                            appPreferences.lastReadSurahName = surah.nameArabic
                            viewModel.refreshDynamicCounters()
                            Toast.makeText(context, "تم حفظ سورة ${surah.nameArabic} في علامتك المرجعية ✓", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onShareClick = {
                        val shareText = "﴿ ${uiState.dailyAyah.text} ﴾\n[${uiState.dailyAyah.reference}]\n\nإشراقة التدبر: ${uiState.dailyAyah.reflection}\n— تطبيق تذكير"
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "مشاركة آية اليوم"))
                    }
                )
            }

            // 5. Daily Adhkar & Completion Ring Card ("الأذكار اليومية ومعدل الإنجاز")
            item(key = "daily_adhkar_progress") {
                DailyAdhkarProgressCard(
                    uiState = uiState,
                    onOpenCategory = onOpenAdhkarCategory
                )
            }

            // 6. Daily Noble Hadith Card ("الحديث النبوي الشريف")
            item(key = "daily_hadith") {
                DailyNobleHadithCard(
                    hadith = uiState.dailyHadith,
                    onCopyClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clipText = "« ${uiState.dailyHadith.arabicText} »\nالراوي: ${uiState.dailyHadith.narrator} — ${uiState.dailyHadith.source}"
                        clipboard?.setPrimaryClip(ClipData.newPlainText("hadith", clipText))
                        Toast.makeText(context, "تم نسخ الحديث الشريف ✓", Toast.LENGTH_SHORT).show()
                    },
                    onOpenHadithLibrary = {
                        onOpenAdhkarCategory(DhikrCategory.NAWAWI_HADITH)
                    }
                )
            }

            // 7. Official YouTube Channel Card
            item(key = "youtube_channel_card") {
                YouTubeChannelBannerCard()
            }
        }
    }

    if (activeDialogPrayer != null) {
        DidYouPrayDialog(
            prayer = activeDialogPrayer,
            userName = uiState.userName,
            onDismiss = {
                viewModel.dismissPrompt()
                manualPrayerForDialog = null
            },
            onAnswerSelected = { status ->
                viewModel.recordPrayerStatus(activeDialogPrayer, status)
            },
            onOpenPostPrayerDhikr = {
                showPostPrayerDhikr = true
            }
        )
    }

    if (showPostPrayerDhikr) {
        PostPrayerDhikrSheet(onDismiss = { showPostPrayerDhikr = false })
    }
}

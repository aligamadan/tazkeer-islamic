package com.example.ui.adhan

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.data.audio.AdhanAudioManager
import com.example.data.local.AppPreferences
import com.example.data.model.PrayerName
import com.example.data.model.PrayerStatus
import com.example.data.notification.PrayerNotificationManager
import com.example.ui.components.BotanicalDivider
import com.example.ui.components.FloralWreathLogo
import com.example.ui.components.IslamicGeometricPatternCanvas
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.IslamicEmeraldDark
import com.example.ui.theme.IslamicEmeraldDeepest
import com.example.ui.theme.IslamicGoldBright
import com.example.ui.theme.TazkeerTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AdhanAlertActivity : ComponentActivity() {

    private lateinit var appPreferences: AppPreferences
    private lateinit var audioManager: AdhanAudioManager
    private var notificationId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Wake screen and display directly over the lock screen (like Ana Muslim)
        configureLockScreenDisplay()

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )

        appPreferences = AppPreferences(applicationContext)
        audioManager = AdhanAudioManager.getInstance(applicationContext)

        val prayerNameStr = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: PrayerName.DHUHR.name
        val prayer = PrayerName.entries.find { it.name == prayerNameStr } ?: PrayerName.DHUHR
        val cityName = intent.getStringExtra(EXTRA_CITY_NAME) ?: appPreferences.selectedCityName
        val prayerTimeText = intent.getStringExtra(EXTRA_PRAYER_TIME)
            ?: LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a"))
                .replace("AM", "ص")
                .replace("PM", "م")
        val autoPlay = intent.getBooleanExtra(EXTRA_AUTO_PLAY_ADHAN, true)
        notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, prayer.ordinal + 100)

        if (autoPlay && !audioManager.isPlaying.value) {
            audioManager.playAdhan(appPreferences.adhanMuezzin)
        }

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                TazkeerTheme(darkTheme = true) {
                    AdhanFullScreenContent(
                        prayer = prayer,
                        cityName = cityName,
                        prayerTimeText = prayerTimeText,
                        muezzinName = appPreferences.adhanMuezzin.nameArabic,
                        audioManager = audioManager,
                        onStopAndDismiss = {
                            stopAndClose()
                        },
                        onMarkPrayed = {
                            if (prayer.isFard) {
                                appPreferences.recordPrayerStatus(LocalDate.now(), prayer, PrayerStatus.ON_TIME)
                            }
                            stopAndClose()
                        },
                        onOpenApp = {
                            audioManager.stopAdhan()
                            if (notificationId != -1) {
                                PrayerNotificationManager.cancelNotification(this, notificationId)
                            }
                            dismissKeyguardAndOpenApp(prayer)
                        }
                    )
                }
            }
        }
    }

    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun dismissKeyguardAndOpenApp(prayer: PrayerName) {
        val launchMain = {
            val mainIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("OPEN_PRAYER", prayer.name)
            }
            startActivity(mainIntent)
            finish()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            if (km != null && km.isKeyguardLocked) {
                km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        launchMain()
                    }
                    override fun onDismissCancelled() {
                        finish()
                    }
                    override fun onDismissError() {
                        launchMain()
                    }
                })
                return
            }
        }
        launchMain()
    }

    private fun stopAndClose() {
        audioManager.stopAdhan()
        if (notificationId != -1) {
            PrayerNotificationManager.cancelNotification(this, notificationId)
        }
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            audioManager.stopAdhan()
        }
    }

    companion object {
        const val EXTRA_PRAYER_NAME = "extra_adhan_prayer_name"
        const val EXTRA_CITY_NAME = "extra_adhan_city_name"
        const val EXTRA_PRAYER_TIME = "extra_adhan_prayer_time"
        const val EXTRA_NOTIFICATION_ID = "extra_adhan_notification_id"
        const val EXTRA_AUTO_PLAY_ADHAN = "extra_adhan_auto_play"

        fun createIntent(
            context: Context,
            prayer: PrayerName,
            cityName: String,
            prayerTimeText: String? = null,
            notificationId: Int = prayer.ordinal + 100,
            autoPlayAdhan: Boolean = true
        ): Intent {
            return Intent(context, AdhanAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_PRAYER_NAME, prayer.name)
                putExtra(EXTRA_CITY_NAME, cityName)
                if (prayerTimeText != null) putExtra(EXTRA_PRAYER_TIME, prayerTimeText)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_AUTO_PLAY_ADHAN, autoPlayAdhan)
            }
        }
    }
}

@Composable
private fun AdhanFullScreenContent(
    prayer: PrayerName,
    cityName: String,
    prayerTimeText: String,
    muezzinName: String,
    audioManager: AdhanAudioManager,
    onStopAndDismiss: () -> Unit,
    onMarkPrayed: () -> Unit,
    onOpenApp: () -> Unit
) {
    val isPlaying by audioManager.isPlaying.collectAsStateWithLifecycle()
    var showAfterAdhanDua by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "adhan_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val skyGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF041C18),
            IslamicEmeraldDeepest,
            IslamicEmeraldDark,
            Color(0xFF06251F)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(skyGradient)
    ) {
        // Islamic geometric star pattern watermark
        IslamicGeometricPatternCanvas(
            modifier = Modifier.fillMaxSize(),
            patternColor = IslamicGoldBright.copy(alpha = 0.08f),
            tileSizeDp = 64.dp
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Branding & City Pill
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    FloralWreathLogo(size = 46.dp, showSubtitle = false, circular = true)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "تذكير",
                            fontFamily = AmiriFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "توقيت $cityName • $prayerTimeText",
                            fontFamily = CairoFontFamily,
                            fontSize = 12.sp,
                            color = IslamicGoldBright
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Center Luminous Medallion + Calligraphic Prayer Call
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    // Outer breathing aura
                    Box(
                        modifier = Modifier
                            .size(156.dp)
                            .scale(if (isPlaying) pulseScale else 1f)
                            .clip(CircleShape)
                            .background(IslamicGoldBright.copy(alpha = 0.12f))
                    )
                    // Middle golden ring
                    Box(
                        modifier = Modifier
                            .size(122.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0D5B4B).copy(alpha = 0.7f))
                            .border(2.dp, IslamicGoldBright.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val icon = when (prayer) {
                            PrayerName.FAJR, PrayerName.ISHA -> Icons.Default.NightsStay
                            else -> Icons.Default.WbSunny
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = IslamicGoldBright,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = IslamicGoldBright.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, IslamicGoldBright.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "اللَّهُ أَكْبَرُ • اللَّهُ أَكْبَرُ",
                        fontFamily = AmiriFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGoldBright,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "حان الآن موعد أذان",
                    fontFamily = CairoFontFamily,
                    fontSize = 18.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )

                Text(
                    text = "صلاة ${prayer.arabicName}",
                    fontFamily = AmiriFontFamily,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Prominent "Go to Prayer" Callout Banner
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = IslamicGoldBright.copy(alpha = 0.22f),
                    border = BorderStroke(1.5.dp, IslamicGoldBright),
                    modifier = Modifier.testTag("adhan_go_to_prayer_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "اذهب للصلاة الآن",
                            fontFamily = CairoFontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = IslamicGoldBright,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "قم وتوضأ وأقبل على ربك بخشوع وسكينة",
                            fontFamily = CairoFontFamily,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "«حَيَّ عَلَى الصَّلَاةِ، حَيَّ عَلَى الْفَلَاحِ»",
                    fontFamily = AmiriFontFamily,
                    fontSize = 20.sp,
                    color = IslamicGoldBright.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))
                BotanicalDivider(
                    lineColor = IslamicGoldBright.copy(alpha = 0.4f),
                    starColor = IslamicGoldBright
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = IslamicGoldBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isPlaying) "يُرفع الآن بصوت: $muezzinName" else "صوت المؤذن: $muezzinName",
                        fontFamily = CairoFontFamily,
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Expandable Dua after Adhan
                TextButton(
                    onClick = { showAfterAdhanDua = !showAfterAdhanDua },
                    modifier = Modifier.testTag("adhan_dua_toggle")
                ) {
                    Icon(
                        Icons.Default.MenuBook,
                        contentDescription = null,
                        tint = IslamicGoldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showAfterAdhanDua) "إخفاء دعاء بعد الأذان" else "اقرأ دعاء بعد الأذان",
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = IslamicGoldBright
                    )
                }

                AnimatedVisibility(visible = showAfterAdhanDua) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, IslamicGoldBright.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Text(
                            text = "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ، وَالصَّلَاةِ الْقَائِمَةِ، آتِ مُحَمَّدًا الْوَسِيلَةَ وَالْفَضِيلَةَ، وَابْعَثْهُ مَقَامًا مَحْمُودًا الَّذِي وَعَدْتَهُ.",
                            fontFamily = AmiriFontFamily,
                            fontSize = 18.sp,
                            lineHeight = 32.sp,
                            textAlign = TextAlign.Center,
                            color = Color.White,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Buttons (Large & Unmistakable on Lock Screen)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onStopAndDismiss,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IslamicGoldBright,
                        contentColor = Color(0xFF0A221C)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("adhan_stop_dismiss_button")
                ) {
                    Icon(Icons.Default.NotificationsOff, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "اذهب للصلاة الآن (إيقاف الأذان)",
                        fontFamily = CairoFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onMarkPrayed,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, IslamicGoldBright.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("adhan_mark_prayed_button")
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = IslamicGoldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "صليت الحمد لله",
                            fontFamily = CairoFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenApp,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("adhan_open_app_button")
                    ) {
                        Text(
                            text = "فتح التطبيق",
                            fontFamily = CairoFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

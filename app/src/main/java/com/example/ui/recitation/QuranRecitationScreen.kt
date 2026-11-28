package com.example.ui.recitation

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.RecitationAnalysisResult
import com.example.data.ai.RecitationWordFeedback
import com.example.data.ai.WordRecitationStatus
import com.example.data.local.AppPreferences
import com.example.data.quran.QuranAudioPlayer
import com.example.data.quran.QuranData
import com.example.data.quran.QuranReciter
import com.example.data.quran.SurahInfo
import com.example.ui.components.BotanicalDivider
import com.example.ui.theme.*

private val POPULAR_MEMORIZATION_SURAH_NUMS = listOf(1, 112, 113, 114, 108, 103, 110, 97, 67, 36)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuranRecitationScreen(
    appPreferences: AppPreferences,
    initialSurahNumber: Int = 1,
    initialStartAyah: Int = 1,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = appPreferences.isDarkMode || isSystemInDarkTheme()

    val viewModel = remember(initialSurahNumber, initialStartAyah) {
        QuranRecitationViewModel(context, initialSurahNumber, initialStartAyah)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val audioPlayer = remember {
        QuranAudioPlayer(context, QuranReciter.fromId(appPreferences.quranReciterId))
    }
    val playbackState by audioPlayer.state.collectAsStateWithLifecycle()

    var showSurahPickerDialog by remember { mutableStateOf(false) }
    var showRangeDialog by remember { mutableStateOf(false) }
    var selectedErrorWord by remember { mutableStateOf<RecitationWordFeedback?>(null) }

    // Tarteel signature Mistake Vibration when AI detects any mistake
    LaunchedEffect(uiState.stage) {
        val resultStage = uiState.stage as? RecitationStage.Result
        if (resultStage != null && resultStage.analysis.mistakesCount > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    BackHandler {
        viewModel.cancelRecording()
        audioPlayer.stop()
        onBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.cancelRecording()
            audioPlayer.stop()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            audioPlayer.stop()
            selectedErrorWord = null
            viewModel.startRecording()
        } else {
            Toast.makeText(
                context,
                "يرجى السماح بإذن الميكروفون لتتمكن من التسميع بأسلوب ترتيل",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun requestMicAndStart() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            audioPlayer.stop()
            selectedErrorWord = null
            viewModel.startRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val mushafPaperBg = if (isDark) Color(0xFF0E1F1A) else Color(0xFFFCF8EE)
    val mushafBorderGold = if (isDark) IslamicGoldBright.copy(alpha = 0.45f) else Color(0xFFC8A45D)
    val mushafInkColor = if (isDark) Color(0xFFF3EFE2) else Color(0xFF1A2421)
    val hiddenPillColor = if (isDark) Color(0xFF1B3A31) else Color(0xFFE7DFCB)

    val isReferencePlaying = playbackState.surahNumber == uiState.selectedSurah.number &&
        (playbackState.isPlaying || playbackState.isLoading)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clickable { showSurahPickerDialog = true }
                                .testTag("choose_recitation_surah_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "سورة ${uiState.selectedSurah.nameArabic}",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = "تغيير السورة",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clickable(enabled = uiState.surahAyahs.isNotEmpty()) { showRangeDialog = true }
                                .testTag("open_ayah_range_button")
                        ) {
                            Text(
                                text = uiState.ayahRangeLabel,
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.cancelRecording()
                            audioPlayer.stop()
                            onBack()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("recitation_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    // Signature Tarteel Hide/Show (Hifz) Eye Toggle right in Top Bar
                    IconButton(
                        onClick = { viewModel.toggleHideText() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_hide_ayah_switch")
                    ) {
                        Icon(
                            imageVector = if (uiState.hideTextWhileReciting) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (uiState.hideTextWhileReciting) "إظهار الآيات" else "إخفاء الآيات للحفظ",
                            tint = if (uiState.hideTextWhileReciting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            TarteelFloatingMicDock(
                stage = uiState.stage,
                hideModeEnabled = uiState.hideTextWhileReciting,
                isSurahReady = !uiState.isLoadingSurah && uiState.surahAyahs.isNotEmpty(),
                isReferencePlaying = isReferencePlaying,
                isReferenceLoading = playbackState.isLoading && playbackState.surahNumber == uiState.selectedSurah.number,
                onStartRecording = { requestMicAndStart() },
                onStopAndEvaluate = { viewModel.stopAndEvaluate() },
                onCancelRecording = { viewModel.cancelRecording() },
                onHintPeek = {
                    if (uiState.hideTextWhileReciting) {
                        viewModel.revealNextHintWord()
                    } else {
                        viewModel.toggleHideText()
                    }
                },
                onRetry = {
                    selectedErrorWord = null
                    viewModel.resetToIdle()
                },
                onNextRange = {
                    selectedErrorWord = null
                    audioPlayer.stop()
                    viewModel.moveToNextRange()
                },
                onToggleListen = {
                    if (isReferencePlaying) {
                        audioPlayer.stop()
                    } else {
                        audioPlayer.playAyah(
                            surahNumber = uiState.selectedSurah.number,
                            ayahInSurah = uiState.startAyahNumber,
                            totalAyahsInSurah = uiState.endAyahNumber,
                            continuousPlay = true
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp)
        ) {
            // Quick Surah Switcher Strip
            item(key = "quick_surahs_strip") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(POPULAR_MEMORIZATION_SURAH_NUMS) { num ->
                        val s = QuranData.SURAHS.find { it.number == num } ?: return@items
                        val selected = s.number == uiState.selectedSurah.number
                        FilterChip(
                            selected = selected,
                            onClick = {
                                audioPlayer.stop()
                                selectedErrorWord = null
                                viewModel.selectSurah(s)
                            },
                            label = {
                                Text(
                                    text = s.nameArabic,
                                    fontFamily = CairoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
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
            }

            // Tarteel Mode Status Banner
            item(key = "tarteel_mode_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (uiState.hideTextWhileReciting) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        },
                        modifier = Modifier.clickable { viewModel.toggleHideText() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (uiState.hideTextWhileReciting) Icons.Default.VisibilityOff else Icons.Default.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.hideTextWhileReciting) "وضع ترتيل للحفظ (إخفاء الكلمات)" else "وضع القراءة والمتابعة المباشرة",
                                fontFamily = CairoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (uiState.hideTextWhileReciting && uiState.revealedHintCount > 0 && uiState.stage !is RecitationStage.Result) {
                        TextButton(
                            onClick = { viewModel.resetHints() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "إعادة الإخفاء",
                                fontFamily = CairoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Authentic Tarteel Mushaf Page Card
            item(key = "tarteel_mushaf_page_card") {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = mushafPaperBg),
                    border = BorderStroke(1.6.dp, mushafBorderGold),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tarteel_mushaf_page")
                ) {
                    // Inner ornamental frame
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                            .border(
                                width = 0.8.dp,
                                color = mushafBorderGold.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Classic Mushaf Surah Title Cartouche
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDark) IslamicEmeraldDeepest else Color(0xFFF3EAD3),
                                border = BorderStroke(1.dp, mushafBorderGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = uiState.selectedSurah.revelationType,
                                        fontFamily = CairoFontFamily,
                                        fontSize = 11.sp,
                                        color = if (isDark) IslamicGoldBright else Color(0xFF7B5E26),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "سورة ${uiState.selectedSurah.nameArabic}",
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 23.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color.White else IslamicEmeraldDeepest
                                    )
                                    Text(
                                        text = uiState.ayahRangeLabel,
                                        fontFamily = CairoFontFamily,
                                        fontSize = 11.sp,
                                        color = if (isDark) IslamicGoldBright else Color(0xFF7B5E26),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Separated Bismillah when starting from Ayah 1 (for Surahs other than Al-Fatihah 1 & At-Tawbah 9)
                            if (uiState.startAyahNumber == 1 &&
                                uiState.selectedSurah.number != 1 &&
                                uiState.selectedSurah.number != 9
                            ) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) IslamicGoldBright else IslamicEmeraldDark,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                BotanicalDivider(
                                    lineColor = mushafBorderGold.copy(alpha = 0.5f),
                                    starColor = mushafBorderGold
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            when {
                                uiState.isLoadingSurah -> {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(28.dp)
                                    )
                                    Text(
                                        text = "جاري فتح صفحة المصحف...",
                                        fontFamily = CairoFontFamily,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                uiState.surahLoadError != null -> {
                                    Text(
                                        text = uiState.surahLoadError ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = RecitationWrongRed,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(onClick = { viewModel.selectSurah(uiState.selectedSurah, uiState.startAyahNumber) }) {
                                        Text("إعادة التحميل", fontFamily = CairoFontFamily)
                                    }
                                }

                                uiState.stage is RecitationStage.Result -> {
                                    val analysis = (uiState.stage as RecitationStage.Result).analysis
                                    TarteelResultMushafFlow(
                                        analysis = analysis,
                                        mushafInkColor = mushafInkColor,
                                        selectedWord = selectedErrorWord,
                                        onWordClicked = { selectedErrorWord = it }
                                    )
                                }

                                else -> {
                                    // Authentic Tarteel Mushaf Word Flow (Masked in Hide Mode, Crisp Uthmani in Show Mode)
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        uiState.mushafTokens.forEach { token ->
                                            if (token.isAyahEndMarker) {
                                                Text(
                                                    text = token.text,
                                                    fontFamily = AmiriFontFamily,
                                                    fontSize = 22.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDark) IslamicGoldBright else Color(0xFF8C6B2A),
                                                    modifier = Modifier.padding(horizontal = 2.dp)
                                                )
                                            } else {
                                                val isHidden = uiState.hideTextWhileReciting &&
                                                    token.globalWordIndex >= uiState.revealedHintCount
                                                val isHintRevealed = uiState.hideTextWhileReciting &&
                                                    token.globalWordIndex < uiState.revealedHintCount

                                                if (isHidden) {
                                                    // Tarteel soft masked word block — proportional width & tap to peek!
                                                    val estimatedWidth = (token.text.length.coerceIn(3, 9) * 8 + 16).dp
                                                    Box(
                                                        modifier = Modifier
                                                            .width(estimatedWidth)
                                                            .height(34.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(hiddenPillColor)
                                                            .border(
                                                                width = 0.8.dp,
                                                                color = mushafBorderGold.copy(alpha = 0.35f),
                                                                shape = RoundedCornerShape(10.dp)
                                                            )
                                                            .clickable {
                                                                viewModel.revealUpToWord(token.globalWordIndex)
                                                            }
                                                    )
                                                } else {
                                                    Text(
                                                        text = token.text,
                                                        fontFamily = AmiriFontFamily,
                                                        fontSize = 25.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isHintRevealed) {
                                                            if (isDark) IslamicGoldBright else IslamicEmeraldDark
                                                        } else {
                                                            mushafInkColor
                                                        },
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(
                                                                if (isHintRevealed) {
                                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                                } else {
                                                                    Color.Transparent
                                                                }
                                                            )
                                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text(
                                        text = when {
                                            uiState.stage is RecitationStage.Recording ->
                                                "جاري الاستماع لتلاوتك... اضغط على الزر الأحمر عند الانتهاء لكشف الكلمات والأخطاء"
                                            uiState.stage is RecitationStage.Analyzing ->
                                                "جاري مطابقة تلاوتك كلمة بكلمة بالذكاء الاصطناعي..."
                                            uiState.hideTextWhileReciting ->
                                                "اضغط الميكروفون وابدأ التسميع — أو اضغط على أي كلمة مخفية / زر «تلميح» لكشفها"
                                            else ->
                                                "اقرأ الآيات بصوت واضح واضغط الميكروفون للتحقق من سلامة تلاوتك"
                                        },
                                        fontFamily = CairoFontFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Error Stage Card (transparent error reporting)
            if (uiState.stage is RecitationStage.Error) {
                item(key = "recitation_error_card") {
                    val errMsg = (uiState.stage as RecitationStage.Error).message
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = RecitationWrongBg),
                        border = BorderStroke(1.dp, RecitationWrongRed.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = RecitationWrongRed
                            )
                            Text(
                                text = errMsg,
                                fontFamily = CairoFontFamily,
                                fontSize = 13.sp,
                                color = RecitationWrongRed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Mistakes & Corrections Breakdown Card (when Result stage is active)
            val resultStage = uiState.stage as? RecitationStage.Result
            if (resultStage != null) {
                val mistakes = resultStage.analysis.words.filter { it.status != WordRecitationStatus.CORRECT }
                item(key = "mistakes_breakdown_card") {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (mistakes.isEmpty()) RecitationCorrectGreen.copy(alpha = 0.45f)
                            else RecitationWrongRed.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recitation_feedback_summary_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (mistakes.isEmpty()) {
                                        "ما شاء الله! تلاوة متقنة بلا أخطاء"
                                    } else {
                                        "الأخطاء المكتشفة والتصحيح (${mistakes.size})"
                                    },
                                    fontFamily = CairoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (mistakes.isEmpty()) RecitationCorrectGreen else RecitationWrongRed
                                )
                                Icon(
                                    imageVector = if (mistakes.isEmpty()) Icons.Default.Verified else Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (mistakes.isEmpty()) RecitationCorrectGreen else RecitationWrongRed
                                )
                            }

                            Text(
                                text = resultStage.analysis.summaryArabic,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                lineHeight = 22.sp
                            )

                            if (resultStage.analysis.heardTranscript.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "ما تم سماعه من تلاوتك:",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = resultStage.analysis.heardTranscript,
                                            fontFamily = AmiriFontFamily,
                                            fontSize = 18.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            mistakes.forEach { err ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (err.status == WordRecitationStatus.MISSING) RecitationMissingBg else RecitationWrongBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (err.status == WordRecitationStatus.MISSING) RecitationMissingAmber.copy(alpha = 0.35f)
                                        else RecitationWrongRed.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "الصواب: ${err.expectedWord}",
                                                fontFamily = AmiriFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 20.sp,
                                                color = RecitationCorrectGreen
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (err.status == WordRecitationStatus.MISSING) RecitationMissingAmber else RecitationWrongRed
                                            ) {
                                                Text(
                                                    text = if (err.status == WordRecitationStatus.MISSING) "كلمة ناقصة" else "خطأ في التلاوة",
                                                    fontFamily = CairoFontFamily,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (err.spokenWord.isNotBlank()) {
                                            Text(
                                                text = "ما نطقتَ به: ${err.spokenWord}",
                                                fontFamily = CairoFontFamily,
                                                fontSize = 13.sp,
                                                color = RecitationWrongRed,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                        if (err.correctionNote.isNotBlank()) {
                                            Text(
                                                text = err.correctionNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSurahPickerDialog) {
        SurahPickerDialog(
            onSelect = { surah ->
                showSurahPickerDialog = false
                audioPlayer.stop()
                selectedErrorWord = null
                viewModel.selectSurah(surah)
            },
            onDismiss = { showSurahPickerDialog = false }
        )
    }

    if (showRangeDialog && uiState.surahAyahs.isNotEmpty()) {
        AyahRangePickerDialog(
            totalAyahs = uiState.surahAyahs.size,
            startAyah = uiState.startAyahNumber,
            endAyah = uiState.endAyahNumber,
            onApply = { newStart, newEnd ->
                showRangeDialog = false
                audioPlayer.stop()
                selectedErrorWord = null
                viewModel.setAyahRange(newStart, newEnd)
            },
            onDismiss = { showRangeDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarteelResultMushafFlow(
    analysis: RecitationAnalysisResult,
    mushafInkColor: Color,
    selectedWord: RecitationWordFeedback?,
    onWordClicked: (RecitationWordFeedback) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Accuracy & Color Legend Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (analysis.accuracyPercent >= 85) RecitationCorrectBg else RecitationWrongBg
            ) {
                Text(
                    text = "الإتقان: ${analysis.accuracyPercent}%",
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (analysis.accuracyPercent >= 85) RecitationCorrectGreen else RecitationWrongRed,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(color = RecitationCorrectGreen, label = "صحيح")
                LegendDot(color = RecitationWrongRed, label = "خطأ")
                LegendDot(color = RecitationMissingAmber, label = "ناقص")
            }
        }

        // Authentic Mushaf Inline Word Highlighting (Tarteel-style)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            analysis.words.forEach { word ->
                val bgColor = when (word.status) {
                    WordRecitationStatus.CORRECT -> RecitationCorrectGreen.copy(alpha = 0.12f)
                    WordRecitationStatus.WRONG -> RecitationWrongRed.copy(alpha = 0.16f)
                    WordRecitationStatus.MISSING -> RecitationMissingAmber.copy(alpha = 0.18f)
                }
                val textColor = when (word.status) {
                    WordRecitationStatus.CORRECT -> RecitationCorrectGreen
                    WordRecitationStatus.WRONG -> RecitationWrongRed
                    WordRecitationStatus.MISSING -> RecitationMissingAmber
                }
                val isSelected = selectedWord == word
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bgColor,
                    border = if (word.status != WordRecitationStatus.CORRECT || isSelected) {
                        BorderStroke(
                            width = if (isSelected) 1.8.dp else 1.dp,
                            color = textColor.copy(alpha = if (isSelected) 1f else 0.45f)
                        )
                    } else null,
                    modifier = Modifier.clickable { onWordClicked(word) }
                ) {
                    Text(
                        text = word.expectedWord,
                        fontFamily = AmiriFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = if (word.status == WordRecitationStatus.CORRECT) textColor else textColor,
                        textDecoration = if (word.status != WordRecitationStatus.CORRECT) {
                            TextDecoration.Underline
                        } else {
                            TextDecoration.None
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Instant inline correction popup when user taps any red/amber word
        AnimatedVisibility(visible = selectedWord != null && selectedWord.status != WordRecitationStatus.CORRECT) {
            selectedWord?.let { w ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RecitationWrongBg,
                    border = BorderStroke(1.dp, RecitationWrongRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "الصواب: ${w.expectedWord}" +
                                if (w.spokenWord.isNotBlank()) "  •  نطقتَ: ${w.spokenWord}" else "",
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = RecitationWrongRed
                        )
                        if (w.correctionNote.isNotBlank()) {
                            Text(
                                text = w.correctionNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = mushafInkColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarteelFloatingMicDock(
    stage: RecitationStage,
    hideModeEnabled: Boolean,
    isSurahReady: Boolean,
    isReferencePlaying: Boolean,
    isReferenceLoading: Boolean,
    onStartRecording: () -> Unit,
    onStopAndEvaluate: () -> Unit,
    onCancelRecording: () -> Unit,
    onHintPeek: () -> Unit,
    onRetry: () -> Unit,
    onNextRange: () -> Unit,
    onToggleListen: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "tarteel_mic_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live Recording Timer Pill or Analyzing Pill
            when (stage) {
                is RecitationStage.Recording -> {
                    val mins = stage.elapsedSeconds / 60
                    val secs = stage.elapsedSeconds % 60
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(RecitationWrongRed)
                        )
                        Text(
                            text = String.format("جاري التسجيل  %02d:%02d  •  اضغط للتحقق", mins, secs),
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = RecitationWrongRed
                        )
                    }
                }
                is RecitationStage.Analyzing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "جاري فحص التلاوة وتحديد الأخطاء بالذكاء الاصطناعي...",
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                else -> Unit
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Right Dock Action: Hint/Peek (or Cancel while recording, or Retry in Result)
                when (stage) {
                    is RecitationStage.Recording -> {
                        DockSideActionButton(
                            icon = Icons.Default.Close,
                            label = "إلغاء",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = onCancelRecording,
                            testTag = "cancel_recitation_button"
                        )
                    }
                    is RecitationStage.Result -> {
                        DockSideActionButton(
                            icon = Icons.Default.Refresh,
                            label = "إعادة",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onRetry,
                            testTag = "retry_recitation_button"
                        )
                    }
                    else -> {
                        DockSideActionButton(
                            icon = Icons.Default.TipsAndUpdates,
                            label = if (hideModeEnabled) "تلميح كلمة" else "وضع الإخفاء",
                            tint = MaterialTheme.colorScheme.secondary,
                            enabled = isSurahReady && stage !is RecitationStage.Analyzing,
                            onClick = onHintPeek,
                            testTag = "tarteel_hint_word_button"
                        )
                    }
                }

                // Center Signature Tarteel Emerald Mic Button
                Box(contentAlignment = Alignment.Center) {
                    if (stage is RecitationStage.Recording) {
                        val ampScale = 1f + (stage.amplitude * 0.25f)
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .scale(pulseScale * ampScale)
                                .clip(CircleShape)
                                .background(RecitationWrongRed.copy(alpha = 0.22f))
                        )
                    }
                    val isRec = stage is RecitationStage.Recording
                    val isBusy = stage is RecitationStage.Analyzing
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = if (isRec) {
                                        listOf(RecitationWrongRed, Color(0xFFB71C1C))
                                    } else {
                                        listOf(IslamicEmerald, IslamicEmeraldDark)
                                    }
                                )
                            )
                            .border(2.dp, IslamicGoldBright.copy(alpha = 0.75f), CircleShape)
                            .clickable(enabled = isSurahReady && !isBusy) {
                                if (isRec) onStopAndEvaluate() else onStartRecording()
                            }
                            .testTag(if (isRec) "stop_recitation_mic_button" else "start_recitation_mic_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = if (isRec) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = if (isRec) "إيقاف وتصحيح التلاوة" else "بدء التسميع بالصوت",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                // Left Dock Action: Listen Reference Audio (or Next Ayahs in Result)
                if (stage is RecitationStage.Result) {
                    DockSideActionButton(
                        icon = Icons.Default.SkipPrevious, // RTL arrow for Next
                        label = "التالي",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onNextRange,
                        testTag = "next_recitation_range_button"
                    )
                } else {
                    DockSideActionButton(
                        icon = if (isReferencePlaying) Icons.Default.Stop else Icons.Default.VolumeUp,
                        label = if (isReferencePlaying) "إيقاف" else "استماع",
                        tint = if (isReferencePlaying) RecitationWrongRed else MaterialTheme.colorScheme.primary,
                        isLoading = isReferenceLoading,
                        enabled = isSurahReady && stage !is RecitationStage.Recording && stage !is RecitationStage.Analyzing,
                        onClick = onToggleListen,
                        testTag = "listen_reference_ayah_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun DockSideActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = if (enabled) 0.13f else 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = tint
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (enabled) tint else tint.copy(alpha = 0.4f),
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontFamily = CairoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontFamily = CairoFontFamily,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AyahRangePickerDialog(
    totalAyahs: Int,
    startAyah: Int,
    endAyah: Int,
    onApply: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var s by remember { mutableStateOf(startAyah) }
    var e by remember { mutableStateOf(endAyah) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تحديد نطاق الآيات للتسميع",
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "اختر من ١ إلى ٧ آيات في الجلسة الواحدة لدقة تصحيح عالية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("من آية:", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                    RangeStepPill(
                        value = s,
                        onDecrease = {
                            if (s > 1) {
                                s--
                                if (e - s >= 7) e = s + 6
                            }
                        },
                        onIncrease = {
                            if (s < totalAyahs) {
                                s++
                                if (e < s) e = s
                            }
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("إلى آية:", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                    RangeStepPill(
                        value = e,
                        onDecrease = {
                            if (e > s) e--
                        },
                        onIncrease = {
                            if (e < totalAyahs && (e - s) < 6) e++
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(s, e) }) {
                Text("تطبيق", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", fontFamily = CairoFontFamily)
            }
        }
    )
}

@Composable
private fun RangeStepPill(
    value: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(onClick = onDecrease, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Remove, contentDescription = "إنقاص", modifier = Modifier.size(16.dp))
            }
            Text(
                text = value.toString(),
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            IconButton(onClick = onIncrease, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Add, contentDescription = "زيادة", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SurahPickerDialog(
    onSelect: (SurahInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        if (query.isBlank()) QuranData.SURAHS
        else QuranData.SURAHS.filter {
            it.nameArabic.contains(query.trim(), ignoreCase = true) ||
                it.number.toString() == query.trim()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اختر السورة للتسميع",
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 380.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("ابحث باسم السورة أو رقمها...", fontFamily = CairoFontFamily) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.number }) { surah ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(surah) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${surah.number}. سورة ${surah.nameArabic}",
                                    fontFamily = AmiriFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = "${surah.ayahsCount} آيات",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
            }
        }
    )
}

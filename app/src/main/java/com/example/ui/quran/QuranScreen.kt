package com.example.ui.quran

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppPreferences
import com.example.data.quran.Ayah
import com.example.data.quran.QuranAudioPlayer
import com.example.data.quran.QuranData
import com.example.data.quran.QuranLoadResult
import com.example.data.quran.QuranPlaybackState
import com.example.data.quran.QuranReciter
import com.example.data.quran.QuranRepository
import com.example.data.quran.SurahInfo
import com.example.ui.components.BotanicalDivider
import com.example.ui.components.IslamicGeometricPatternCanvas
import com.example.ui.components.IslamicStarMedallion
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.IslamicEmerald
import com.example.ui.theme.IslamicEmeraldDark
import com.example.ui.theme.IslamicEmeraldDeepest
import com.example.ui.theme.IslamicGoldBright

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranScreen(
    appPreferences: AppPreferences,
    onReaderVisibilityChanged: (Boolean) -> Unit,
    onOpenRecitation: (Int, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember { QuranRepository(context) }

    var selectedSurah by remember { mutableStateOf<SurahInfo?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var lastReadSurahNumber by remember { mutableStateOf(appPreferences.lastReadSurahNumber) }
    var lastReadSurahName by remember { mutableStateOf(appPreferences.lastReadSurahName) }

    LaunchedEffect(selectedSurah) {
        onReaderVisibilityChanged(selectedSurah != null)
    }

    DisposableEffect(Unit) {
        onDispose { onReaderVisibilityChanged(false) }
    }

    val filteredSurahs = remember(searchQuery) {
        if (searchQuery.isBlank()) QuranData.SURAHS
        else QuranData.SURAHS.filter {
            it.nameArabic.contains(searchQuery.trim(), ignoreCase = true) ||
                it.nameEnglish.contains(searchQuery.trim(), ignoreCase = true) ||
                it.number.toString() == searchQuery.trim()
        }
    }

    if (selectedSurah != null) {
        val currentSurah = selectedSurah!!
        SurahReaderView(
            surah = currentSurah,
            repository = repository,
            appPreferences = appPreferences,
            onBack = { selectedSurah = null },
            onBookmark = { num, name ->
                lastReadSurahNumber = num
                lastReadSurahName = name
                appPreferences.lastReadSurahNumber = num
                appPreferences.lastReadSurahName = name
            },
            onStartTarteelRecitation = { startAyah ->
                onOpenRecitation(currentSurah.number, startAyah)
            }
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "المصحف الشريف",
                            fontFamily = AmiriFontFamily,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "١١٤ سورة بالرسم العثماني • تلاوة وتسميع ذكي بالصوت",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { onOpenRecitation(lastReadSurahNumber, 1) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("quran_topbar_recitation_button")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تسميع", fontFamily = CairoFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث عن سورة بالاسم أو الرقم...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quran_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Modern Islamic Emerald-Gold Last Read Banner
                Card(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, IslamicGoldBright.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val found = QuranData.SURAHS.find { it.number == lastReadSurahNumber }
                            if (found != null) selectedSurah = found
                        }
                        .testTag("quran_last_read_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(IslamicEmeraldDark, IslamicEmeraldDeepest)
                                )
                            )
                    ) {
                        IslamicGeometricPatternCanvas(
                            modifier = Modifier.matchParentSize(),
                            patternColor = IslamicGoldBright.copy(alpha = 0.08f),
                            tileSizeDp = 44.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(IslamicGoldBright.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Bookmark,
                                        contentDescription = null,
                                        tint = IslamicGoldBright,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "متابعة القراءة (آخر ما قرأت)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IslamicGoldBright,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "سورة $lastReadSurahName",
                                        fontFamily = AmiriFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        color = Color.White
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

                Spacer(modifier = Modifier.height(10.dp))

                // AI Voice Recitation Banner inside Quran Tab
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenRecitation(lastReadSurahNumber, 1) }
                        .testTag("quran_recitation_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = IslamicGoldBright, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "تسميع القرآن بالصوت وكشف الأخطاء",
                                    fontFamily = CairoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "اتلُ أي سورة ويلوّن الذكاء الاصطناعي الصواب والأخطاء فورياً",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(filteredSurahs, key = { it.number }) { surah ->
                        val isCachedOffline = remember(surah.number) {
                            repository.isSurahCachedOffline(surah.number)
                        }
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    lastReadSurahNumber = surah.number
                                    lastReadSurahName = surah.nameArabic
                                    appPreferences.lastReadSurahNumber = surah.number
                                    appPreferences.lastReadSurahName = surah.nameArabic
                                    selectedSurah = surah
                                }
                                .testTag("surah_item_${surah.number}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IslamicStarMedallion(
                                        size = 42.dp,
                                        borderColor = MaterialTheme.colorScheme.secondary,
                                        fillColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                    ) {
                                        Text(
                                            text = toArabicDigits(surah.number),
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column {
                                        Text(
                                            text = "سورة ${surah.nameArabic}",
                                            fontFamily = AmiriFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${surah.revelationType} • ${toArabicDigits(surah.ayahsCount)} آيات • الجزء ${toArabicDigits(surah.startJuz)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = surah.nameEnglish,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isCachedOffline) {
                                        Text(
                                            text = "بدون إنترنت ✓",
                                            fontSize = 10.sp,
                                            fontFamily = CairoFontFamily,
                                            color = MaterialTheme.colorScheme.primary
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahReaderView(
    surah: SurahInfo,
    repository: QuranRepository,
    appPreferences: AppPreferences,
    onBack: () -> Unit,
    onBookmark: (Int, String) -> Unit,
    onStartTarteelRecitation: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val isDark = appPreferences.isDarkMode || isSystemInDarkTheme()
    val initialReciter = remember { QuranReciter.fromId(appPreferences.quranReciterId) }
    val audioPlayer = remember { QuranAudioPlayer(context, initialReciter) }
    val playbackState by audioPlayer.state.collectAsStateWithLifecycle()

    BackHandler {
        audioPlayer.stop()
        onBack()
    }

    DisposableEffect(Unit) {
        onDispose { audioPlayer.stop() }
    }

    var retryKey by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var ayahs by remember { mutableStateOf<List<Ayah>>(emptyList()) }

    var fontSizeSp by remember { mutableStateOf(25f) }
    // Default to Tarteel-style Mushaf Page reading mode (1-tap toggle to Ayah-by-Ayah + Tafsir)
    var isMushafContinuousMode by remember { mutableStateOf(true) }
    var showTafsirMap by remember { mutableStateOf(mapOf<Int, Boolean>()) }
    var isBookmarked by remember { mutableStateOf(true) }
    var showReciterDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Show toast if audio playback reports a network error
    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            audioPlayer.clearError()
        }
    }

    // Smooth auto-scroll to active recited ayah in Ayah-by-Ayah mode
    LaunchedEffect(playbackState.ayahInSurah, isMushafContinuousMode, ayahs.size) {
        val activeAyah = playbackState.ayahInSurah
        if (!isMushafContinuousMode && activeAyah != null && playbackState.surahNumber == surah.number && ayahs.isNotEmpty()) {
            val headerOffset = if (surah.number != 9 && surah.number != 1) 2 else 1
            val targetIdx = (ayahs.indexOfFirst { it.numberInSurah == activeAyah } + headerOffset).coerceAtLeast(0)
            try {
                listState.animateScrollToItem(targetIdx)
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(surah.number, retryKey) {
        audioPlayer.stop()
        isLoading = true
        errorMessage = null
        when (val result = repository.loadSurah(surah.number)) {
            is QuranLoadResult.Success -> {
                ayahs = result.ayahs
                isLoading = false
            }
            is QuranLoadResult.Error -> {
                errorMessage = result.messageArabic
                isLoading = false
            }
        }
    }

    val isPlayerBarVisible = playbackState.surahNumber == surah.number &&
        (playbackState.isPlaying || playbackState.isPaused || playbackState.isLoading)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "سورة ${surah.nameArabic}",
                            fontFamily = AmiriFontFamily,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${surah.revelationType} • ${toArabicDigits(surah.ayahsCount)} آيات",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            audioPlayer.stop()
                            onBack()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { isMushafContinuousMode = !isMushafContinuousMode },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (isMushafContinuousMode) Icons.Default.ViewAgenda else Icons.Default.MenuBook,
                            contentDescription = "تبديل وضع القراءة",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { if (fontSizeSp > 17f) fontSizeSp -= 2f }) {
                        Text("A-", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    IconButton(onClick = { if (fontSizeSp < 36f) fontSizeSp += 2f }) {
                        Text("A+", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    IconButton(onClick = {
                        isBookmarked = true
                        onBookmark(surah.number, surah.nameArabic)
                        Toast.makeText(context, "تم حفظ سورة ${surah.nameArabic} كعلامة مرجعية", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "حفظ العلامة المرجعية",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (isPlayerBarVisible) {
                QuranMiniAudioBar(
                    surah = surah,
                    playbackState = playbackState,
                    onPrev = { audioPlayer.playPreviousAyah() },
                    onTogglePlayPause = { audioPlayer.togglePlayPause() },
                    onNext = { audioPlayer.playNextAyah() },
                    onStop = { audioPlayer.stop() },
                    onOpenReciterPicker = { showReciterDialog = true }
                )
            } else if (!isLoading && errorMessage == null && ayahs.isNotEmpty()) {
                // Signature Tarteel Floating Bottom Dock inside every opened Surah
                SurahTarteelBottomDock(
                    reciterShortName = playbackState.reciter.nameArabic.substringBefore(" "),
                    onListenSurah = {
                        val firstAyahNum = ayahs.firstOrNull()?.numberInSurah ?: 1
                        audioPlayer.playAyah(
                            surahNumber = surah.number,
                            ayahInSurah = firstAyahNum,
                            totalAyahsInSurah = surah.ayahsCount,
                            continuousPlay = true
                        )
                    },
                    onStartTarteelMic = {
                        audioPlayer.stop()
                        onStartTarteelRecitation(1)
                    },
                    onChooseReciter = { showReciterDialog = true }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "جاري تحميل سورة ${surah.nameArabic} بالرسم العثماني...",
                            fontFamily = CairoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = errorMessage ?: "",
                                fontFamily = CairoFontFamily,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { retryKey++ },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("إعادة المحاولة", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp)
                ) {
                    // Item 0: Ornamental Surah Header + Reciter & Play Surah Audio Controls
                    item(key = "surah_header_card") {
                        SurahOrnamentalHeaderCard(
                            surah = surah,
                            playbackState = playbackState,
                            onPlayFullSurah = {
                                if (playbackState.surahNumber == surah.number && (playbackState.isPlaying || playbackState.isLoading)) {
                                    audioPlayer.stop()
                                } else {
                                    val firstAyahNum = ayahs.firstOrNull()?.numberInSurah ?: 1
                                    audioPlayer.playAyah(
                                        surahNumber = surah.number,
                                        ayahInSurah = firstAyahNum,
                                        totalAyahsInSurah = surah.ayahsCount,
                                        continuousPlay = true
                                    )
                                }
                            },
                            onChooseReciter = { showReciterDialog = true }
                        )
                    }

                    // Item 1: Completely Separated Bismillah Ornament Card (for all Surahs except At-Tawbah 9 & Al-Fatihah 1 where Ayah 1 IS Bismillah)
                    if (surah.number != 9 && surah.number != 1) {
                        item(key = "separated_bismillah_card") {
                            BismillahOrnamentCard()
                        }
                    }

                    if (isMushafContinuousMode) {
                        item(key = "mushaf_continuous_card") {
                            val firstIsFatihahBismillah = surah.number == 1 && ayahs.isNotEmpty()
                            val bodyAyahs = if (firstIsFatihahBismillah) ayahs.drop(1) else ayahs
                            val combinedMushafText = remember(bodyAyahs) {
                                bodyAyahs.joinToString(separator = " ") { ayah ->
                                    "${ayah.textArabic} ﴿${toArabicDigits(ayah.numberInSurah)}﴾"
                                }
                            }
                            val mushafPaperBg = if (isDark) Color(0xFF0E1F1A) else Color(0xFFFCF8EE)
                            val mushafGoldBorder = if (isDark) IslamicGoldBright.copy(alpha = 0.45f) else Color(0xFFC8A45D)
                            val mushafInk = if (isDark) Color(0xFFF3EFE2) else Color(0xFF1A2421)

                            Card(
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = mushafPaperBg),
                                border = BorderStroke(1.6.dp, mushafGoldBorder),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tarteel_mushaf_reader_page")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                        .border(
                                            width = 0.8.dp,
                                            color = mushafGoldBorder.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(18.dp)
                                        )
                                        .padding(horizontal = 16.dp, vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (firstIsFatihahBismillah) {
                                        Text(
                                            text = "${ayahs.first().textArabic} ﴿١﴾",
                                            fontFamily = AmiriFontFamily,
                                            fontSize = (fontSizeSp + 2f).sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) IslamicGoldBright else IslamicEmeraldDark,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        BotanicalDivider(
                                            lineColor = mushafGoldBorder.copy(alpha = 0.5f),
                                            starColor = mushafGoldBorder
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                    Text(
                                        text = combinedMushafText,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 2.1f).sp,
                                        textAlign = TextAlign.Justify,
                                        color = mushafInk,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    } else {
                        items(ayahs, key = { it.numberInSurah }) { ayah ->
                            val isTafsirVisible = showTafsirMap[ayah.numberInSurah] == true
                            val isThisAyahActive = playbackState.surahNumber == surah.number &&
                                playbackState.ayahInSurah == ayah.numberInSurah
                            val isThisAyahPlaying = isThisAyahActive && playbackState.isPlaying
                            val isThisAyahLoading = isThisAyahActive && playbackState.isLoading

                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isThisAyahActive) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isThisAyahActive) 1.8.dp else 1.dp,
                                    color = if (isThisAyahActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ayah_card_${ayah.numberInSurah}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Ayah number inside 8-point Rub el Hizb star
                                        IslamicStarMedallion(
                                            size = 36.dp,
                                            borderColor = if (isThisAyahActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                            fillColor = if (isThisAyahActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                        ) {
                                            Text(
                                                text = toArabicDigits(ayah.numberInSurah),
                                                fontFamily = CairoFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            // Play / Pause This Ayah Audio Button
                                            FilledTonalIconButton(
                                                onClick = {
                                                    when {
                                                        isThisAyahPlaying || isThisAyahLoading -> audioPlayer.togglePlayPause()
                                                        isThisAyahActive && playbackState.isPaused -> audioPlayer.togglePlayPause()
                                                        else -> audioPlayer.playAyah(
                                                            surahNumber = surah.number,
                                                            ayahInSurah = ayah.numberInSurah,
                                                            totalAyahsInSurah = surah.ayahsCount,
                                                            continuousPlay = true
                                                        )
                                                    }
                                                },
                                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                    containerColor = if (isThisAyahActive) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .testTag("play_ayah_${ayah.numberInSurah}")
                                            ) {
                                                if (isThisAyahLoading) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isThisAyahPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                        contentDescription = if (isThisAyahPlaying) "إيقاف مؤقت للآية" else "الاستماع للآية",
                                                        tint = if (isThisAyahActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }

                                            // Tarteel Recite starting from this exact Ayah
                                            FilledTonalIconButton(
                                                onClick = {
                                                    audioPlayer.stop()
                                                    onStartTarteelRecitation(ayah.numberInSurah)
                                                },
                                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                                                ),
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .testTag("recite_ayah_${ayah.numberInSurah}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Mic,
                                                    contentDescription = "تسميع من هذه الآية (ترتيل)",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }

                                            if (ayah.tafsir.isNotBlank()) {
                                                TextButton(
                                                    onClick = {
                                                        showTafsirMap = showTafsirMap.toMutableMap().apply {
                                                            put(ayah.numberInSurah, !isTafsirVisible)
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.MenuBook,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp),
                                                        tint = MaterialTheme.colorScheme.secondary
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (isTafsirVisible) "إخفاء التفسير" else "التفسير",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text(
                                        text = ayah.textArabic,
                                        fontFamily = AmiriFontFamily,
                                        fontSize = fontSizeSp.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = (fontSizeSp * 1.9f).sp,
                                        textAlign = TextAlign.Right,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    AnimatedVisibility(visible = isTafsirVisible && ayah.tafsir.isNotBlank()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 12.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
                                                .padding(12.dp)
                                        ) {
                                            Text(
                                                text = "التفسير الميسر:",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = ayah.tafsir,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                lineHeight = 23.sp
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

    if (showReciterDialog) {
        ReciterSelectionDialog(
            currentReciter = playbackState.reciter,
            onSelect = { reciter ->
                appPreferences.quranReciterId = reciter.editionId
                audioPlayer.setReciter(reciter)
                showReciterDialog = false
            },
            onDismiss = { showReciterDialog = false }
        )
    }
}

@Composable
private fun SurahOrnamentalHeaderCard(
    surah: SurahInfo,
    playbackState: QuranPlaybackState,
    onPlayFullSurah: () -> Unit,
    onChooseReciter: () -> Unit
) {
    val isThisSurahPlaying = playbackState.surahNumber == surah.number &&
        (playbackState.isPlaying || playbackState.isLoading)

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.2.dp, IslamicGoldBright.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0E6856), IslamicEmeraldDark, IslamicEmeraldDeepest)
                    )
                )
        ) {
            IslamicGeometricPatternCanvas(
                modifier = Modifier.matchParentSize(),
                patternColor = IslamicGoldBright.copy(alpha = 0.09f),
                tileSizeDp = 50.dp
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "سورة ${surah.nameArabic}",
                    fontFamily = AmiriFontFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "${surah.revelationType} • ${toArabicDigits(surah.ayahsCount)} آيات • الجزء ${toArabicDigits(surah.startJuz)}",
                    fontFamily = CairoFontFamily,
                    fontSize = 12.sp,
                    color = IslamicGoldBright
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPlayFullSurah,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IslamicGoldBright,
                            contentColor = Color(0xFF0A241E)
                        ),
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("play_surah_audio_button")
                    ) {
                        if (playbackState.surahNumber == surah.number && playbackState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF0A241E)
                            )
                        } else {
                            Icon(
                                imageVector = if (isThisSurahPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isThisSurahPlaying) "إيقاف التلاوة" else "استماع للسورة",
                            fontFamily = CairoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onChooseReciter,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, IslamicGoldBright.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("choose_reciter_button")
                    ) {
                        Icon(
                            Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = IslamicGoldBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = playbackState.reciter.nameArabic.substringBefore(" "),
                            fontFamily = CairoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BismillahOrnamentCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bismillah_banner_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                fontFamily = AmiriFontFamily,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            BotanicalDivider()
        }
    }
}

@Composable
private fun SurahTarteelBottomDock(
    reciterShortName: String,
    onListenSurah: () -> Unit,
    onStartTarteelMic: () -> Unit,
    onChooseReciter: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("surah_tarteel_bottom_dock")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Listen button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onListenSurah)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = "استماع للسورة",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "استماع",
                    fontFamily = CairoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Center Tarteel Emerald Microphone Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(IslamicEmerald, IslamicEmeraldDark)
                        )
                    )
                    .border(1.5.dp, IslamicGoldBright.copy(alpha = 0.8f), RoundedCornerShape(50))
                    .clickable(onClick = onStartTarteelMic)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .testTag("surah_tarteel_mic_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "تسميع السورة بأسلوب ترتيل",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تسميع (ترتيل)",
                    fontFamily = CairoFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            // Reciter Picker button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onChooseReciter)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = "تغيير القارئ",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = reciterShortName,
                    fontFamily = CairoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuranMiniAudioBar(
    surah: SurahInfo,
    playbackState: QuranPlaybackState,
    onPrev: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onOpenReciterPicker: () -> Unit
) {
    Surface(
        color = IslamicEmeraldDeepest,
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, IslamicGoldBright.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("quran_mini_audio_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenReciterPicker() }
            ) {
                Text(
                    text = "سورة ${surah.nameArabic} • آية ${toArabicDigits(playbackState.ayahInSurah ?: 1)} من ${toArabicDigits(surah.ayahsCount)}",
                    fontFamily = CairoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = playbackState.reciter.nameArabic,
                    fontFamily = CairoFontFamily,
                    fontSize = 11.sp,
                    color = IslamicGoldBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrev) {
                    Icon(
                        Icons.Default.SkipNext, // RTL: right arrow is previous
                        contentDescription = "الآية السابقة",
                        tint = Color.White
                    )
                }

                FilledIconButton(
                    onClick = onTogglePlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = IslamicGoldBright,
                        contentColor = Color(0xFF0A241E)
                    ),
                    modifier = Modifier.size(42.dp)
                ) {
                    if (playbackState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF0A241E)
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "إيقاف مؤقت" else "تشغيل"
                        )
                    }
                }

                IconButton(onClick = onNext) {
                    Icon(
                        Icons.Default.SkipPrevious, // RTL: left arrow is next
                        contentDescription = "الآية التالية",
                        tint = Color.White
                    )
                }

                IconButton(onClick = onStop) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "إيقاف التلاوة",
                        tint = Color.White.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReciterSelectionDialog(
    currentReciter: QuranReciter,
    onSelect: (QuranReciter) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "اختر القارئ المفضل",
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuranReciter.entries.forEach { reciter ->
                    val isSelected = reciter == currentReciter
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(reciter) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = reciter.nameArabic,
                                    fontFamily = CairoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = reciter.styleArabic,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "القارئ المختار",
                                    tint = MaterialTheme.colorScheme.primary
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

private fun toArabicDigits(num: Int): String {
    val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    return num.toString().map { c ->
        if (c in '0'..'9') arabicDigits[c - '0'] else c
    }.joinToString("")
}

package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.AdhanAudioManager
import com.example.data.local.AppPreferences
import com.example.data.model.AdhanMuezzin
import com.example.data.prayer.CityData
import com.example.ui.components.BotanicalDivider
import com.example.ui.components.FloralWreathLogo
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    appPreferences: AppPreferences,
    audioManager: AdhanAudioManager,
    onFinish: () -> Unit
) {
    var step by remember { mutableStateOf(0) } // 0: Name, 1: Location & Method, 2: Adhan & Ready
    var nameInput by remember { mutableStateOf(appPreferences.userName) }
    var selectedCity by remember {
        mutableStateOf(
            CityData.CITIES.find { it.nameArabic == appPreferences.selectedCityName } ?: CityData.DEFAULT_CITY
        )
    }
    var selectedMethod by remember { mutableStateOf(selectedCity.defaultMethod) }
    var selectedMuezzin by remember { mutableStateOf(appPreferences.adhanMuezzin) }

    val isAudioPlaying by audioManager.isPlaying.collectAsStateWithLifecycle()
    val isAudioLoading by audioManager.isLoading.collectAsStateWithLifecycle()
    val playingMuezzin by audioManager.currentPlayingMuezzin.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    BackHandler(enabled = step > 0) {
        keyboardController?.hide()
        focusManager.clearFocus()
        step--
    }

    DisposableEffect(Unit) {
        onDispose {
            audioManager.stopAdhan()
        }
    }

    fun handlePrimaryAction() {
        keyboardController?.hide()
        focusManager.clearFocus()
        if (step < 2) {
            if (step == 0 && nameInput.isBlank()) {
                nameInput = "عبد الله"
            }
            step++
        } else {
            appPreferences.userName = nameInput.trim().ifBlank { "عبد الله" }
            appPreferences.selectedCityName = selectedCity.nameArabic
            appPreferences.customLatitude = selectedCity.latitude
            appPreferences.customLongitude = selectedCity.longitude
            appPreferences.timezoneOffset = selectedCity.timezoneOffsetHours
            appPreferences.calculationMethod = selectedMethod
            appPreferences.adhanMuezzin = selectedMuezzin
            appPreferences.isFirstLaunch = false
            audioManager.stopAdhan()
            onFinish()
        }
    }

    // Use systemBars (not safeDrawing) + single imePadding on bottomBar so IME is NEVER double-applied!
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.systemBars,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        appPreferences.isFirstLaunch = false
                        if (appPreferences.userName.isBlank()) appPreferences.userName = "عبد الله"
                        audioManager.stopAdhan()
                        onFinish()
                    },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(
                        text = "تخطي إلى الرئيسية ↵",
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                step--
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("onboarding_prev_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("السابق", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = { handlePrimaryAction() },
                        modifier = Modifier
                            .weight(2f)
                            .height(52.dp)
                            .testTag("onboarding_next_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(
                            text = if (step == 2) "ابدأ رحلتك المباركة ✨" else "متابعة",
                            fontFamily = CairoFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Progress Indicators always visible at top
            Row(
                modifier = Modifier.padding(top = 4.dp, bottom = if (isImeVisible) 8.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(3) { idx ->
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (step == idx) 32.dp else 16.dp)
                            .clip(CircleShape)
                            .background(
                                if (step >= idx) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                    )
                }
            }

            // Steps Content
            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = "onboarding_steps"
            ) { currentStep ->
                when (currentStep) {
                    0 -> {
                        // Scrollable Step 0 so logo, welcome text, and name field NEVER crush when keyboard opens
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = if (isImeVisible) Arrangement.Top else Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp)
                        ) {
                            FloralWreathLogo(
                                size = if (isImeVisible) 76.dp else 118.dp,
                                showSubtitle = false
                            )

                            if (!isImeVisible) {
                                Spacer(modifier = Modifier.height(8.dp))
                                BotanicalDivider()
                                Spacer(modifier = Modifier.height(14.dp))
                            } else {
                                Spacer(modifier = Modifier.height(10.dp))
                            }

                            Text(
                                text = "مرحبًا بك في تذكير",
                                fontFamily = AmiriFontFamily,
                                fontSize = if (isImeVisible) 24.sp else 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "رفيقك الإسلامي المتكامل لمواقيت الصلاة والأذان والقرآن الكريم والأذكار والقبلة بصفاء وطمأنينة.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(if (isImeVisible) 16.dp else 24.dp))

                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = {
                                    Text(
                                        text = "ما اسمك الكريم؟",
                                        fontFamily = CairoFontFamily
                                    )
                                },
                                placeholder = {
                                    Text(
                                        text = "مثال: علي، عبد الرحمن، فاطمة...",
                                        fontFamily = CairoFontFamily
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    handlePrimaryAction()
                                }),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                                    .testTag("name_input_field"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "✨ جميع عباداتك وإعداداتك محفوظة بأمان على هاتفك دون الحاجة لتسجيل دخول.",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    1 -> {
                        var citySearchQuery by remember { mutableStateOf("") }
                        val filteredCities = remember(citySearchQuery) {
                            if (citySearchQuery.isBlank()) CityData.CITIES
                            else CityData.CITIES.filter {
                                it.nameArabic.contains(citySearchQuery, ignoreCase = true) ||
                                    it.countryArabic.contains(citySearchQuery, ignoreCase = true)
                            }
                        }

                        Column(modifier = Modifier.fillMaxSize()) {
                            AnimatedVisibility(visible = !isImeVisible) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    FloralWreathLogo(size = 76.dp, showSubtitle = false)
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }

                            Text(
                                text = "حدد مدينتك لحساب مواقيت الصلاة",
                                fontFamily = CairoFontFamily,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "يتم ضبط طريقة الحساب الفلكية تلقائيًا حسب مدينتك دون الحاجة للإنترنت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedTextField(
                                value = citySearchQuery,
                                onValueChange = { citySearchQuery = it },
                                placeholder = { Text("ابحث عن مدينتك أو دولتك...", fontFamily = CairoFontFamily) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .testTag("onboarding_city_search")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(filteredCities, key = { "${it.nameArabic}_${it.countryArabic}" }) { city ->
                                    val isSelected = city.nameArabic == selectedCity.nameArabic
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                else Color.Transparent
                                            )
                                            .clickable {
                                                selectedCity = city
                                                selectedMethod = city.defaultMethod
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = city.nameArabic,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onBackground
                                            )
                                            Text(
                                                text = city.countryArabic,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = "المدينة المختارة",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FloralWreathLogo(size = 76.dp, showSubtitle = false)
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            Text(
                                text = "اختر صوت الأذان المفضل",
                                fontFamily = CairoFontFamily,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "الأذان المدمج يعمل فورًا في وقته الأصلي بدون إنترنت، ويمكنك تجربة الاستماع الآن.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(AdhanMuezzin.entries, key = { it.name }) { muezzin ->
                                    val isSelected = muezzin == selectedMuezzin
                                    val isThisPlaying = isAudioPlaying && playingMuezzin == muezzin
                                    val isThisLoading = isAudioLoading && playingMuezzin == muezzin

                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surface
                                        ),
                                        border = if (isSelected) {
                                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                        } else {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedMuezzin = muezzin }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = muezzin.nameArabic,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                                    else MaterialTheme.colorScheme.onBackground
                                                )
                                                Text(
                                                    text = muezzin.reciterName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    if (isThisPlaying || isThisLoading) {
                                                        audioManager.stopAdhan()
                                                    } else {
                                                        selectedMuezzin = muezzin
                                                        audioManager.playAdhan(muezzin)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f))
                                            ) {
                                                if (isThisLoading) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(20.dp),
                                                        strokeWidth = 2.dp,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isThisPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                                        contentDescription = if (isThisPlaying) "إيقاف الأذان" else "استماع للأذان",
                                                        tint = MaterialTheme.colorScheme.secondary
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
        }
    }
}

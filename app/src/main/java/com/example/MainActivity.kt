package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.data.adhkar.DhikrCategory
import com.example.data.ai.configureAppCheck
import com.example.data.audio.AdhanAudioManager
import com.example.data.local.AppPreferences
import com.example.data.model.PrayerName
import com.example.data.notification.PrayerAlarmScheduler
import com.example.data.notification.PrayerNotificationManager
import com.example.data.sync.RemoteContentSyncManager
import com.example.ui.adhkar.AdhkarScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.more.QiblaTabScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.quran.QuranScreen
import com.example.ui.recitation.QuranRecitationScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.tasbeeh.TasbeehScreen
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.TazkeerTheme
import kotlinx.coroutines.launch

private data class NavTabItem(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

// 4-tab bottom navigation matching the mockup: الرئيسية، المصحف، الأذكار، القبلة
private val NAV_TABS = listOf(
    NavTabItem(0, "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_home"),
    NavTabItem(1, "المصحف", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_tab_quran"),
    NavTabItem(2, "الأذكار", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tab_adhkar"),
    NavTabItem(3, "القبلة", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_tab_qibla")
)

class MainActivity : ComponentActivity() {

    private lateinit var appPreferences: AppPreferences
    private lateinit var audioManager: AdhanAudioManager
    private lateinit var homeViewModel: HomeViewModel

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        appPreferences = AppPreferences(applicationContext)
        audioManager = AdhanAudioManager.getInstance(applicationContext)

        PrayerNotificationManager.createNotificationChannels(applicationContext)
        PrayerAlarmScheduler.scheduleAllPrayers(applicationContext, appPreferences)

        // Load cached OTA content immediately (0ms) & silently sync updates in the background
        RemoteContentSyncManager.initialize(applicationContext)
        lifecycleScope.launch {
            RemoteContentSyncManager.syncSilently(applicationContext)
        }

        homeViewModel = ViewModelProvider(
            this,
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return HomeViewModel(applicationContext, appPreferences, audioManager) as T
                }
            }
        )[HomeViewModel::class.java]

        handleNotificationIntent(intent)

        setContent {
            var isFirstLaunch by rememberSaveable { mutableStateOf(appPreferences.isFirstLaunch) }
            var currentTab by rememberSaveable { mutableIntStateOf(0) }
            var selectedAdhkarCategory by remember { mutableStateOf(DhikrCategory.MORNING) }
            var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
            var isTasbeehOpen by rememberSaveable { mutableStateOf(false) }
            var recitationSurahNumber by rememberSaveable { mutableStateOf<Int?>(null) }
            var recitationStartAyah by rememberSaveable { mutableIntStateOf(1) }
            var isSubScreenFullScreen by remember { mutableStateOf(false) }
            var isDarkMode by rememberSaveable { mutableStateOf(appPreferences.isDarkMode) }
            var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ ->
                PrayerAlarmScheduler.scheduleAllPrayers(applicationContext, appPreferences)
            }

            LaunchedEffect(isDarkMode) {
                if (isDarkMode) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
                        navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            Color.Transparent.toArgb(),
                            Color.Transparent.toArgb()
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            Color.Transparent.toArgb(),
                            Color.Transparent.toArgb()
                        )
                    )
                }
            }

            LaunchedEffect(isFirstLaunch) {
                if (!isFirstLaunch && !askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askedNotificationPermission = true
                    if (!PrayerNotificationManager.hasNotificationPermission(this@MainActivity)) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            LaunchedEffect(currentTab) {
                isSubScreenFullScreen = false
                if (currentTab == 0) {
                    homeViewModel.refreshDynamicCounters()
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                TazkeerTheme(darkTheme = isDarkMode) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        when {
                            isFirstLaunch -> {
                                OnboardingScreen(
                                    appPreferences = appPreferences,
                                    audioManager = audioManager,
                                    onFinish = {
                                        isFirstLaunch = false
                                        homeViewModel.loadData()
                                        PrayerAlarmScheduler.scheduleAllPrayers(applicationContext, appPreferences)
                                    }
                                )
                            }

                            isSettingsOpen -> {
                                SettingsScreen(
                                    appPreferences = appPreferences,
                                    audioManager = audioManager,
                                    isDarkMode = isDarkMode,
                                    onDarkModeChanged = { enabled ->
                                        isDarkMode = enabled
                                        appPreferences.isDarkMode = enabled
                                    },
                                    onBack = { isSettingsOpen = false },
                                    onDataUpdated = {
                                        homeViewModel.loadData()
                                        PrayerAlarmScheduler.scheduleAllPrayers(applicationContext, appPreferences)
                                    }
                                )
                            }

                            recitationSurahNumber != null -> {
                                QuranRecitationScreen(
                                    appPreferences = appPreferences,
                                    initialSurahNumber = recitationSurahNumber ?: 1,
                                    initialStartAyah = recitationStartAyah,
                                    onBack = { recitationSurahNumber = null }
                                )
                            }

                            isTasbeehOpen -> {
                                BackHandler {
                                    isTasbeehOpen = false
                                    homeViewModel.refreshDynamicCounters()
                                }
                                Scaffold(
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    topBar = {
                                        TopAppBar(
                                            title = {
                                                Text(
                                                    text = "المسبحة الإلكترونية",
                                                    fontFamily = CairoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            },
                                            navigationIcon = {
                                                IconButton(
                                                    onClick = {
                                                        isTasbeehOpen = false
                                                        homeViewModel.refreshDynamicCounters()
                                                    },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                                                }
                                            },
                                            colors = TopAppBarDefaults.topAppBarColors(
                                                containerColor = MaterialTheme.colorScheme.background
                                            )
                                        )
                                    },
                                    containerColor = MaterialTheme.colorScheme.background
                                ) { innerPad ->
                                    Box(modifier = Modifier.fillMaxSize().padding(innerPad)) {
                                        TasbeehScreen(appPreferences = appPreferences)
                                    }
                                }
                            }

                            else -> {
                                BackHandler(enabled = currentTab != 0 && !isSubScreenFullScreen) {
                                    currentTab = 0
                                }

                                Scaffold(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    bottomBar = {
                                        if (!isSubScreenFullScreen) {
                                            NavigationBar(
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                tonalElevation = 2.dp
                                            ) {
                                                NAV_TABS.forEach { tab ->
                                                    val isSelected = currentTab == tab.index
                                                    NavigationBarItem(
                                                        selected = isSelected,
                                                        onClick = { currentTab = tab.index },
                                                        modifier = Modifier.testTag(tab.testTag),
                                                        icon = {
                                                            Icon(
                                                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                                contentDescription = tab.label
                                                            )
                                                        },
                                                        label = {
                                                            Text(
                                                                text = tab.label,
                                                                fontFamily = CairoFontFamily,
                                                                fontSize = 11.sp,
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                                maxLines = 1
                                                            )
                                                        },
                                                        colors = NavigationBarItemDefaults.colors(
                                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) { innerPadding ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
                                    ) {
                                        when (currentTab) {
                                            0 -> HomeScreen(
                                                viewModel = homeViewModel,
                                                appPreferences = appPreferences,
                                                audioManager = audioManager,
                                                onOpenSettings = { isSettingsOpen = true },
                                                onOpenQuranTab = { currentTab = 1 },
                                                onOpenAdhkarCategory = { cat ->
                                                    selectedAdhkarCategory = cat
                                                    currentTab = 2
                                                },
                                                onOpenQiblaTab = { currentTab = 3 },
                                                onOpenTasbeeh = { isTasbeehOpen = true },
                                                onOpenRecitation = { surahNum ->
                                                    recitationStartAyah = 1
                                                    recitationSurahNumber = surahNum
                                                }
                                            )

                                            1 -> QuranScreen(
                                                appPreferences = appPreferences,
                                                onReaderVisibilityChanged = { visible ->
                                                    isSubScreenFullScreen = visible
                                                },
                                                onOpenRecitation = { surahNum, startAyah ->
                                                    recitationStartAyah = startAyah
                                                    recitationSurahNumber = surahNum
                                                }
                                            )

                                            2 -> AdhkarScreen(
                                                appPreferences = appPreferences,
                                                initialCategory = selectedAdhkarCategory,
                                                onProgressChanged = {
                                                    homeViewModel.refreshDynamicCounters()
                                                }
                                            )

                                            3 -> QiblaTabScreen(
                                                appPreferences = appPreferences,
                                                onOpenSettings = { isSettingsOpen = true },
                                                onOpenTasbeeh = { isTasbeehOpen = true },
                                                onOpenRecitation = {
                                                    recitationSurahNumber = appPreferences.lastReadSurahNumber
                                                },
                                                onSubToolVisibilityChanged = { visible ->
                                                    isSubScreenFullScreen = visible
                                                }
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val prayerName = intent?.getStringExtra("OPEN_PRAYER") ?: return
        val prayer = PrayerName.entries.find { it.name == prayerName } ?: return
        homeViewModel.openPromptForPrayer(prayer)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            audioManager.stopAdhan()
        }
    }
}

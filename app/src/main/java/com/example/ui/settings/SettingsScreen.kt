package com.example.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.AdhanAudioManager
import com.example.data.local.AppPreferences
import com.example.data.model.*
import com.example.data.notification.PrayerAlarmScheduler
import com.example.data.notification.PrayerNotificationManager
import com.example.data.prayer.CityData
import com.example.data.sync.RemoteContentSyncManager
import com.example.ui.components.BotanicalDivider
import com.example.ui.components.FloralWreathLogo
import com.example.ui.theme.CairoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appPreferences: AppPreferences,
    audioManager: AdhanAudioManager,
    isDarkMode: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    onDataUpdated: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var userName by remember { mutableStateOf(appPreferences.userName) }
    var selectedCityName by remember { mutableStateOf(appPreferences.selectedCityName) }
    var selectedMethod by remember { mutableStateOf(appPreferences.calculationMethod) }
    var selectedSchool by remember { mutableStateOf(appPreferences.juristicSchool) }
    var selectedMuezzin by remember { mutableStateOf(appPreferences.adhanMuezzin) }
    var followUpDelay by remember { mutableStateOf(appPreferences.followUpDelayMinutes) }
    var hijriAdjustment by remember { mutableStateOf(appPreferences.hijriAdjustment) }
    var isDstEnabled by remember { mutableStateOf(appPreferences.isDstEnabled) }
    var isFullScreenAdhanEnabled by remember { mutableStateOf(appPreferences.isFullScreenAdhanEnabled) }

    var showCityDialog by remember { mutableStateOf(false) }
    var showMethodDialog by remember { mutableStateOf(false) }
    var showSchoolDialog by remember { mutableStateOf(false) }
    var showMuezzinDialog by remember { mutableStateOf(false) }
    var showDelayDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var showSyncUrlDialog by remember { mutableStateOf(false) }
    var contentSyncUrl by remember { mutableStateOf(appPreferences.contentSyncUrl) }

    val coroutineScope = rememberCoroutineScope()
    val syncState by com.example.data.sync.RemoteContentSyncManager.state.collectAsStateWithLifecycle()
    val isPlaying by audioManager.isPlaying.collectAsStateWithLifecycle()
    val playingMuezzin by audioManager.currentPlayingMuezzin.collectAsStateWithLifecycle()

    @SuppressLint("MissingPermission")
    fun detectLocationNow() {
        try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val loc = locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            if (loc != null) {
                val nearest = CityData.findNearestCity(loc.latitude, loc.longitude)
                selectedCityName = nearest.nameArabic
                selectedMethod = nearest.defaultMethod
                appPreferences.selectedCityName = nearest.nameArabic
                appPreferences.customLatitude = loc.latitude
                appPreferences.customLongitude = loc.longitude
                appPreferences.timezoneOffset = nearest.timezoneOffsetHours
                appPreferences.calculationMethod = nearest.defaultMethod
                onDataUpdated()
                Toast.makeText(context, "تم تحديد الموقع تلقائياً: ${nearest.nameArabic}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "تعذر قراءة موقع الجهاز الآن، يمكنك اختيار مدينتك من القائمة", Toast.LENGTH_LONG).show()
            }
        } catch (_: Exception) {
            Toast.makeText(context, "يمكنك اختيار مدينتك مباشرة من القائمة", Toast.LENGTH_SHORT).show()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) detectLocationNow()
        else Toast.makeText(context, "يمكنك اختيار مدينتك يدوياً من القائمة في أي وقت", Toast.LENGTH_SHORT).show()
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            PrayerAlarmScheduler.scheduleAllPrayers(context, appPreferences)
            PrayerNotificationManager.showPrayerNotification(
                context = context,
                prayer = PrayerName.DHUHR,
                cityName = selectedCityName,
                mode = NotificationMode.ADHAN
            )
            Toast.makeText(context, "تم تفعيل إشعارات الصلاة بنجاح ✓", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "لم يتم منح إذن الإشعارات", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose { audioManager.stopAdhan() }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "الإعدادات وضبط المواقيت",
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item { SectionHeader("الحساب والموقع") }

            item {
                SettingsClickableCard(
                    title = "المدينة والموقع الجغرافي",
                    subtitle = selectedCityName,
                    icon = Icons.Default.LocationOn,
                    onClick = { showCityDialog = true }
                )
            }

            item {
                SettingsClickableCard(
                    title = "تحديد الموقع تلقائياً (GPS)",
                    subtitle = "ضبط أقرب مدينة وإحداثياتك تلقائياً",
                    icon = Icons.Default.MyLocation,
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) detectLocationNow()
                        else locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                )
            }

            item {
                SettingsClickableCard(
                    title = "طريقة حساب المواقيت",
                    subtitle = selectedMethod.titleArabic,
                    icon = Icons.Default.Calculate,
                    onClick = { showMethodDialog = true }
                )
            }

            item {
                SettingsClickableCard(
                    title = "مذهب حساب صلاة العصر",
                    subtitle = selectedSchool.titleArabic,
                    icon = Icons.Default.Schedule,
                    onClick = { showSchoolDialog = true }
                )
            }

            item {
                SettingsSwitchCard(
                    title = "التوقيت الصيفي (+١ ساعة)",
                    subtitle = if (isDstEnabled) "مُفعّل (+١ ساعة عن التوقيت القياسي)" else "التوقيت الشتوي القياسي",
                    icon = Icons.Default.WbSunny,
                    checked = isDstEnabled,
                    onCheckedChange = { enabled ->
                        isDstEnabled = enabled
                        appPreferences.isDstEnabled = enabled
                        onDataUpdated()
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader("الأذان وإشعارات الصلاة")
            }

            item {
                SettingsClickableCard(
                    title = "صوت الأذان المفضل",
                    subtitle = selectedMuezzin.nameArabic,
                    icon = Icons.Default.VolumeUp,
                    onClick = { showMuezzinDialog = true }
                )
            }

            item {
                SettingsSwitchCard(
                    title = "شاشة الأذان الكاملة (على شاشة القفل)",
                    subtitle = "إظهار شاشة الأذان تلقائيًا وقت الصلاة حتى لو الشاشة مقفولة",
                    icon = Icons.Default.Mosque,
                    checked = isFullScreenAdhanEnabled,
                    onCheckedChange = { enabled ->
                        isFullScreenAdhanEnabled = enabled
                        appPreferences.isFullScreenAdhanEnabled = enabled
                    }
                )
            }

            item {
                SettingsClickableCard(
                    title = "معاينة شاشة الأذان الكاملة الآن",
                    subtitle = "جرّب شاشة التنبيه الكاملة ودعاء بعد الأذان",
                    icon = Icons.Default.Fullscreen,
                    onClick = {
                        val intent = com.example.ui.adhan.AdhanAlertActivity.createIntent(
                            context = context,
                            prayer = PrayerName.DHUHR,
                            cityName = selectedCityName,
                            autoPlayAdhan = true
                        )
                        context.startActivity(intent)
                    }
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                !PrayerNotificationManager.canUseFullScreenIntent(context)
            ) {
                item {
                    SettingsClickableCard(
                        title = "تفعيل إذن الظهور على شاشة القفل",
                        subtitle = "مطلوب على أندرويد ١٤+ لإظهار شاشة الأذان فوق القفل تلقائيًا",
                        icon = Icons.Default.LockOpen,
                        onClick = {
                            try {
                                context.startActivity(PrayerNotificationManager.buildFullScreenIntentSettingsIntent(context))
                            } catch (_: Exception) {
                                Toast.makeText(context, "يرجى تفعيل إذن الإشعارات بملء الشاشة من إعدادات التطبيق", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
            }

            item {
                SettingsClickableCard(
                    title = "تجربة إشعار وقت الصلاة الآن",
                    subtitle = "تأكد من وصول التنبيه وصوت الأذان بشكل سليم",
                    icon = Icons.Default.NotificationsActive,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !PrayerNotificationManager.hasNotificationPermission(context)
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            PrayerAlarmScheduler.scheduleAllPrayers(context, appPreferences)
                            PrayerNotificationManager.showPrayerNotification(
                                context = context,
                                prayer = PrayerName.DHUHR,
                                cityName = selectedCityName,
                                mode = NotificationMode.ADHAN
                            )
                            Toast.makeText(context, "تم إرسال إشعار تجريبي وجدولة الصلوات ✓", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            item {
                SettingsClickableCard(
                    title = "وقت متابعة «هل صليت؟»",
                    subtitle = "بعد $followUpDelay دقيقة من الأذان",
                    icon = Icons.Default.Alarm,
                    onClick = { showDelayDialog = true }
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader("المظهر والتخصيص")
            }

            item {
                SettingsSwitchCard(
                    title = "الوضع الليلي الهادئ",
                    subtitle = if (isDarkMode) "مُفعّل لراحة العين ليلاً" else "الوضع الفاتح الدافئ المتناغم مع الشعار",
                    icon = Icons.Default.DarkMode,
                    checked = isDarkMode,
                    onCheckedChange = { enabled ->
                        onDarkModeChanged(enabled)
                    }
                )
            }

            item {
                SettingsClickableCard(
                    title = "اسم المستخدم",
                    subtitle = if (userName.isBlank()) "غير محدد" else userName,
                    icon = Icons.Default.Person,
                    onClick = { showNameDialog = true }
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "تعديل التاريخ الهجري",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${if (hijriAdjustment > 0) "+$hijriAdjustment" else "$hijriAdjustment"} يوم",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton(
                                onClick = {
                                    if (hijriAdjustment > -2) {
                                        hijriAdjustment--
                                        appPreferences.hijriAdjustment = hijriAdjustment
                                        onDataUpdated()
                                    }
                                }
                            ) {
                                Text("-", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalIconButton(
                                onClick = {
                                    if (hijriAdjustment < 2) {
                                        hijriAdjustment++
                                        appPreferences.hijriAdjustment = hijriAdjustment
                                        onDataUpdated()
                                    }
                                }
                            ) {
                                Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader("التحديث التلقائي للمحتوى")
            }

            item {
                SettingsClickableCard(
                    title = "المزامنة الصامتة للمحتوى (أحاديث وتنبيهات)",
                    subtitle = if (syncState.isSyncing) {
                        "جاري التحديث في الخلفية..."
                    } else if (contentSyncUrl.isNotBlank()) {
                        "متصل • إصدار المحتوى ${syncState.contentVersion} • اضغط للتحقق الآن"
                    } else {
                        "الإصدار ${com.example.BuildConfig.VERSION_NAME} • اضغط لربط رابط التحديث التلقائي"
                    },
                    icon = Icons.Default.Sync,
                    onClick = {
                        if (contentSyncUrl.isBlank()) {
                            showSyncUrlDialog = true
                        } else {
                            coroutineScope.launch {
                                val updated = com.example.data.sync.RemoteContentSyncManager.syncSilently(context, force = true)
                                Toast.makeText(
                                    context,
                                    if (updated) "تم تحديث المحتوى بنجاح في الخلفية ✓" else "أنت على أحدث إصدار متاح حاليًا",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                )
            }

            item {
                SettingsClickableCard(
                    title = "رابط ملف التحديثات (tazkeer_content.json)",
                    subtitle = if (contentSyncUrl.isBlank()) "غير مربوط بعد (يعمل بالمحتوى المدمج أوفلاين)" else contentSyncUrl,
                    icon = Icons.Default.CloudSync,
                    onClick = { showSyncUrlDialog = true }
                )
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                com.example.ui.components.YouTubeChannelBannerCard()
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                BotanicalDivider()
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FloralWreathLogo(size = 76.dp, showSubtitle = false)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "تذكير • الإصدار ${com.example.BuildConfig.VERSION_NAME} • تطبيق إسلامي شامل بدون إعلانات أو تسجيل دخول، تُحفظ كافة عباداتك على هاتفك فقط.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }

    // City Selection Dialog
    if (showCityDialog) {
        var query by remember { mutableStateOf("") }
        val filtered = remember(query) {
            if (query.isBlank()) CityData.CITIES
            else CityData.CITIES.filter {
                it.nameArabic.contains(query.trim()) ||
                    it.countryArabic.contains(query.trim()) ||
                    it.nameEnglish.contains(query.trim(), ignoreCase = true)
            }
        }

        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text("اختر المدينة", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.height(350.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("بحث عن مدينة أو دولة...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filtered) { city ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCityName = city.nameArabic
                                        selectedMethod = city.defaultMethod
                                        appPreferences.selectedCityName = city.nameArabic
                                        appPreferences.customLatitude = city.latitude
                                        appPreferences.customLongitude = city.longitude
                                        appPreferences.timezoneOffset = city.timezoneOffsetHours
                                        appPreferences.calculationMethod = city.defaultMethod
                                        showCityDialog = false
                                        onDataUpdated()
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(city.nameArabic, fontWeight = FontWeight.SemiBold)
                                Text(city.countryArabic, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCityDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (showMethodDialog) {
        AlertDialog(
            onDismissRequest = { showMethodDialog = false },
            title = { Text("طريقة الحساب", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn {
                    items(CalculationMethod.entries) { method ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedMethod = method
                                    appPreferences.calculationMethod = method
                                    showMethodDialog = false
                                    onDataUpdated()
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(method.titleArabic, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            if (method == selectedMethod) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMethodDialog = false }) { Text("إغلاق") } }
        )
    }

    if (showSchoolDialog) {
        AlertDialog(
            onDismissRequest = { showSchoolDialog = false },
            title = { Text("مذهب حساب العصر", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    JuristicSchool.entries.forEach { school ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSchool = school
                                    appPreferences.juristicSchool = school
                                    showSchoolDialog = false
                                    onDataUpdated()
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(school.titleArabic, style = MaterialTheme.typography.bodyMedium)
                            if (school == selectedSchool) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSchoolDialog = false }) { Text("إغلاق") } }
        )
    }

    if (showMuezzinDialog) {
        AlertDialog(
            onDismissRequest = {
                audioManager.stopAdhan()
                showMuezzinDialog = false
            },
            title = { Text("صوت المؤذن", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn {
                    items(AdhanMuezzin.entries) { muezzin ->
                        val isSelected = muezzin == selectedMuezzin
                        val isThisPlaying = isPlaying && playingMuezzin == muezzin
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedMuezzin = muezzin
                                    appPreferences.adhanMuezzin = muezzin
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = muezzin.nameArabic,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(muezzin.reciterName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            IconButton(onClick = {
                                if (isThisPlaying) audioManager.stopAdhan()
                                else audioManager.playAdhan(muezzin)
                            }) {
                                Icon(
                                    imageVector = if (isThisPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = "تشغيل"
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    audioManager.stopAdhan()
                    showMuezzinDialog = false
                    onDataUpdated()
                }) { Text("حفظ") }
            }
        )
    }

    if (showDelayDialog) {
        val options = listOf(5, 10, 15, 20, 30)
        AlertDialog(
            onDismissRequest = { showDelayDialog = false },
            title = { Text("تأخير سؤال «هل صليت؟»", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("كم دقيقة بعد الأذان تود أن نذكّرك بمتابعة الفريضة؟", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(12.dp))
                    options.forEach { mins ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    followUpDelay = mins
                                    appPreferences.followUpDelayMinutes = mins
                                    showDelayDialog = false
                                    onDataUpdated()
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("بعد $mins دقيقة من الأذان")
                            if (mins == followUpDelay) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDelayDialog = false }) { Text("إغلاق") } }
        )
    }

    if (showNameDialog) {
        var tempName by remember { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("تعديل الاسم", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    label = { Text("اسمك الكريم") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    userName = tempName.trim()
                    appPreferences.userName = userName
                    showNameDialog = false
                    onDataUpdated()
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showSyncUrlDialog) {
        var tempUrl by remember { mutableStateOf(contentSyncUrl) }
        var urlError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showSyncUrlDialog = false },
            title = {
                Text(
                    text = "رابط التحديث الصامت للمحتوى",
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "أدخل رابط HTTPS مباشر لملف tazkeer_content.json (مثل رابط GitHub Raw) ليتم تحديث الأحاديث والآيات والتنبيهات تلقائيًا في الخلفية عند فتح التطبيق.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                    OutlinedTextField(
                        value = tempUrl,
                        onValueChange = {
                            tempUrl = it
                            urlError = null
                        },
                        label = { Text("رابط HTTPS لملف JSON") },
                        placeholder = { Text("https://raw.githubusercontent.com/.../tazkeer_content.json") },
                        singleLine = true,
                        isError = urlError != null,
                        supportingText = urlError?.let { err -> { Text(err) } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_url_input")
                    )
                    if (contentSyncUrl.isNotBlank()) {
                        TextButton(
                            onClick = {
                                contentSyncUrl = ""
                                appPreferences.contentSyncUrl = ""
                                showSyncUrlDialog = false
                                Toast.makeText(
                                    context,
                                    "تم إيقاف الرابط والعودة للمحتوى المدمج أوفلاين",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("clear_sync_url_button")
                        ) {
                            Text("إلغاء الربط (وضع أوفلاين فقط)")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = tempUrl.trim()
                        if (trimmed.isBlank()) {
                            contentSyncUrl = ""
                            appPreferences.contentSyncUrl = ""
                            showSyncUrlDialog = false
                        } else if (!RemoteContentSyncManager.isSafeHttpsUrl(trimmed)) {
                            urlError = "يجب أن يبدأ الرابط بـ https:// وبدون مسافات"
                        } else {
                            contentSyncUrl = trimmed
                            appPreferences.contentSyncUrl = trimmed
                            showSyncUrlDialog = false
                            coroutineScope.launch {
                                val updated = RemoteContentSyncManager.syncSilently(context, force = true)
                                Toast.makeText(
                                    context,
                                    if (updated) "تم ربط الرابط ومزامنة المحتوى بنجاح ✓"
                                    else "تم حفظ الرابط، وستتم المزامنة تلقائيًا عند توفر الملف",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.testTag("save_sync_url_button")
                ) {
                    Text("حفظ ومزامنة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSyncUrlDialog = false }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontFamily = CairoFontFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

@Composable
private fun SettingsClickableCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Icon(
                Icons.Default.ChevronLeft,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag("switch_$title")
            )
        }
    }
}

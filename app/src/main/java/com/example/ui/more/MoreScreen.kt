package com.example.ui.more

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.adhkar.NamesOfAllahData
import com.example.data.local.AppPreferences
import com.example.data.prayer.PrayerCalculationEngine
import com.example.ui.components.BotanicalDivider
import com.example.ui.components.FloralWreathLogo
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import java.time.LocalDate
import kotlin.math.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    appPreferences: AppPreferences,
    onOpenSettings: () -> Unit,
    onSubToolVisibilityChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTool by remember { mutableStateOf<String?>(null) } // "QIBLA", "NAMES", "CALENDAR"

    LaunchedEffect(activeSubTool) {
        onSubToolVisibilityChanged(activeSubTool != null)
    }

    DisposableEffect(Unit) {
        onDispose { onSubToolVisibilityChanged(false) }
    }

    when (activeSubTool) {
        "HADITH" -> HadithLibrarySubScreen(onBack = { activeSubTool = null })
        "QIBLA" -> QiblaCompassView(
            cityName = appPreferences.selectedCityName,
            userLat = appPreferences.customLatitude,
            userLng = appPreferences.customLongitude,
            onBack = { activeSubTool = null }
        )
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
                TopAppBar(
                    title = {
                        Text(
                            text = "الخدمات والمزايا الإسلامية",
                            fontFamily = CairoFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                ) {
                    item {
                        ToolItemCard(
                            title = "موسوعة الأحاديث النبوية الشريفة",
                            subtitle = "أحاديث صحيحة مع البحث الفوري والتصنيف والشرح والمشاركة",
                            icon = Icons.Default.MenuBook,
                            tag = "more_hadith_card",
                            onClick = { activeSubTool = "HADITH" }
                        )
                    }

                    item {
                        ToolItemCard(
                            title = "بوصلة اتجاه القبلة",
                            subtitle = "تحديد اتجاه الكعبة المشرفة بمستشعر البوصلة والزاوية الفلكية",
                            icon = Icons.Default.Explore,
                            tag = "more_qibla_card",
                            onClick = { activeSubTool = "QIBLA" }
                        )
                    }

                    item {
                        ToolItemCard(
                            title = "أسماء الله الحسنى",
                            subtitle = "٩٩ اسماً كاملاً بالتشكيل مع المعاني الجليلة والبحث السريع",
                            icon = Icons.Default.AutoAwesome,
                            tag = "more_names_card",
                            onClick = { activeSubTool = "NAMES" }
                        )
                    }

                    item {
                        ToolItemCard(
                            title = "المناسبات والتقويم الهجري",
                            subtitle = "التاريخ الهجري اليوم ومواعيد رمضان والأعياد وعاشوراء",
                            icon = Icons.Default.Event,
                            tag = "more_calendar_card",
                            onClick = { activeSubTool = "CALENDAR" }
                        )
                    }

                    item {
                        ToolItemCard(
                            title = "الإعدادات وضبط المواقيت والأذان",
                            subtitle = "المدينة، GPS، صوت المؤذن، طريقة الحساب، والوضع الليلي",
                            icon = Icons.Default.Settings,
                            tag = "more_settings_card",
                            onClick = onOpenSettings
                        )
                    }

                    item {
                        com.example.ui.components.YouTubeChannelBannerCard()
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        BotanicalDivider()
                        Spacer(modifier = Modifier.height(10.dp))
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FloralWreathLogo(size = 86.dp, showSubtitle = true)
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
private fun HadithLibrarySubScreen(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "موسوعة الأحاديث النبوية",
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "بحث فوري بدون تشكيل • أحاديث صحيحة وموثقة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(top = 6.dp)
        ) {
            com.example.ui.components.SearchableHadithListContent()
        }
    }
}

@Composable
private fun ToolItemCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QiblaCompassView(
    cityName: String,
    userLat: Double,
    userLng: Double,
    onBack: () -> Unit,
    showBackButton: Boolean = true
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    var azimuth by remember { mutableStateOf(0f) }
    var hasCompassSensor by remember { mutableStateOf(true) }

    val kaabaLat = 21.4225
    val kaabaLng = 39.8262
    val qiblaBearing = remember(userLat, userLng) {
        val lat1 = Math.toRadians(userLat)
        val lat2 = Math.toRadians(kaabaLat)
        val dLng = Math.toRadians(kaabaLng - userLng)
        val y = sin(dLng)
        val x = cos(lat1) * tan(lat2) - sin(lat1) * cos(dLng)
        var b = Math.toDegrees(atan2(y, x))
        if (b < 0) b += 360.0
        b.toFloat()
    }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        var gravity: FloatArray? = null
        var geomagnetic: FloatArray? = null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null) return
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        val rotationMatrix = FloatArray(9)
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        val orientation = FloatArray(3)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        var deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                        if (deg < 0) deg += 360f
                        azimuth = deg
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        gravity = event.values.clone()
                        updateFromAccelMag()
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        geomagnetic = event.values.clone()
                        updateFromAccelMag()
                    }
                }
            }

            private fun updateFromAccelMag() {
                val g = gravity ?: return
                val m = geomagnetic ?: return
                val r = FloatArray(9)
                val i = FloatArray(9)
                if (SensorManager.getRotationMatrix(r, i, g, m)) {
                    val orientation = FloatArray(3)
                    SensorManager.getOrientation(r, orientation)
                    var deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                    if (deg < 0) deg += 360f
                    azimuth = deg
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else if (accelSensor != null && magSensor != null) {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            hasCompassSensor = false
        }

        onDispose { sensorManager?.unregisterListener(listener) }
    }

    val diffRaw = ((qiblaBearing - azimuth + 540f) % 360f) - 180f
    val isAligned = hasCompassSensor && abs(diffRaw) <= 8f
    val ringAccent = MaterialTheme.colorScheme.secondary

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (showBackButton) {
                TopAppBar(
                    title = { Text("بوصلة القبلة", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "اتجاه القبلة من $cityName: ${qiblaBearing.toInt()}°",
                fontFamily = CairoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasCompassSensor) "ضع الهاتف بشكل أفقي وقم بتدويره حتى يتجه السهم نحو الكعبة"
                else "الجهاز لا يحتوي على مستشعر بوصلة مغناطيسية — الزاوية المحسوبة ${qiblaBearing.toInt()}° من الشمال",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (isAligned) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondary
                ) {
                    Text(
                        text = "✓ أنت الآن متجه نحو القبلة المشرفة",
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            val needleRotation = if (hasCompassSensor) qiblaBearing - azimuth else qiblaBearing
            Box(
                modifier = Modifier
                    .size(264.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = if (isAligned) 4.dp else 3.dp,
                        color = if (isAligned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    drawCircle(color = ringAccent.copy(alpha = 0.14f), radius = size.minDimension / 2f)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(needleRotation),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxHeight().padding(vertical = 20.dp)
                    ) {
                        Text(text = "🕋", fontSize = 34.sp)
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(62.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (isAligned) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.primary
                                )
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
            BotanicalDivider()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NamesOfAllahView(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    val filteredNames = remember(searchQuery) {
        if (searchQuery.isBlank()) NamesOfAllahData.ALL_99_NAMES
        else NamesOfAllahData.ALL_99_NAMES.filter {
            it.arabicName.contains(searchQuery.trim()) ||
                it.meaning.contains(searchQuery.trim()) ||
                it.number.toString() == searchQuery.trim()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("أسماء الله الحسنى", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                        Text(
                            text = "٩٩ اسماً • من أحصاها دخل الجنة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 14.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث في أسماء الله الحسنى أو معانيها...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredNames, key = { it.number }) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${item.number}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = item.arabicName,
                                fontFamily = AmiriFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.meaning,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IslamicCalendarView(
    hijriAdjustment: Int,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val todayHijri = remember(hijriAdjustment) {
        PrayerCalculationEngine.getHijriDate(LocalDate.now(), hijriAdjustment)
    }
    val nextHijriYear = todayHijri.year + 1

    val events = remember(todayHijri.year) {
        listOf(
            Triple("رأس السنة الهجرية", "١ محرم $nextHijriYear هـ", "بداية العام الهجري الجديد وبداية هجرة المصطفى ﷺ 🌙"),
            Triple("يوم عاشوراء", "١٠ محرم $nextHijriYear هـ", "صيامه يكفر سنة ماضية - صحيح مسلم 🌊"),
            Triple("الأيام البيض (كل شهر هجري)", "١٣ و ١٤ و ١٥ من كل شهر", "صيام ثلاثة أيام من كل شهر كصيام الدهر ✨"),
            Triple("بداية شهر رمضان المبارك", "١ رمضان ${todayHijri.year} هـ", "شهر الصيام والقرآن والرحمة والغفران 🌙"),
            Triple("ليلة القدر (العشر الأواخر)", "٢١ - ٢٩ رمضان", "خير من ألف شهر، تنزل الملائكة والروح فيها ✨"),
            Triple("عيد الفطر المبارك", "١ شوال", "يوم الجائزة والفرح وإتمام الصيام 🎉"),
            Triple("يوم عرفة المبارك", "٩ ذو الحجة", "خير يوم طلعت عليه الشمس، صيامه يكفر سنتين 🕋"),
            Triple("عيد الأضحى المبارك", "١٠ ذو الحجة", "يوم النحر والتقرب إلى الله بالأضاحي 🐑")
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("التقويم والمناسبات الهجرية", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "التاريخ الهجري اليوم",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${todayHijri.day} ${todayHijri.monthNameArabic} ${todayHijri.year} هـ",
                            fontFamily = AmiriFontFamily,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            items(events) { (name, date, desc) ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = date,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

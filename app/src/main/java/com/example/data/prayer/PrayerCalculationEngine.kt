package com.example.data.prayer

import com.example.data.model.CalculationMethod
import com.example.data.model.JuristicSchool
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.*

object PrayerCalculationEngine {

    data class CalculatedDayTimes(
        val fajr: LocalTime,
        val sunrise: LocalTime,
        val dhuhr: LocalTime,
        val asr: LocalTime,
        val maghrib: LocalTime,
        val isha: LocalTime,
        val midnight: LocalTime,
        val lastThirdOfNight: LocalTime
    )

    fun calculateTimes(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        timezoneOffsetHours: Double,
        method: CalculationMethod = CalculationMethod.EGYPTIAN,
        school: JuristicSchool = JuristicSchool.SHAFI,
        fajrAdjustmentMins: Int = 0,
        sunriseAdjustmentMins: Int = 0,
        dhuhrAdjustmentMins: Int = 0,
        asrAdjustmentMins: Int = 0,
        maghribAdjustmentMins: Int = 0,
        ishaAdjustmentMins: Int = 0
    ): CalculatedDayTimes {
        // Compute solar parameters at local solar noon for maximum astronomical precision
        val julianDate = getJulianDate(date.year, date.monthValue, date.dayOfMonth)
        val d = julianDate - 2451545.0 + 0.5 - (longitude / 360.0)

        // Mean anomaly of the sun (degrees)
        val g = fixAngle(357.529 + 0.98560028 * d)
        // Mean longitude of the sun (degrees)
        val q = fixAngle(280.459 + 0.98564736 * d)
        // Geocentric apparent ecliptic longitude (degrees)
        val l = fixAngle(q + 1.915 * sin(Math.toRadians(g)) + 0.020 * sin(Math.toRadians(2.0 * g)))

        // Mean obliquity of the ecliptic (degrees)
        val e = 23.439 - 0.00000036 * d
        // Sun's declination (degrees)
        val sinD = sin(Math.toRadians(e)) * sin(Math.toRadians(l))
        val dSun = Math.toDegrees(asin(sinD.coerceIn(-1.0, 1.0)))

        // Right ascension (hours)
        val ra = fixHour(
            Math.toDegrees(
                atan2(cos(Math.toRadians(e)) * sin(Math.toRadians(l)), cos(Math.toRadians(l)))
            ) / 15.0
        )

        // Equation of time (in hours, properly wrapped to [-12, +12])
        val eqT = fixHour((q / 15.0) - ra + 12.0) - 12.0

        // Solar Noon (Dhuhr) in local standard/DST hours
        val noon = fixHour(12.0 + timezoneOffsetHours - (longitude / 15.0) - eqT)

        // Sunrise and Sunset angle (0.8333 deg standard refraction + solar radius)
        val sunAlt = 0.8333
        val sunriseHourAngle = calculateHourAngle(-sunAlt, latitude, dSun)
        val sunriseHours = if (sunriseHourAngle != null) noon - sunriseHourAngle else noon - 6.0
        val sunsetHours = if (sunriseHourAngle != null) noon + sunriseHourAngle else noon + 6.0

        // Fajr
        val fajrHourAngle = calculateHourAngle(-method.fajrAngle, latitude, dSun)
        val fajrHours = if (fajrHourAngle != null) noon - fajrHourAngle else sunriseHours - 1.5

        // Asr
        val asrAngle = calculateAsrAngle(school.shadowMultiplier, latitude, dSun)
        val asrHourAngle = calculateHourAngle(asrAngle, latitude, dSun)
        val asrHours = if (asrHourAngle != null) noon + asrHourAngle else noon + 3.0

        // Maghrib (at sunset)
        val maghribHours = sunsetHours

        // Isha
        val ishaHours = if (method == CalculationMethod.UMM_AL_QURA) {
            maghribHours + 1.5 // 90 mins after Maghrib
        } else {
            val ishaHourAngle = calculateHourAngle(-method.ishaAngle, latitude, dSun)
            if (ishaHourAngle != null) noon + ishaHourAngle else sunsetHours + 1.5
        }

        // Night calculations (Islamic Midnight & Last Third of Night: sunset to Fajr)
        val nightDuration = fixHour(fajrHours + 24.0 - sunsetHours)
        val midnightHours = fixHour(sunsetHours + nightDuration / 2.0)
        val lastThirdHours = fixHour(sunsetHours + (nightDuration * 2.0 / 3.0))

        val fajrTime = hoursToLocalTime(fajrHours).plusMinutes(fajrAdjustmentMins.toLong())
        val sunriseTime = hoursToLocalTime(sunriseHours).plusMinutes(sunriseAdjustmentMins.toLong())
        val dhuhrTime = hoursToLocalTime(noon).plusMinutes(dhuhrAdjustmentMins.toLong())
        val asrTime = hoursToLocalTime(asrHours).plusMinutes(asrAdjustmentMins.toLong())
        val maghribTime = hoursToLocalTime(maghribHours).plusMinutes(maghribAdjustmentMins.toLong())
        val ishaTime = hoursToLocalTime(ishaHours).plusMinutes(ishaAdjustmentMins.toLong())
        val midnightTime = hoursToLocalTime(midnightHours)
        val lastThirdTime = hoursToLocalTime(lastThirdHours)

        return CalculatedDayTimes(
            fajr = fajrTime,
            sunrise = sunriseTime,
            dhuhr = dhuhrTime,
            asr = asrTime,
            maghrib = maghribTime,
            isha = ishaTime,
            midnight = midnightTime,
            lastThirdOfNight = lastThirdTime
        )
    }

    private fun calculateHourAngle(alpha: Double, latitude: Double, declination: Double): Double? {
        val latRad = Math.toRadians(latitude)
        val decRad = Math.toRadians(declination)
        val altRad = Math.toRadians(alpha)

        val denom = cos(latRad) * cos(decRad)
        if (abs(denom) < 1e-9) return null
        val cosH = (sin(altRad) - sin(latRad) * sin(decRad)) / denom
        return if (cosH in -1.0..1.0) {
            Math.toDegrees(acos(cosH)) / 15.0
        } else {
            null
        }
    }

    private fun calculateAsrAngle(shadowMultiplier: Double, latitude: Double, declination: Double): Double {
        val latMinusDec = abs(latitude - declination)
        val d = shadowMultiplier + tan(Math.toRadians(latMinusDec))
        return Math.toDegrees(atan(1.0 / d))
    }

    private fun getJulianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun fixHour(h: Double): Double {
        var res = h - 24.0 * floor(h / 24.0)
        if (res < 0) res += 24.0
        return res
    }

    private fun fixAngle(a: Double): Double {
        var res = a - 360.0 * floor(a / 360.0)
        if (res < 0) res += 360.0
        return res
    }

    private fun hoursToLocalTime(hours: Double): LocalTime {
        val fixed = fixHour(hours)
        val totalMinutes = (fixed * 60.0).roundToInt() % (24 * 60)
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return LocalTime.of(h, m, 0)
    }

    // Hijri date conversion using official Umm al-Qura calendar (java.time.chrono.HijrahDate)
    // with accurate rounded Julian Day tabular fallback for API < 26
    data class HijriDate(
        val day: Int,
        val month: Int,
        val year: Int,
        val monthNameArabic: String
    )

    private val HIJRI_MONTHS = listOf(
        "محرّم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوّال", "ذو القعدة", "ذو الحجة"
    )

    fun getHijriDate(gregorianDate: LocalDate, dayAdjustment: Int = 0): HijriDate {
        val adjusted = gregorianDate.plusDays(dayAdjustment.toLong())

        // Primary: Official Umm al-Qura Hijri Calendar built into java.time (Android 8.0+ / JVM)
        try {
            val hijrah = java.time.chrono.HijrahDate.from(adjusted)
            val year = hijrah.get(java.time.temporal.ChronoField.YEAR_OF_ERA)
            val month = hijrah.get(java.time.temporal.ChronoField.MONTH_OF_YEAR).coerceIn(1, 12)
            val day = hijrah.get(java.time.temporal.ChronoField.DAY_OF_MONTH).coerceIn(1, 30)
            return HijriDate(
                day = day,
                month = month,
                year = year,
                monthNameArabic = HIJRI_MONTHS[month - 1]
            )
        } catch (_: Throwable) {
            // Fallback for older devices outside HijrahDate supported range
        }

        // Fixed Civil/Tabular Julian Day conversion (add 0.5 before floor/int so midday aligns cleanly)
        val jd = floor(getJulianDate(adjusted.year, adjusted.monthValue, adjusted.dayOfMonth) + 0.5).toInt()
        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        val l1 = l - 10631 * n + 354
        val j = ((10985 - l1) / 5316) * ((50 * l1) / 17719) + (l1 / 5670) * ((43 * l1) / 15238)
        val l2 = l1 - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val month = (24 * l2) / 709
        val day = l2 - (709 * month) / 24
        val year = 30 * n + j - 30

        val validMonth = month.coerceIn(1, 12)
        return HijriDate(
            day = day.coerceIn(1, 30),
            month = validMonth,
            year = year,
            monthNameArabic = HIJRI_MONTHS[validMonth - 1]
        )
    }
}

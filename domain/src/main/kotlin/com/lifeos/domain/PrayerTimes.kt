package com.lifeos.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.*

enum class CalcMethod(val fajrAngle: Double, val ishaAngle: Double, val ishaMinutes: Int? = null) {
    KARACHI(18.0, 18.0), MUSLIM_WORLD_LEAGUE(18.0, 17.0), ISNA(15.0, 15.0),
    EGYPT(19.5, 17.5), UMM_AL_QURA(18.5, 0.0, 90)
}

enum class AsrMethod(val shadowFactor: Int) { STANDARD(1), HANAFI(2) }
enum class HighLatitudeRule { NONE, MIDDLE_OF_NIGHT, SEVENTH_OF_NIGHT, ANGLE_BASED }

data class PrayerConfig(
    val latitude: Double, val longitude: Double,
    val method: CalcMethod = CalcMethod.KARACHI, val asr: AsrMethod = AsrMethod.HANAFI,
    val highLatitude: HighLatitudeRule = HighLatitudeRule.ANGLE_BASED,
    val zone: ZoneId = ZoneId.of("Asia/Dhaka"),
    val adjustments: Map<Prayer, Int> = emptyMap()
)

/** Offline solar-position calculation (the widely used PrayTimes formulas). */
object PrayerCalculator {
    /** Prayers that do not occur (polar day or night) are left out of the result. */
    fun calculate(date: LocalDate, config: PrayerConfig): Map<Prayer, LocalTime> {
        val julian = date.toEpochDay() + 2440587.5 - config.longitude / 360.0
        val offset = config.zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0

        fun sun(fraction: Double): Pair<Double, Double> {
            val d = julian + fraction - 2451545.0
            val g = fix(357.529 + 0.98560028 * d, 360.0)
            val q = fix(280.459 + 0.98564736 * d, 360.0)
            val l = fix(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g), 360.0)
            val e = 23.439 - 0.00000036 * d
            val ra = fix(Math.toDegrees(atan2(dcos(e) * dsin(l), dcos(l))) / 15.0, 24.0)
            val declination = Math.toDegrees(asin(dsin(e) * dsin(l)))
            return declination to (q / 15.0 - ra)
        }

        fun noon(fraction: Double) = fix(12.0 - sun(fraction).second, 24.0)

        /** Hour at which the sun is [angle] degrees below the horizon (negative = above). */
        fun angleTime(angle: Double, fraction: Double, beforeNoon: Boolean): Double {
            val dec = sun(fraction).first
            val x = (-dsin(angle) - dsin(dec) * dsin(config.latitude)) / (dcos(dec) * dcos(config.latitude))
            if (x < -1.0 || x > 1.0) return Double.NaN
            val t = Math.toDegrees(acos(x)) / 15.0
            return noon(fraction) + if (beforeNoon) -t else t
        }

        val asrDec = sun(13.0 / 24).first
        val asrAngle = -Math.toDegrees(atan(1.0 / (config.asr.shadowFactor + tan(Math.toRadians(abs(config.latitude - asrDec))))))

        var fajr = angleTime(config.method.fajrAngle, 5.0 / 24, true)
        val sunrise = angleTime(0.833, 6.0 / 24, true)
        val dhuhr = noon(12.0 / 24)
        val asr = angleTime(asrAngle, 13.0 / 24, false)
        val sunset = angleTime(0.833, 18.0 / 24, false)
        var isha = config.method.ishaMinutes?.let { sunset + it / 60.0 }
            ?: angleTime(config.method.ishaAngle, 18.0 / 24, false)

        if (config.highLatitude != HighLatitudeRule.NONE && !sunrise.isNaN() && !sunset.isNaN()) {
            val night = fix(sunrise - sunset, 24.0)
            fun portion(angle: Double) = night * when (config.highLatitude) {
                HighLatitudeRule.MIDDLE_OF_NIGHT -> 0.5
                HighLatitudeRule.SEVENTH_OF_NIGHT -> 1.0 / 7
                else -> angle / 60.0
            }
            val f = portion(config.method.fajrAngle)
            if (fajr.isNaN() || sunrise - fajr > f) fajr = sunrise - f
            if (config.method.ishaMinutes == null) {
                val i = portion(config.method.ishaAngle)
                if (isha.isNaN() || isha - sunset > i) isha = sunset + i
            }
        }

        return listOf(
            Prayer.FAJR to fajr, Prayer.SUNRISE to sunrise, Prayer.DHUHR to dhuhr,
            Prayer.ASR to asr, Prayer.MAGHRIB to sunset, Prayer.ISHA to isha
        ).filterNot { it.second.isNaN() }.associate { (prayer, hours) ->
            val local = fix(hours + offset - config.longitude / 15.0, 24.0)
            val minutes = (local * 60).roundToInt() + (config.adjustments[prayer] ?: 0)
            val wrapped = Math.floorMod(minutes, 1440)
            prayer to LocalTime.of(wrapped / 60, wrapped % 60)
        }
    }

    private fun fix(v: Double, mod: Double) = (v % mod + mod) % mod
    private fun dsin(d: Double) = sin(Math.toRadians(d))
    private fun dcos(d: Double) = cos(Math.toRadians(d))
}

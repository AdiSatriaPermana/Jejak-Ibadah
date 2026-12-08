@file:OptIn(kotlin.time.ExperimentalTime::class)

package lat.pam.jejakibadah.domain

import android.content.Context
import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import lat.pam.jejakibadah.data.local.SalatPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class JadwalSalatHarian(
    val subuh: String,
    val imsak: String,
    val terbit: String,
    val duha: String,
    val zuhur: String,
    val asar: String,
    val magrib: String,
    val isya: String,
    val subuhMillis: Long = 0L,
    val zuhurMillis: Long = 0L,
    val asarMillis: Long = 0L,
    val magribMillis: Long = 0L,
    val isyaMillis: Long = 0L,
) {
    companion object {
        val CONTOH = JadwalSalatHarian("04:08", "03:58", "05:24", "05:52", "11:44", "15:12", "17:52", "19:04")
    }
}

object PrayerTimeCalculator {

    private val zonaWaktu = TimeZone.getDefault()
    private val formatJam = SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID")).apply {
        timeZone = zonaWaktu
    }

    fun hitungJadwal(
        latitude: Double,
        longitude: Double,
        metodeSalat: String = "KEMENAG_RI",
        ihtiyatiMenit: Int = 2,
        tanggal: Calendar = Calendar.getInstance(zonaWaktu)
    ): JadwalSalatHarian {
        val coordinates = Coordinates(latitude, longitude)
        val dateComponents = DateComponents(
            tanggal.get(Calendar.YEAR),
            tanggal.get(Calendar.MONTH) + 1,
            tanggal.get(Calendar.DAY_OF_MONTH)
        )

        val params = when (metodeSalat.uppercase()) {
            "KEMENAG_RI", "SINGAPORE" -> CalculationMethod.SINGAPORE.parameters.copy(
                fajrAngle = 20.0,
                ishaAngle = 18.0,
                madhab = Madhab.SHAFI
            )
            "MWL" -> CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters.copy(madhab = Madhab.SHAFI)
            "UMM_AL_QURA" -> CalculationMethod.UMM_AL_QURA.parameters.copy(madhab = Madhab.SHAFI)
            "ISNA" -> CalculationMethod.NORTH_AMERICA.parameters.copy(madhab = Madhab.SHAFI)
            "EGYPTIAN" -> CalculationMethod.EGYPTIAN.parameters.copy(madhab = Madhab.SHAFI)
            else -> CalculationMethod.SINGAPORE.parameters.copy(
                fajrAngle = 20.0,
                ishaAngle = 18.0,
                madhab = Madhab.SHAFI
            )
        }

        val prayerTimes = PrayerTimes(coordinates, dateComponents, params)
        val ihtiyatiMillis = ihtiyatiMenit * 60_000L

        val subuhMillis = prayerTimes.fajr.toEpochMilliseconds() + ihtiyatiMillis
        val terbitMillis = prayerTimes.sunrise.toEpochMilliseconds()
        val imsakMillis = subuhMillis - (10 * 60_000L)
        val duhaMillis = terbitMillis + (20 * 60_000L)
        val zuhurMillis = prayerTimes.dhuhr.toEpochMilliseconds() + ihtiyatiMillis
        val asarMillis = prayerTimes.asr.toEpochMilliseconds() + ihtiyatiMillis
        val magribMillis = prayerTimes.maghrib.toEpochMilliseconds() + ihtiyatiMillis
        val isyaMillis = prayerTimes.isha.toEpochMilliseconds() + ihtiyatiMillis

        return JadwalSalatHarian(
            subuh = formatJam.format(Date(subuhMillis)),
            imsak = formatJam.format(Date(imsakMillis)),
            terbit = formatJam.format(Date(terbitMillis)),
            duha = formatJam.format(Date(duhaMillis)),
            zuhur = formatJam.format(Date(zuhurMillis)),
            asar = formatJam.format(Date(asarMillis)),
            magrib = formatJam.format(Date(magribMillis)),
            isya = formatJam.format(Date(isyaMillis)),
            subuhMillis = subuhMillis,
            zuhurMillis = zuhurMillis,
            asarMillis = asarMillis,
            magribMillis = magribMillis,
            isyaMillis = isyaMillis
        )
    }

    fun salatBerikutnya(jadwal: JadwalSalatHarian, waktuSekarang: Long = System.currentTimeMillis()): Pair<String, Long> {
        val daftarSalat = listOf(
            "Subuh" to jadwal.subuhMillis,
            "Zuhur" to jadwal.zuhurMillis,
            "Asar" to jadwal.asarMillis,
            "Magrib" to jadwal.magribMillis,
            "Isya" to jadwal.isyaMillis
        )

        for ((nama, waktuMillis) in daftarSalat) {
            if (waktuMillis > waktuSekarang) {
                return nama to (waktuMillis - waktuSekarang)
            }
        }

        val subuhBesokMillis = jadwal.subuhMillis + (24 * 60 * 60_000L)
        val sisa = (subuhBesokMillis - waktuSekarang).coerceAtLeast(0L)
        return "Subuh" to sisa
    }

    fun namaKotaAktif(context: Context? = null): String {
        return if (context != null) {
            SalatPreferences(context).getNamaKotaSync()
        } else {
            "Bandung, ID"
        }
    }
}
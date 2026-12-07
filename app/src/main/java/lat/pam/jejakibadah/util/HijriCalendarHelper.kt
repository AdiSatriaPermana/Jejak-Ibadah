package lat.pam.jejakibadah.util

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit

data class HijriDateInfo(
    val day: Int,
    val month: Int,
    val monthName: String,
    val year: Int,
    val formattedFull: String,
    val isAyyamulBidh: Boolean
)

object HijriCalendarHelper {

    private val HIJRI_MONTHS = listOf(
        "Muharram", "Safar", "Rabiul Awal", "Rabiul Akhir",
        "Jumadil Awal", "Jumadil Akhir", "Rajab", "Sya'ban",
        "Ramadan", "Syawal", "Zulkaidah", "Zulhijah"
    )

    /**
     * @param date Tanggal Masehi yang ingin dikonversi (default: hari ini)
     * @param correctionDays Koreksi tanggal Hijriah dari UserPreferencesRepository (-2 s.d. +2)
     */
    fun toHijri(
        date: LocalDate = LocalDate.now(),
        correctionDays: Int = 0
    ): HijriDateInfo {
        val adjustedGregorian = date.plusDays(correctionDays.toLong())
        val hijrahDate = HijrahDate.from(adjustedGregorian)

        val day = hijrahDate.get(ChronoField.DAY_OF_MONTH)
        val month = hijrahDate.get(ChronoField.MONTH_OF_YEAR)
        val year = hijrahDate.get(ChronoField.YEAR)
        val monthName = HIJRI_MONTHS.getOrElse(month - 1) { "" }

        return HijriDateInfo(
            day = day,
            month = month,
            monthName = monthName,
            year = year,
            formattedFull = "$day $monthName $year H",
            isAyyamulBidh = day in listOf(13, 14, 15)
        )
    }

    /** Menghasilkan daftar 7 hari (Minggu - Sabtu) untuk strip kalender mingguan di KiblatScreen */
    fun getWeekStrip(
        weekOffset: Int = 0,
        correctionDays: Int = 0
    ): List<Pair<LocalDate, HijriDateInfo>> {
        val today = LocalDate.now().plusWeeks(weekOffset.toLong())
        // Mulai dari hari Minggu (dayOfWeek.value % 7 = 0 untuk Minggu)
        val daysFromSunday = today.dayOfWeek.value % 7
        val startOfWeek = today.minusDays(daysFromSunday.toLong())

        return (0 until 7).map { i ->
            val currentGregorian = startOfWeek.plusDays(i.toLong())
            currentGregorian to toHijri(currentGregorian, correctionDays)
        }
    }
}
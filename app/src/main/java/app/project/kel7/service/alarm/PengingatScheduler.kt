package app.project.kel7.service.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.project.kel7.data.preferences.UserPreferencesRepository
import app.project.kel7.util.HariBesarIslam
import app.project.kel7.util.HijriCalendarHelper
import app.project.kel7.util.JenisHariBesar
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Scheduler notifikasi pengingat puasa sunnah & hari besar Islam (Fase 3).
 *
 * Menyalin pola [AzanAlarmScheduler]: alarm `setExactAndAllowWhileIdle` dengan
 * fallback inexact saat izin SCHEDULE_EXACT_ALARM dicabut. Setiap panggilan
 * [jadwalkanSemua] menyetel ulang seluruh jendela [JENDELA_HARI] hari ke depan
 * dengan FLAG_UPDATE_CURRENT — aman dipanggil berulang dari izin selesai,
 * kalibrasi GPS, boot, dan setiap kali notifikasi berbunyi.
 *
 * Waktu kirim (satu alarm per kejadian, kode request unik per jenis+tanggal):
 *  - Puasa sunnah (tanggal tetap & berulang) → H-1 pukul 18:00 ("Besok Puasa …")
 *  - Hari besar Islam                        → hari-H pukul 05:30 ("Hari Ini …")
 *
 * Sakelar "Pengingat Puasa Sunnah" (ThemeSection → SalatPreferences.KEY_PUASA)
 * TIDAK mempengaruhi penjadwalan — hanya dibaca saat notifikasi dikirim oleh
 * [PengingatReceiver], sehingga perubahan pengaturan langsung berlaku.
 */
class PengingatScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** Baca koreksi Hijriah (DataStore) lalu jadwalkan jendela 60 hari ke depan. */
    suspend fun jadwalkanSemua() {
        val koreksi = UserPreferencesRepository(context).hijriCorrection.first()
        jadwalkanSemua(koreksi)
    }

    /**
     * Versi sinkron bila koreksi Hijriah sudah diketahui pemanggil.
     * @param correctionDays Koreksi dari UserPreferencesRepository (-1 s.d. +1 hari)
     */
    fun jadwalkanSemua(correctionDays: Int) {
        val zone = ZoneId.systemDefault()
        val formatterMasehi =
            DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID"))
        val hariIni = LocalDate.now()

        for (i in 0 until JENDELA_HARI) {
            val tanggal = hariIni.plusDays(i.toLong())
            val hijri = HijriCalendarHelper.toHijri(tanggal, correctionDays)
            val event = HariBesarIslam.cari(hijri.month, hijri.day)
            val tanggalMasehi = tanggal.format(formatterMasehi)

            when (event?.jenis) {
                JenisHariBesar.HARI_BESAR -> {
                    // Hari besar: notifikasi hari-H pukul 05:30
                    // Awalan "Hari " (mis. "Hari Tasyrik") diberi titik dua supaya tidak jadi
                    // "Hari Ini Hari Tasyrik".
                    val judul = if (event.nama.startsWith("Hari ")) {
                        "Hari Ini: ${event.nama}"
                    } else {
                        "Hari Ini ${event.nama}"
                    }
                    setel(
                        jenis = PengingatReceiver.JENIS_HARI_BESAR,
                        waktu = tanggal.atTime(5, 30),
                        zone = zone,
                        judul = judul,
                        tanggalLine = "${hijri.formattedFull} • $tanggalMasehi",
                        keterangan = event.keterangan
                    )
                }

                JenisHariBesar.PUASA -> {
                    // Puasa tanggal tetap (Arafah, Asyura, Nisfu Sya'ban): H-1 pukul 18:00
                    setel(
                        jenis = PengingatReceiver.JENIS_PUASA,
                        waktu = tanggal.minusDays(1).atTime(18, 0),
                        zone = zone,
                        judul = judulPuasa(event.nama),
                        tanggalLine = "${hijri.formattedFull} • $tanggalMasehi",
                        keterangan = event.keterangan
                    )
                }

                null -> {
                    // Puasa sunnah berulang (Ayyamul Bidh / Senin & Kamis) — hanya jika
                    // bukan hari besar, konsisten dengan penanda kalender (Fase 2).
                    val puasa = HariBesarIslam.puasaSunnahHariIni(tanggal, correctionDays)
                    if (puasa != null) {
                        setel(
                            jenis = PengingatReceiver.JENIS_PUASA,
                            waktu = tanggal.minusDays(1).atTime(18, 0),
                            zone = zone,
                            judul = judulPuasa(puasa),
                            tanggalLine = "${hijri.formattedFull} • $tanggalMasehi",
                            keterangan = HariBesarIslam.keteranganPuasaSunnah(puasa)
                        )
                    }
                }
            }
        }
    }

    /** "Puasa Arafah" → "Besok Puasa Arafah"; "Nisfu Sya'ban" → "Besok Puasa Nisfu Sya'ban". */
    private fun judulPuasa(nama: String): String =
        if (nama.startsWith("Puasa")) "Besok $nama" else "Besok Puasa $nama"

    private fun setel(
        jenis: String,
        waktu: LocalDateTime,
        zone: ZoneId,
        judul: String,
        tanggalLine: String,
        keterangan: String
    ) {
        val targetMillis = waktu.atZone(zone).toInstant().toEpochMilli()
        // Waktu sudah lewat (mis. alarm harian itu sudah berbunyi) — jangan setel mundur.
        if (targetMillis <= System.currentTimeMillis()) return

        val kunci = "${jenis}_${waktu.toLocalDate()}"
        val pi = pendingIntent(kunci, jenis, judul, tanggalLine, keterangan)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        targetMillis,
                        pi
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        targetMillis,
                        pi
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    targetMillis,
                    pi
                )
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                targetMillis,
                pi
            )
        }
    }

    private fun pendingIntent(
        kunci: String,
        jenis: String,
        judul: String,
        tanggalLine: String,
        keterangan: String
    ): PendingIntent {
        val intent = Intent(context, PengingatReceiver::class.java).apply {
            action = PengingatReceiver.ACTION_PENGINGAT
            putExtra(PengingatReceiver.EXTRA_JENIS, jenis)
            putExtra(PengingatReceiver.EXTRA_JUDUL, judul)
            putExtra(PengingatReceiver.EXTRA_TANGGAL, tanggalLine)
            putExtra(PengingatReceiver.EXTRA_KETERANGAN, keterangan)
            putExtra(PengingatReceiver.EXTRA_ID, kunci.hashCode())
        }
        // requestCode unik per kejadian (jenis + tanggal) → tiap alarm punya
        // PendingIntent sendiri; FLAG_UPDATE_CURRENT memperbarui isi extras-nya.
        return PendingIntent.getBroadcast(
            context,
            kunci.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        /** Jendela penjadwalan ke depan (hari); diperpanjang setiap kali notifikasi berbunyi. */
        const val JENDELA_HARI = 60
    }
}

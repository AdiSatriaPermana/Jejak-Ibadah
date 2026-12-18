package app.project.kel7.service.alarm

import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.project.kel7.MainActivity
import app.project.kel7.data.local.SalatPreferences
import app.project.kel7.domain.PrayerTimeCalculator
import java.util.Calendar

class AzanAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun jadwalkan(waktuSalat: String, epochMillis: Long) {
        val targetMillis = if (epochMillis <= System.currentTimeMillis()) {
            epochMillis + (24 * 60 * 60_000L)
        } else {
            epochMillis
        }

        val pi = pendingIntent(waktuSalat) ?: return

        val showIntent = PendingIntent.getActivity(
            context,
            waktuSalat.uppercase().hashCode() + 1000,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            val alarmClockInfo = AlarmClockInfo(targetMillis, showIntent)
            alarmManager.setAlarmClock(alarmClockInfo, pi)
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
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
        }
    }

    fun jadwalkanSemuaHarian() {
        val prefs = SalatPreferences(context)
        val jadwal = PrayerTimeCalculator.hitungJadwal(
            latitude = prefs.getLatitudeSync(),
            longitude = prefs.getLongitudeSync(),
            metodeSalat = prefs.getMetodeSync(),
            ihtiyatiMenit = prefs.getIhtiyatiSync(),
            tanggal = Calendar.getInstance()
        )

        val daftarWaktu = mapOf(
            "SUBUH" to jadwal.subuhMillis,
            "ZUHUR" to jadwal.zuhurMillis,
            "ASAR" to jadwal.asarMillis,
            "MAGRIB" to jadwal.magribMillis,
            "ISYA" to jadwal.isyaMillis
        )

        daftarWaktu.forEach { (namaSalat, waktuMillis) ->
            jadwalkan(namaSalat, waktuMillis)
        }
    }

    fun batalkan(waktuSalat: String) {
        pendingIntent(waktuSalat)?.let { pi ->
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun batalkanSemua() {
        listOf("SUBUH", "ZUHUR", "ASAR", "MAGRIB", "ISYA").forEach { waktu ->
            batalkan(waktu)
        }
    }

    private fun pendingIntent(waktuSalat: String): PendingIntent? {
        val intent = intentReceiver().apply {
            putExtra(AzanReceiver.EXTRA_WAKTU_SALAT, waktuSalat.uppercase())
        }
        return PendingIntent.getBroadcast(
            context,
            waktuSalat.uppercase().hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun intentReceiver(): Intent {
        return Intent(context, AzanReceiver::class.java).apply {
            action = AzanReceiver.ACTION_AZAN_ALARM
        }
    }
}

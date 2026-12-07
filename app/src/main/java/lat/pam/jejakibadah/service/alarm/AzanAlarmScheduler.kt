package lat.pam.jejakibadah.service.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * KERANGKA — Penjadwalan alarm azan tepat waktu (PDF modul 3).
 *
 * Pemilik tugas: Orang 1 (feat/backend-jadwal-salat-azan).
 *
 * Izin yang sudah ditambahkan ke AndroidManifest:
 *   SCHEDULE_EXACT_ALARM, USE_EXACT_ALARM, POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED, VIBRATE
 * Audio target: res/raw/azan_subuh dan res/raw/azan_umum
 * (letakkan file .mp3/.ogg di res/raw/ — lihat res/raw/catatan_audio_azan.txt)
 *
 * Saat ini TIDAK ADA alarm/notifikasi sama sekali; pengingat azan baru selesai bila
 * AzanAlarmScheduler dijadwalkan ulang setiap kali jadwal salat berubah / perangkat reboot.
 */
class AzanAlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** Menjadwalkan alarm azan untuk satu waktu salat (mis. "SUBUH" pada jam 04:08). */
    fun jadwalkan(waktuSalat: String, epochMillis: Int) {
        TODO("Orang 1: AlarmManager.setExactAndAllowWhileIdle + PendingIntent ke AzanReceiver")
    }

    /** Membatalkan alarm azan tertentu (saat pengguna menonaktifkan mode azan di Settings). */
    fun batalkan(waktuSalat: String) {
        TODO("Orang 1: cancel PendingIntent")
    }

    /** Membatalkan semua alarm azan. */
    fun batalkanSemua() {
        TODO("Orang 1")
    }

    /** PendingIntent internal — dipakai jadwalkan/batalkan. */
    private fun pendingIntent(waktuSalat: String): PendingIntent? {
        TODO("Orang 1: PendingIntent.getBroadcast ke AzanReceiver dengan extra waktuSalat")
    }

    /** Referensi Intent receiver (menunjukkan struktur yang diharapkan). */
    private fun intentReceiver(): Intent {
        TODO("Orang 1: Intent(context, AzanReceiver::class.java)")
    }
}

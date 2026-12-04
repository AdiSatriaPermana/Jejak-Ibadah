package lat.pam.jejakibadah.service.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * KERANGKA — Penerima alarm azan: menampilkan notifikasi + memutar audio azan (PDF modul 3).
 *
 * Pemilik tugas: Orang 1 (feat/backend-jadwal-salat-azan).
 *
 * Pendaftaran receiver SUDAH ditambahkan ke AndroidManifest.xml.
 * Yang perlu diimplementasikan:
 *  1. NotificationChannel + notifikasi (izin POST_NOTIFICATIONS sudah ada di manifest,
 *     tapi request runtime permission dilakukan dari UI).
 *  2. Mainkan R.raw.azan_subuh (Subuh) atau R.raw.azan_umum (selain Subuh)
 *     sesuai suara yang dipilih di PrayerSettingEntity.suara.
 *  3. Opsi mode azan: NOTIFIKASI_SAJA / DENGAN_AUDIO.
 *  4. Reschedule alarm berikutnya setelah azan selesai.
 */
class AzanReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val waktuSalat = intent.getStringExtra(EXTRA_WAKTU_SALAT) ?: return
        // TODO(Orang 1): bangun notifikasi + putar audio azan sesuai waktuSalat
        TODO("Orang 1: implementasikan notifikasi & pemutaran audio azan ($waktuSalat)")
    }

    companion object {
        const val EXTRA_WAKTU_SALAT = "extra_waktu_salat"
    }
}

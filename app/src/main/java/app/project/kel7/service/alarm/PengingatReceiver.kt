package app.project.kel7.service.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.project.kel7.MainActivity
import app.project.kel7.R
import app.project.kel7.data.local.SalatPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Penerima notifikasi pengingat puasa sunnah & hari besar Islam (Fase 3).
 *
 * - `ACTION_BOOT_COMPLETED` → jadwalkan ulang (alarm hilang saat perangkat mati).
 * - `ACTION_PENGINGAT`      → tampilkan notifikasi, lalu perpanjang jendela 60 hari
 *   (pola sama dengan [AzanReceiver] yang menyetel ulang alarm azan tiap berbunyi).
 *
 * Sakelar "Pengingat Puasa Sunnah" (`SalatPreferences.KEY_PUASA`) dibaca SAAT
 * notifikasi dikirim: hanya jenis PUASA yang disenyapkan bila sakelar mati,
 * hari besar Islam selalu dikirim. Jadwal alarm tidak dibatalkan, sehingga
 * menyalakan sakelar kembali langsung berlaku untuk pengingat berikutnya.
 */
class PengingatReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                jadwalkanUlangAsync(context, goAsync())
            }

            ACTION_PENGINGAT -> {
                val jenis = intent.getStringExtra(EXTRA_JENIS) ?: return
                val prefs = SalatPreferences(context)
                val bolehKirim = jenis != JENIS_PUASA || prefs.getPengingatPuasaSync()
                if (bolehKirim) {
                    tampilkanNotifikasi(context, intent)
                }
                // Perpanjang jendela penjadwalan meski notifikasi disenyapkan sakelar.
                jadwalkanUlangAsync(context, goAsync())
            }
        }
    }

    private fun jadwalkanUlangAsync(context: Context, pendingResult: BroadcastReceiver.PendingResult) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PengingatScheduler(context).jadwalkanSemua()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun tampilkanNotifikasi(context: Context, intent: Intent) {
        val judul = intent.getStringExtra(EXTRA_JUDUL) ?: return
        val tanggalLine = intent.getStringExtra(EXTRA_TANGGAL) ?: return
        val keterangan = intent.getStringExtra(EXTRA_KETERANGAN) ?: ""
        val jenis = intent.getStringExtra(EXTRA_JENIS) ?: JENIS_PUASA
        val notifId = intent.getIntExtra(EXTRA_ID, judul.hashCode())

        buatNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            200,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelIdFor(jenis))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(judul)
            .setContentText(tanggalLine)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(
                        if (keterangan.isBlank()) tanggalLine
                        else "$tanggalLine\n\n$keterangan"
                    )
            )
            .setPriority(
                if (jenis == JENIS_HARI_BESAR) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    private fun channelIdFor(jenis: String): String =
        if (jenis == JENIS_HARI_BESAR) CHANNEL_ID_HARI_BESAR else CHANNEL_ID_PUASA

    private fun buatNotificationChannel(context: Context) {
        // minSdk 27 ≥ O — createNotificationChannel selalu tersedia (tanpa cek SDK_INT).
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Channel puasa sunnah: prioritas standar (tidak heads-up setiap Senin/Kamis)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID_PUASA,
                "Pengingat Puasa Sunnah",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description =
                    "Pengingat H-1 untuk puasa sunnah (Arafah, Asyura, Ayyamul Bidh, Senin & Kamis)"
                enableVibration(true)
            }
        )

        // Channel hari besar Islam: prioritas tinggi (kejadian jarang & penting)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID_HARI_BESAR,
                "Pengingat Hari Besar Islam",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description =
                    "Pengingat hari besar Islam (1 Muharram, Maulid, Isra Mi'raj, Idul Fitri, dll.)"
                enableVibration(true)
            }
        )
    }

    companion object {
        const val ACTION_PENGINGAT = "app.project.kel7.ACTION_PENGINGAT"
        const val JENIS_PUASA = "PUASA"
        const val JENIS_HARI_BESAR = "HARI_BESAR"
        const val EXTRA_JENIS = "extra_jenis_pengingat"
        const val EXTRA_JUDUL = "extra_judul_pengingat"
        const val EXTRA_TANGGAL = "extra_tanggal_pengingat"
        const val EXTRA_KETERANGAN = "extra_keterangan_pengingat"
        const val EXTRA_ID = "extra_id_pengingat"
        private const val CHANNEL_ID_PUASA = "channel_puasa_sunnah"
        private const val CHANNEL_ID_HARI_BESAR = "channel_hari_besar_islam"
    }
}

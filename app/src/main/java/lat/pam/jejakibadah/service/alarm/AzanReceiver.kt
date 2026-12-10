package lat.pam.jejakibadah.service.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import lat.pam.jejakibadah.MainActivity
import lat.pam.jejakibadah.R
import lat.pam.jejakibadah.data.local.SalatPreferences

class AzanReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            AzanAlarmScheduler(context).jadwalkanSemuaHarian()
            return
        }

        if (intent.action == ACTION_STOP_AZAN) {
            hentikanAudio()
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            return
        }

        val waktuSalat = intent.getStringExtra(EXTRA_WAKTU_SALAT) ?: "MAGRIB"
        val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
        // Mode dibaca langsung dari preferensi saat alarm berbunyi, sehingga perubahan
        // mode di Pengaturan langsung berlaku untuk alarm yang sudah terjadwal.
        val prefs = SalatPreferences(context)
        val modeNotifikasi = prefs.getModeAzanSync()

        tampilkanNotifikasi(context, waktuSalat, isTest)

        val pilihanAudio = prefs.getAudioAzanSync()
        when (modeNotifikasi) {
            SalatPreferences.MODE_GETAR -> {
                // Getar saja: notifikasi + getaran channel, tanpa audio azan
            }
            SalatPreferences.MODE_TAKBIR -> {
                // Takbir singkat: putar azan terpilih lalu hentikan setelah beberapa detik
                putarAudioAzan(context, waktuSalat, pilihanAudio)
                Handler(Looper.getMainLooper()).postDelayed({ hentikanAudio() }, TAKBIR_DURASI_MS)
            }
            else -> {
                // Azan penuh: putar audio azan sampai selesai
                putarAudioAzan(context, waktuSalat, pilihanAudio)
            }
        }

        if (!isTest) {
            AzanAlarmScheduler(context).jadwalkanSemuaHarian()
        }
    }

    private fun tampilkanNotifikasi(context: Context, waktuSalat: String, isTest: Boolean) {
        buatNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val namaSalatFormatted = waktuSalat.lowercase().replaceFirstChar { it.uppercase() }
        val judulNotif = if (isTest) {
            "Tes Alarm Azan ($namaSalatFormatted)"
        } else {
            "Waktu Salat $namaSalatFormatted Telah Tiba"
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, AzanReceiver::class.java).apply {
            action = ACTION_STOP_AZAN
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(judulNotif)
            .setContentText("Hayya 'alas-salah — Mari dirikan salat $namaSalatFormatted tepat waktu.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(android.R.drawable.ic_media_pause, "Hentikan Azan", stopPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun buatNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pengingat Azan & Jadwal Salat",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi dan suara azan saat masuk waktu salat"
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val EXTRA_WAKTU_SALAT = "extra_waktu_salat"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val ACTION_AZAN_ALARM = "lat.pam.jejakibadah.ACTION_AZAN_ALARM"
        const val ACTION_STOP_AZAN = "lat.pam.jejakibadah.ACTION_STOP_AZAN"
        private const val CHANNEL_ID = "channel_azan_salat"
        private const val NOTIFICATION_ID = 2026
        private const val TAKBIR_DURASI_MS = 6000L

        private var mediaPlayer: MediaPlayer? = null

        fun putarAudioAzan(context: Context, waktuSalat: String, pilihanResName: String) {
            try {
                hentikanAudio()
                val kandidatFile = buildList {
                    if (waktuSalat.uppercase() == "SUBUH") {
                        add("azan_subuh")
                    }
                    add(pilihanResName)
                    add("azan_makkah")
                    add("azan_umum")
                }

                val resId = kandidatFile
                    .map { name -> context.resources.getIdentifier(name, "raw", context.packageName) }
                    .firstOrNull { id -> id != 0 } ?: 0

                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    if (resId != 0) {
                        val afd = context.resources.openRawResourceFd(resId) ?: return
                        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        afd.close()
                    } else {
                        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        setDataSource(context, fallbackUri)
                    }
                    setOnCompletionListener { hentikanAudio() }
                    prepare()
                    start()
                }
            } catch (_: Exception) {
                hentikanAudio()
            }
        }

        fun hentikanAudio() {
            try {
                mediaPlayer?.let {
                    if (it.isPlaying) it.stop()
                    it.release()
                }
            } catch (_: Exception) {
            } finally {
                mediaPlayer = null
            }
        }
    }
}
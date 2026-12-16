package app.project.kel7.service.alarm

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
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.project.kel7.MainActivity
import app.project.kel7.R
import app.project.kel7.data.local.SalatPreferences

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
        val prefs = SalatPreferences(context)
        val modeNotifikasi = prefs.getModeAzanSync()

        tampilkanNotifikasi(context, waktuSalat, isTest, modeNotifikasi)

        when (modeNotifikasi) {
            SalatPreferences.MODE_GETAR -> {
                // Getar: hanya notifikasi + getaran, tanpa audio azan
            }
            SalatPreferences.MODE_MATI -> {
                // Mati: notifikasi senyap
            }
            else -> {
                // Suara adzan: putar audio azan lewat MediaPlayer
                putarAudioAzan(context, waktuSalat, prefs.getAudioAzanSync())
            }
        }

        if (!isTest) {
            AzanAlarmScheduler(context).jadwalkanSemuaHarian()
        }
    }

    private fun tampilkanNotifikasi(
        context: Context,
        waktuSalat: String,
        isTest: Boolean,
        mode: String
    ) {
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

        val notification = NotificationCompat.Builder(context, channelIdFor(mode))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(judulNotif)
            .setContentText("Hayya 'alas-salah — Mari dirikan salat $namaSalatFormatted tepat waktu.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSilent(mode != SalatPreferences.MODE_GETAR) // Pastikan sistem tidak menimpa suara MediaPlayer
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .apply {
                if (mode != SalatPreferences.MODE_GETAR && mode != SalatPreferences.MODE_MATI) {
                    addAction(android.R.drawable.ic_media_pause, "Hentikan Azan", stopPendingIntent)
                }
            }
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun channelIdFor(mode: String) = when (mode) {
        SalatPreferences.MODE_GETAR -> CHANNEL_ID_GETAR
        SalatPreferences.MODE_MATI -> CHANNEL_ID_SENYAP
        else -> CHANNEL_ID
    }

    private fun buatNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Hapus channel lama yang sempat terkunci memakai suara default burung
            manager.deleteNotificationChannel("channel_azan_salat")

            // Channel utama v2: setSound(null, null) karena suara adzan diputar penuh oleh MediaPlayer
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Pengingat Azan & Jadwal Salat",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi dan suara azan saat masuk waktu salat"
                    setSound(null, null)
                    enableVibration(true)
                }
            )

            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID_GETAR,
                    "Pengingat Salat — Getar",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi masuk waktu salat dengan getar saja (tanpa suara)"
                    setSound(null, null)
                    enableVibration(true)
                    setVibrationPattern(longArrayOf(0, 400, 200, 400))
                }
            )

            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID_SENYAP,
                    "Pengingat Salat — Senyap",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifikasi masuk waktu salat senyap (tanpa suara dan getar)"
                    setSound(null, null)
                    enableVibration(false)
                }
            )
        }
    }

    companion object {
        const val EXTRA_WAKTU_SALAT = "extra_waktu_salat"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val ACTION_AZAN_ALARM = "app.project.kel7.ACTION_AZAN_ALARM"
        const val ACTION_STOP_AZAN = "app.project.kel7.ACTION_STOP_AZAN"
        private const val CHANNEL_ID = "channel_azan_salat_v2"
        private const val CHANNEL_ID_GETAR = "channel_azan_getar"
        private const val CHANNEL_ID_SENYAP = "channel_azan_senyap"
        private const val NOTIFICATION_ID = 2026

        private var mediaPlayer: MediaPlayer? = null

        // Peta statis name -> R.raw. DAFTAR INI WAJIB: ShrinkResources menghapus file mp3
        // azan yang hanya diakses refleksi getIdentifier() dari build release/AAB —
        // akibatnya di HP user getIdentifier balikin 0 dan azan tidak berbunyi sama sekali.
        private val AZAN_RAW = mapOf(
            "azan_makkah" to R.raw.azan_makkah,
            "azan_madinah" to R.raw.azan_madinah,
            "azan_mishary" to R.raw.azan_mishary,
            "azan_subuh" to R.raw.azan_subuh,
        )

        fun putarAudioAzan(context: Context, waktuSalat: String, pilihanResName: String) {
            try {
                hentikanAudio()
                val kandidatFile = buildList {
                    if (waktuSalat.uppercase() == "SUBUH") {
                        add("azan_subuh")
                    }
                    add(pilihanResName)
                    add("azan_makkah")
                    add("azan_madinah")
                    add("azan_umum")
                }

                // Lookup via peta statis AZAN_RAW (bukan getIdentifier) supaya file mp3
                // tidak dihapus ShrinkResources dari build release/AAB
                val resId = kandidatFile
                    .mapNotNull { name -> AZAN_RAW[name] }
                    .firstOrNull { id -> id != 0 }
                    ?: R.raw.azan_makkah

                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
                    setVolume(1.0f, 1.0f)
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
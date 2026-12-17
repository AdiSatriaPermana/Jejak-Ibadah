package app.project.kel7.service.alarm

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.project.kel7.MainActivity
import app.project.kel7.R

/**
 * Foreground service bertipe [ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK]
 * untuk memutar suara azan.
 *
 * Mengapa service, bukan MediaPlayer langsung di BroadcastReceiver?
 * Saat alarm azan menyala, aplikasi berada di background. MediaPlayer yang diputar
 * dari proses background mudah dibekukan/dibunuh oleh sistem (HiOS sangat agresif
 * soal hemat baterai) sehingga suara senyap sampai aplikasi dibuka manual — begitu
 * aplikasi dibuka, proses di-unfreeze dan audio terdengar sendiri. Dengan foreground
 * service, proses dijamin aktif selama azan berbunyi dan menampilkan notifikasi
 * ongoing "Hentikan Azan".
 */
class AzanPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == AzanReceiver.ACTION_STOP_AZAN) {
            hentikanAudio()
            berhenti()
            return START_NOT_STICKY
        }

        val waktuSalat = intent?.getStringExtra(AzanReceiver.EXTRA_WAKTU_SALAT) ?: "MAGRIB"
        val isTest = intent?.getBooleanExtra(AzanReceiver.EXTRA_IS_TEST, false) ?: false
        val pilihanResName = intent?.getStringExtra(EXTRA_PILIHAN_AZAN) ?: "azan_makkah"

        // Naik ke foreground SEBELUM memutar audio, agar proses tidak sempat
        // dibekukan sistem (dan memenuhi batas waktu startForeground).
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buatNotifikasiForeground(waktuSalat, isTest),
                mediaPlaybackType()
            )
        } catch (_: Exception) {
            // Gagal naik ke foreground (mis. dibatasi sistem) → hentikan, jangan
            // memaksa memutar audio dari proses background yang bisa dibekukan.
            berhenti()
            return START_NOT_STICKY
        }

        val berhasil = putarAudioAzan(this, waktuSalat, pilihanResName) {
            // Dipanggil saat audio selesai ATAU gagal diputar → tutup service.
            berhenti()
        }
        if (!berhasil) berhenti()

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        hentikanAudio()
        super.onDestroy()
    }

    private fun berhenti() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    private fun buatNotifikasiForeground(waktuSalat: String, isTest: Boolean): android.app.Notification {
        buatChannel(this)

        val namaSalatFormatted = waktuSalat.lowercase().replaceFirstChar { it.uppercase() }
        val judulNotif = if (isTest) {
            "Tes Alarm Azan ($namaSalatFormatted)"
        } else {
            "Waktu Salat $namaSalatFormatted Telah Tiba"
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Aksi "Hentikan Azan" mengirim action ke service ini sendiri.
        val stopIntent = Intent(this, AzanPlaybackService::class.java).apply {
            action = AzanReceiver.ACTION_STOP_AZAN
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(judulNotif)
            .setContentText("Hayya 'alas-salah — Mari dirikan salat $namaSalatFormatted tepat waktu.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSilent(true) // Channel juga setSound(null): suara azan sepenuhnya oleh MediaPlayer
            .setOngoing(true) // Tidak bisa di-swipe; hanya berhenti saat azan selesai/di-stop
            .setContentIntent(contentPendingIntent)
            .addAction(android.R.drawable.ic_media_pause, "Hentikan Azan", stopPendingIntent)
            .build()
    }

    /**
     * Tipe foreground service media playback. Konstanta [ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK]
     * baru ada di API 29 (nilai di-inlined kompilator sehingga aman dirujuk di minSdk 27);
     * ServiceCompat hanya menerapkannya saat API >= 29.
     */
    @SuppressLint("InlinedApi")
    private fun mediaPlaybackType(): Int = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK

    private fun buatChannel(context: Context) {
        // minSdk 27 > O (26): createNotificationChannel selalu aman dipanggil.
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Idempotent — channel yang sama juga dibuat oleh AzanReceiver.
        // setSound(null, null): suara adzan diputar penuh oleh MediaPlayer.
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
    }

    companion object {
        private const val EXTRA_PILIHAN_AZAN = "extra_pilihan_azan"
        private const val CHANNEL_ID = "channel_azan_salat_v2" // sama dengan AzanReceiver
        private const val NOTIFICATION_ID = 2026 // sama dengan AzanReceiver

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

        /**
         * Nyalakan foreground service pemutar azan dari background.
         * Sengaja TANGAN-kan exception-nya (mis. ForegroundServiceStartNotAllowedException)
         * agar pemanggil (AzanReceiver) bisa memilih fallback ke pemutaran lama.
         */
        fun mulai(context: Context, waktuSalat: String, isTest: Boolean, pilihanResName: String) {
            val intent = Intent(context, AzanPlaybackService::class.java).apply {
                putExtra(AzanReceiver.EXTRA_WAKTU_SALAT, waktuSalat)
                putExtra(AzanReceiver.EXTRA_IS_TEST, isTest)
                putExtra(EXTRA_PILIHAN_AZAN, pilihanResName)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /**
         * Hentikan pemutaran azan (dipanggil dari AzanReceiver saat aksi
         * ACTION_STOP_AZAN). stopService tidak dibatasi background-start,
         * dan notifikasi foreground ikut hilang otomatis saat service mati.
         */
        fun hentikanAzan(context: Context) {
            val intent = Intent(context, AzanPlaybackService::class.java)
            context.stopService(intent)
        }

        /**
         * Memutar audio azan. Dipakai oleh service (dengan callback [onSelesai]
         * untuk menutup service) dan sebagai fallback statis bila foreground
         * service tidak boleh dinyalakan dari background.
         *
         * @return true bila pemutaran berhasil dimulai.
         */
        fun putarAudioAzan(
            context: Context,
            waktuSalat: String,
            pilihanResName: String,
            onSelesai: (() -> Unit)? = null
        ): Boolean {
            return try {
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
                        val afd = context.resources.openRawResourceFd(resId)
                        if (afd != null) {
                            setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                            afd.close()
                        } else {
                            val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                            setDataSource(context, fallbackUri)
                        }
                    } else {
                        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        setDataSource(context, fallbackUri)
                    }
                    setVolume(1.0f, 1.0f)
                    setOnCompletionListener {
                        hentikanAudio()
                        onSelesai?.invoke()
                    }
                    prepare()
                    start()
                }
                true
            } catch (_: Exception) {
                hentikanAudio()
                onSelesai?.invoke()
                false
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

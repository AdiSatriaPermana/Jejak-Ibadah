package lat.pam.jejakibadah.service.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * KERANGKA — Sensor kompas (magnetometer + accelerometer) untuk jarum kiblat (PDF modul 5).
 *
 * Pemilik tugas: Orang 3 (feat/kiblat-dzikir-kalender).
 *
 * Saat ini TIDAK ADA SensorManager di seluruh proyek; tombol "Kalibrasi" di
 * KiblatScreen (L374-377) hanya menganimasikan jarum ke 295° — pura-pura.
 * Arah perangkat dari sini digabungkan dengan bearing kiblat (QiblaCalculator)
 * untuk memutar jarum real-time dan menampilkan badge "Tepat Menghadap Kiblat".
 */
class CompassSensorManager(context: Context) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val sensorMagnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val sensorAccelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** Derajat arah perangkat (0-360, relatif utara magnetik) — dipancarkan ke UI. */
    var arahPerangkat: Float = 0f
        private set

    /** Dipanggil dari lifecycle layar KiblatScreen (onStart/onResume). */
    fun mulai() {
        TODO("Orang 3: registerListener untuk accelerometer & magnetometer (SENSOR_DELAY_GAME)")
    }

    /** Dipanggil dari lifecycle layar KiblatScreen (onStop/onPause) — wajib agar hemat baterai. */
    fun hentikan() {
        TODO("Orang 3: unregisterListener")
    }

    override fun onSensorChanged(event: SensorEvent) {
        TODO("Orang 3: LowPassFilter → rotationMatrix → getOrientation → arahPerangkat (derajat)")
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Opsional: pancarkan status kalibrasi ke UI ("Kalibrasi: AKURAT / PERLU GERAKAN 8")
    }
}

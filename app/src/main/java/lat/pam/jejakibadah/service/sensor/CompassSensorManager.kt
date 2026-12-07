package lat.pam.jejakibadah.service.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sensor kompas (magnetometer + accelerometer) untuk jarum kiblat (PDF modul 5).
 * Pemilik tugas: Orang 3 (feat/kiblat-dzikir-kalender).
 */
class CompassSensorManager(context: Context) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val sensorMagnetometer: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val sensorAccelerometer: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** Derajat arah perangkat (0-360, relatif utara magnetik) — reaktif ke Compose UI. */
    private val _azimuthFlow = MutableStateFlow(0f)
    val azimuthFlow: StateFlow<Float> = _azimuthFlow.asStateFlow()

    /** Status akurasi sensor magnetometer untuk badge & panduan kalibrasi angka 8. */
    private val _accuracyFlow = MutableStateFlow(SensorManager.SENSOR_STATUS_ACCURACY_HIGH)
    val accuracyFlow: StateFlow<Int> = _accuracyFlow.asStateFlow()

    /** Mengecek apakah perangkat mendukung sensor kompas lengkap. */
    val isSensorAvailable: Boolean
        get() = sensorMagnetometer != null && sensorAccelerometer != null

    var arahPerangkat: Float = 0f
        private set

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasGeomagnetic = false

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    /** Dipanggil dari lifecycle layar KiblatScreen (DisposableEffect / onResume). */
    fun mulai() {
        sensorAccelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        sensorMagnetometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    /** Dipanggil dari lifecycle layar KiblatScreen (onDispose / onPause) agar hemat baterai. */
    fun hentikan() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        // Low-Pass Filter (alpha = 0.85f) agar jarum kompas halus dan tidak bergetar liar
        val alpha = 0.85f

        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                if (!hasGravity) {
                    System.arraycopy(event.values, 0, gravity, 0, 3)
                    hasGravity = true
                } else {
                    for (i in 0..2) {
                        gravity[i] = alpha * gravity[i] + (1 - alpha) * event.values[i]
                    }
                }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                if (!hasGeomagnetic) {
                    System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                    hasGeomagnetic = true
                } else {
                    for (i in 0..2) {
                        geomagnetic[i] = alpha * geomagnetic[i] + (1 - alpha) * event.values[i]
                    }
                }
            }
        }

        if (hasGravity && hasGeomagnetic) {
            val success = SensorManager.getRotationMatrix(
                rotationMatrix,
                null,
                gravity,
                geomagnetic
            )
            if (success) {
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                var azimuthDeg = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                azimuthDeg = (azimuthDeg + 360f) % 360f

                arahPerangkat = azimuthDeg
                _azimuthFlow.value = azimuthDeg
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        if (sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
            _accuracyFlow.value = accuracy
        }
    }
}
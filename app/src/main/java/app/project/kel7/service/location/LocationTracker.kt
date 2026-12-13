package app.project.kel7.service.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import app.project.kel7.data.local.SalatPreferences
import java.util.Locale
import kotlin.coroutines.resume

/** Hasil kalibrasi: nama kota (reverse-geocode), koordinat, dan akurasi GPS dalam meter. */
data class LokasiHasil(
    val kota: String,
    val latitude: Double,
    val longitude: Double,
    val akurasiMeter: Float?
)

/** Izin lokasi belum diberikan oleh pengguna. */
class IzinLokasiTidakAdaException :
    Exception("Izin lokasi belum diberikan")

/** GPS tidak bisa menghasilkan fix sama sekali (sinyal hilang / layanan mati). */
class GpsTidakTersediaException :
    Exception("Tidak dapat menentukan lokasi dari GPS")

class LocationTracker(private val context: Context) {

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private val prefs = SalatPreferences(context)

    private val _koordinat = MutableStateFlow<Pair<Double, Double>?>(
        prefs.getLatitudeSync() to prefs.getLongitudeSync()
    )

    /** Koordinat terakhir (latitude, longitude). */
    val koordinat: StateFlow<Pair<Double, Double>?> = _koordinat

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * Mengambil lokasi terakhir (bila izin diberikan), mencari nama kota,
     * memancarkannya ke [koordinat], dan menyimpannya ke SalatPreferences.
     */
    @SuppressLint("MissingPermission")
    suspend fun ambilLokasiTerakhir(): Pair<Double, Double>? {
        if (!hasLocationPermission()) return _koordinat.value

        val lokasi = suspendCancellableCoroutine { cont ->
            fusedClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null) {
                        cont.resume(location.latitude to location.longitude)
                    } else {
                        fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                            .addOnSuccessListener { current ->
                                if (current != null) {
                                    cont.resume(current.latitude to current.longitude)
                                } else {
                                    cont.resume(null)
                                }
                            }
                            .addOnFailureListener { cont.resume(null) }
                    }
                }
                .addOnFailureListener { cont.resume(null) }
        }

        if (lokasi != null) {
            _koordinat.value = lokasi
            val namaKota = dapatkanNamaKota(lokasi.first, lokasi.second)
            prefs.simpanLokasi(namaKota, lokasi.first, lokasi.second)
        }
        return lokasi
    }

    /**
     * Kalibrasi ulang lokasi: ambil fix GPS segar (high accuracy, timeout 10 detik),
     * reverse-geocode jadi nama kota, lalu simpan ke SalatPreferences.
     *
     * Karena state lokasi di SalatPreferences kini dibagikan (shared StateFlow),
     * penyimpanan ini otomatis meng-update seluruh layar (Beranda, Kiblat, Settings)
     * dan jadwal salat yang reaktif terhadap koordinat ikut menghitung ulang.
     *
     * @return [Result.success] berisi [LokasiHasil], atau [Result.failure] dengan
     *         [IzinLokasiTidakAdaException] (izin ditolak) / [GpsTidakTersediaException] (tak ada fix).
     */
    @SuppressLint("MissingPermission")
    suspend fun kalibrasiLokasi(): Result<LokasiHasil> {
        if (!hasLocationPermission()) {
            return Result.failure(IzinLokasiTidakAdaException())
        }

        // 1. Fix segar high-accuracy (timeout 10 dtk) → fallback lastLocation.
        val fix: Location = ambilFixSegar() ?: return Result.failure(GpsTidakTersediaException())

        val lat = fix.latitude
        val lon = fix.longitude

        // 2. Reverse-geocode; kalau geocoder gagal (mis. offline) pakai label koordinat.
        val kota = dapatkanNamaKota(lat, lon, fallback = labelKoordinat(lat, lon))

        // 3. Simpan ke shared state → semua layar & jadwal salat ikut menyesuaikan.
        _koordinat.value = lat to lon
        prefs.simpanLokasi(kota, lat, lon)

        return Result.success(LokasiHasil(kota, lat, lon, fix.accuracy.takeIf { it > 0f }))
    }

    /**
     * Ambil fix lokasi segar dengan [Priority.PRIORITY_HIGH_ACCURACY] dan timeout 10 detik.
     * Jika gagal/tidak tersedia, fallback ke `lastLocation` (bisa basi, tapi lebih baik
     * daripada gagal total). Mengembalikan null bila keduanya gagal.
     */
    @SuppressLint("MissingPermission")
    private suspend fun ambilFixSegar(): Location? {
        val cts = CancellationTokenSource()
        val fixSegar = withTimeoutOrNull(10_000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                cont.invokeOnCancellation { cts.cancel() }
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
        }
        if (fixSegar != null) return fixSegar

        return suspendCancellableCoroutine { cont ->
            fusedClient.lastLocation
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }
    }

    /** Label cadangan saat reverse-geocode gagal: koordinat 2 desimal (mis. "-6.92, 107.62"). */
    private fun labelKoordinat(lat: Double, lon: Double): String =
        String.format(Locale.US, "%.2f, %.2f", lat, lon)

    /** Memantau lokasi kontinu (dipakai juga oleh modul kompas kiblat Orang 3). */
    @SuppressLint("MissingPermission")
    suspend fun pantauLokasi() {
        if (!hasLocationPermission()) return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L)
            .setMinUpdateDistanceMeters(50f)
            .build()

        suspendCancellableCoroutine<Unit> { cont ->
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    result.lastLocation?.let { loc ->
                        _koordinat.value = loc.latitude to loc.longitude
                    }
                }
            }
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            cont.invokeOnCancellation {
                fusedClient.removeLocationUpdates(callback)
            }
        }
    }

    /**
     * Reverse-geocode koordinat jadi label kota ("Kota X, ID").
     * @param fallback dipakai bila geocoder gagal/kosong (mis. tanpa jaringan).
     *        Default-nya kota tersimpan — perilaku lama untuk [ambilLokasiTerakhir].
     */
    private suspend fun dapatkanNamaKota(
        lat: Double,
        lon: Double,
        fallback: String = prefs.getNamaKotaSync()
    ): String = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            val kota = addr?.subAdminArea ?: addr?.locality ?: addr?.adminArea
            val negara = addr?.countryCode ?: "ID"
            if (!kota.isNullOrBlank()) {
                "${kota.replace("Kota ", "").replace("Kabupaten ", "")}, $negara"
            } else {
                fallback
            }
        } catch (e: Exception) {
            fallback
        }
    }
}
package lat.pam.jejakibadah.service.location

import android.content.Context
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * KERANGKA — Pengambilan koordinat GPS via FusedLocationProvider (PDF modul 3 & 5).
 *
 * Pemilik tugas: Orang 1 (feat/backend-jadwal-salat-azan).
 * Dipakai bersama oleh: Orang 1 (jadwal salat per kota) dan Orang 3 (arah kiblat).
 *
 * Izin yang sudah ditambahkan ke AndroidManifest: ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION.
 * Yang belum ada: runtime permission request (ActivityCompat/rememberLauncherForActivityResult)
 * di MainActivity/SettingsScreen, dan penyimpanan koordinat ke UserPreferencesRepository.
 */
class LocationTracker(context: Context) {

    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private val _koordinat = MutableStateFlow<Pair<Double, Double>?>(null)

    /** Koordinat terakhir (latitude, longitude) — null bila belum pernah didapat. */
    val koordinat: StateFlow<Pair<Double, Double>?> = _koordinat

    /**
     * Mengambil lokasi terakhir (bila izin diberikan) dan memancarkannya ke [koordinat].
     * Panggil ulang saat pengguna membuka layar yang membutuhkan GPS.
     */
    suspend fun ambilLokasiTerakhir() {
        TODO("Orang 1: cek izin → lastLocation → _koordinat.value = lat/lon → simpan ke UserPreferencesRepository")
    }

    /** Memantau lokasi kontinu (opsional, untuk kompas kiblat Orang 3). */
    suspend fun pantauLokasi() {
        TODO("Orang 1: requestLocationUpdates — hanya bila dibutuhkan kompas kiblat")
    }
}

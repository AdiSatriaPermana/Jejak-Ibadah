package lat.pam.jejakibadah.domain

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * KERANGKA — Perhitungan arah & jarak kiblat (PDF modul 5).
 *
 * Pemilik tugas: Orang 3 (feat/kiblat-dzikir-kalender).
 *
 * Saat ini KiblatScreen.kt memakai angka TETAP: `qiblaDegree = 295f` (L71),
 * jarak "7.912 km" (L648), dan koordinat "Bandung (6.9175° S, 107.6191° E)" (L655)
 * — semuanya literal. Sumber koordinat perangkat: LocationTracker milik Orang 1.
 */
object QiblaCalculator {

    /** Posisi Ka'bah, Makkah (dari PDF modul 5). */
    const val KABAH_LAT = 21.4225   // LU
    const val KABAH_LON = 39.8262   // BT

    /**
     * Arah kiblat (bearing) derajat relatif utara dari lokasi pengguna.
     * 0° = Utara, 90° = Timur, 295° = Barat Laut (contoh untuk Bandung).
     */
    fun bearingKiblat(latitude: Double, longitude: Double): Double {
        TODO("Orang 3: rumus great-circle (fungsi sin/cos/atan2 sudah di-import)")
    }

    /** Jarak lingkaran besar ke Ka'bah dalam kilometer. */
    fun jarakKeKabahKm(latitude: Double, longitude: Double): Double {
        TODO("Orang 3: haversine")
    }

    /**
     * Selisih sudut jarum kompas vs arah kiblat untuk menentukan
     * badge "Tepat Menghadap Kiblat" (sekarang selalu tampil — KiblatScreen L629).
     * @return true bila perangkat menghadap dalam toleransi tertentu (mis. 5°).
     */
    fun sedangMenghadapKiblat(arahPerangkat: Double, latitude: Double, longitude: Double): Boolean {
        TODO("Orang 3: |selisih| <= toleransi")
    }
}

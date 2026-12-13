package app.project.kel7.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SalatPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("jejak_ibadah_salat_prefs", Context.MODE_PRIVATE)

    init {
        // Seed state lokasi bersama (companion) sekali per proses supaya semua
        // instance SalatPreferences berbagi StateFlow yang sama — update dari
        // layar mana pun (Settings, Kiblat, kalibrasi Beranda) langsung terlihat.
        seedLokasiBersama()
    }

    // State lokasi dibagikan di companion object. API publik tetap sama,
    // hanya sumber StateFlow-nya yang kini per-proses, bukan per-instance.
    val namaKota: StateFlow<String> = _namaKota.asStateFlow()
    val latitude: StateFlow<Double> = _latitude.asStateFlow()
    val longitude: StateFlow<Double> = _longitude.asStateFlow()

    private val _metodeSalat = MutableStateFlow(getMetodeSync())
    val metodeSalat: StateFlow<String> = _metodeSalat.asStateFlow()

    private val _ihtiyatiMenit = MutableStateFlow(getIhtiyatiSync())
    val ihtiyatiMenit: StateFlow<Int> = _ihtiyatiMenit.asStateFlow()

    private val _pengingatPuasa = MutableStateFlow(getPengingatPuasaSync())
    val pengingatPuasa: StateFlow<Boolean> = _pengingatPuasa.asStateFlow()

    private val _audioAzan = MutableStateFlow(getAudioAzanSync())
    val audioAzan: StateFlow<String> = _audioAzan.asStateFlow()

    private val _modeAzan = MutableStateFlow(getModeAzanSync())
    val modeAzan: StateFlow<String> = _modeAzan.asStateFlow()

    val gpsAuto: StateFlow<Boolean> = _gpsAuto.asStateFlow()

    fun getNamaKotaSync(): String = prefs.getString(KEY_NAMA_KOTA, "Bandung, ID") ?: "Bandung, ID"
    fun getLatitudeSync(): Double = Double.fromBits(prefs.getLong(KEY_LATITUDE, (-6.9175).toRawBits()))
    fun getLongitudeSync(): Double = Double.fromBits(prefs.getLong(KEY_LONGITUDE, (107.6191).toRawBits()))
    fun getMetodeSync(): String = prefs.getString(KEY_METODE, "KEMENAG_RI") ?: "KEMENAG_RI"
    fun getIhtiyatiSync(): Int = prefs.getInt(KEY_IHTIYATI, 2)
    fun getPengingatPuasaSync(): Boolean = prefs.getBoolean(KEY_PUASA, true)
    fun getAudioAzanSync(): String = prefs.getString(KEY_AUDIO_AZAN, "azan_makkah") ?: "azan_makkah"
    fun getModeAzanSync(): String = prefs.getString(KEY_MODE_AZAN, MODE_SUARA_ADZAN) ?: MODE_SUARA_ADZAN
    fun getGpsAutoSync(): Boolean = prefs.getBoolean(KEY_GPS_AUTO, true)

    /**
     * Seed state lokasi bersama sekali per proses. Dipanggil dari [init].
     * Nilai awal diambil dari SharedPreferences (sumber kebenaran yang sama
     * dengan getter sync), lalu disimpan ke StateFlow milik companion supaya
     * seluruh instance SalatPreferences berbagi state yang sama.
     */
    private fun seedLokasiBersama() {
        if (seeded) return
        synchronized(seedLock) {
            if (seeded) return
            _namaKota.value = getNamaKotaSync()
            _latitude.value = getLatitudeSync()
            _longitude.value = getLongitudeSync()
            _gpsAuto.value = getGpsAutoSync()
            seeded = true
        }
    }

    fun simpanLokasi(kota: String, lat: Double, lon: Double) {
        prefs.edit()
            .putString(KEY_NAMA_KOTA, kota)
            .putLong(KEY_LATITUDE, lat.toRawBits())
            .putLong(KEY_LONGITUDE, lon.toRawBits())
            .apply()
        _namaKota.value = kota
        _latitude.value = lat
        _longitude.value = lon
    }

    fun simpanMetode(metode: String) {
        prefs.edit().putString(KEY_METODE, metode).apply()
        _metodeSalat.value = metode
    }

    fun simpanIhtiyati(menit: Int) {
        prefs.edit().putInt(KEY_IHTIYATI, menit).apply()
        _ihtiyatiMenit.value = menit
    }

    fun simpanPengingatPuasa(aktif: Boolean) {
        prefs.edit().putBoolean(KEY_PUASA, aktif).apply()
        _pengingatPuasa.value = aktif
    }

    fun simpanAudioAzan(resName: String) {
        prefs.edit().putString(KEY_AUDIO_AZAN, resName).apply()
        _audioAzan.value = resName
    }

    fun simpanModeAzan(mode: String) {
        prefs.edit().putString(KEY_MODE_AZAN, mode).apply()
        _modeAzan.value = mode
    }

    fun simpanGpsAuto(aktif: Boolean) {
        prefs.edit().putBoolean(KEY_GPS_AUTO, aktif).apply()
        _gpsAuto.value = aktif
    }

    companion object {
        // ---- State lokasi BERSAMA untuk seluruh instance (per proses) ----
        // Sebelumnya tiap instance punya StateFlow sendiri sehingga update dari
        // satu layar tidak terlihat di layar lain. Nilai default di bawah sama
        // persis dengan default di getter sync, lalu di-seed dari SharedPreferences
        // oleh seedLokasiBersama() saat instance pertama dibuat.
        private val _namaKota = MutableStateFlow("Bandung, ID")
        private val _latitude = MutableStateFlow(-6.9175)
        private val _longitude = MutableStateFlow(107.6191)
        private val _gpsAuto = MutableStateFlow(true)

        @Volatile
        private var seeded = false
        private val seedLock = Any()

        // Mode notifikasi azan — disimpan di SharedPreferences, bukan state lokal,
        // supaya pilihan user tetap berlaku setelah aplikasi ditutup.
        // Nilai "AZAN"/"GETAR" dipertahankan agar kompatibel dengan yang sudah tersimpan.
        const val MODE_SUARA_ADZAN = "AZAN"
        const val MODE_GETAR = "GETAR"
        const val MODE_MATI = "MATI"
        private const val KEY_NAMA_KOTA = "nama_kota"
        private const val KEY_LATITUDE = "latitude"
        private const val KEY_LONGITUDE = "longitude"
        private const val KEY_METODE = "metode_salat"
        private const val KEY_IHTIYATI = "ihtiyati_menit"
        private const val KEY_PUASA = "pengingat_puasa"
        private const val KEY_AUDIO_AZAN = "audio_azan"
        private const val KEY_MODE_AZAN = "mode_azan"
        private const val KEY_GPS_AUTO = "gps_auto"
    }
}
package lat.pam.jejakibadah.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SalatPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("jejak_ibadah_salat_prefs", Context.MODE_PRIVATE)

    private val _namaKota = MutableStateFlow(getNamaKotaSync())
    val namaKota: StateFlow<String> = _namaKota.asStateFlow()

    private val _latitude = MutableStateFlow(getLatitudeSync())
    val latitude: StateFlow<Double> = _latitude.asStateFlow()

    private val _longitude = MutableStateFlow(getLongitudeSync())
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

    private val _gpsAuto = MutableStateFlow(getGpsAutoSync())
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
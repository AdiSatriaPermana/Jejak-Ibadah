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

    fun getNamaKotaSync(): String = prefs.getString(KEY_NAMA_KOTA, "Bandung, ID") ?: "Bandung, ID"
    fun getLatitudeSync(): Double = Double.fromBits(prefs.getLong(KEY_LATITUDE, (-6.9175).toRawBits()))
    fun getLongitudeSync(): Double = Double.fromBits(prefs.getLong(KEY_LONGITUDE, (107.6191).toRawBits()))
    fun getMetodeSync(): String = prefs.getString(KEY_METODE, "KEMENAG_RI") ?: "KEMENAG_RI"
    fun getIhtiyatiSync(): Int = prefs.getInt(KEY_IHTIYATI, 2)
    fun getPengingatPuasaSync(): Boolean = prefs.getBoolean(KEY_PUASA, true)
    fun getAudioAzanSync(): String = prefs.getString(KEY_AUDIO_AZAN, "azan_makkah") ?: "azan_makkah"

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

    companion object {
        private const val KEY_NAMA_KOTA = "nama_kota"
        private const val KEY_LATITUDE = "latitude"
        private const val KEY_LONGITUDE = "longitude"
        private const val KEY_METODE = "metode_salat"
        private const val KEY_IHTIYATI = "ihtiyati_menit"
        private const val KEY_PUASA = "pengingat_puasa"
        private const val KEY_AUDIO_AZAN = "audio_azan"
    }
}
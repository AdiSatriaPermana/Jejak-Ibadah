package lat.pam.jejakibadah.ui.components.settings

import androidx.compose.runtime.Composable

/**
 * KERANGKA — Bagian "Jadwal Salat & Azan" dari SettingsScreen (PDF modul 3).
 *
 * Pemilik tugas: Orang 4 (feat/autentikasi-keamanan-nav) membuat pemecahan file ini;
 * isinya diisi Orang 1 (kota/GPS, metode, koreksi ihtiyati, suara & mode azan).
 * Sumber: SettingsScreen.kt baris Kota (L325-328), Metode (L342-347), Azan (L431-437).
 */
@Composable
fun PrayerSection(
    selectedCity: String,
    gpsAuto: Boolean,
    calculationMethod: String,
    ihtiyatiMinutes: Int,
    azanMode: String,
    onCityChange: (String) -> Unit,
    onGpsAutoChange: (Boolean) -> Unit,
    onMethodChange: (String) -> Unit,
    onIhtiyatiChange: (Int) -> Unit,
    onAzanModeChange: (String) -> Unit,
) {
    TODO("Orang 4: pindahkan baris pengaturan salat/azan dari SettingsScreen → diisi Orang 1")
}

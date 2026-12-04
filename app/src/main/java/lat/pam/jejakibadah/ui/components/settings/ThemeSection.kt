package lat.pam.jejakibadah.ui.components.settings

import androidx.compose.runtime.Composable

/**
 * KERANGKA — Bagian "Tema Aplikasi" dari SettingsScreen (PDF modul 6).
 *
 * Pemilik tugas: Orang 4 (feat/autentikasi-keamanan-nav) membuat pemecahan file ini;
 * implementasi persistensinya dikerjakan Orang 2 (UserPreferencesRepository.setThemeMode).
 * Sumber: SettingsScreen.kt pemilih Terang/Gelap/Sistem.
 */
@Composable
fun ThemeSection(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
) {
    TODO("Orang 4: pindahkan pemilih tema dari SettingsScreen (persist ke DataStore — Orang 2)")
}

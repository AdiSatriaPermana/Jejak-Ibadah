package lat.pam.jejakibadah.ui.components.settings

import androidx.compose.runtime.Composable

/**
 * KERANGKA — Bagian "Data & Privasi" dari SettingsScreen (PDF modul 6).
 *
 * Pemilik tugas: Orang 4 (feat/autentikasi-keamanan-nav) membuat pemecahan file ini;
 * isinya diisi Orang 2 (ekspor CSV nyata via CsvExporter + hapus data nyata via clearAllLogs).
 * Sumber: SettingsScreen.kt tombol Ekspor CSV (L721-723) dan Hapus Semua Data (L1080-1083)
 * — keduanya saat ini hanya menampilkan toast palsu.
 */
@Composable
fun DataSection(
    onExportCsv: () -> Unit,
    onClearAllData: () -> Unit,
) {
    TODO("Orang 4: pindahkan tombol ekspor & hapus dari SettingsScreen → diisi Orang 2")
}

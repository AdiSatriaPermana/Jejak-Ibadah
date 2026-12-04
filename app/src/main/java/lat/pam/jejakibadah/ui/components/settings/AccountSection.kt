package lat.pam.jejakibadah.ui.components.settings

import androidx.compose.runtime.Composable

/**
 * KERANGKA — Bagian "Akun & Sesi" dari SettingsScreen (PDF modul 1).
 *
 * Pemilik tugas: Orang 4 (feat/autentikasi-keamanan-nav).
 * SettingsScreen.kt saat ini berukuran 1.251 baris dalam satu file — pindahkan
 * isi bagian kartu status akun, tombol Keluar, dan alur login ke sini agar
 * konflik merge antar anggota tim kecil.
 * Sumber: SettingsScreen.kt bagian akun (kartu status akun aktif + tombol Keluar).
 */
@Composable
fun AccountSection(
    isLoggedIn: Boolean,
    fullName: String,
    email: String,
    onLogout: () -> Unit,
) {
    TODO("Orang 4: pindahkan kartu status akun + sheet Keluar dari SettingsScreen")
}

package lat.pam.jejakibadah.ui.navigation

/**
 * KERANGKA — Daftar rute aplikasi (PDF modul: arsitektur).
 *
 * Pemilik tugas: Orang 4 (feat/autentikasi-keamanan-nav).
 * Saat ini rute berupa string literal di MainActivity.kt (L89-179):
 *   "onboarding", "settings", "tab_0".."tab_3"
 * dipilih lewat when(route) — bukan Navigation Compose seperti yang diklaim README.
 */
object Routes {
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"

    // Intro sekali jalan (welcome → fitur → izin) sebelum login
    const val WELCOME = "welcome"
    const val FITUR = "fitur"
    const val IZIN = "izin"

    // Tab utama (bottom navigation)
    const val BERANDA = "tab_0"
    const val JEJAK = "tab_1"
    const val DZIKIR = "tab_2"
    const val KIBLAT = "tab_3"

    const val SETTINGS = "settings"

    /** Semua rute untuk NavGraph. */
    val semua = listOf(ONBOARDING, LOGIN, WELCOME, FITUR, IZIN, BERANDA, JEJAK, DZIKIR, KIBLAT, SETTINGS)
}

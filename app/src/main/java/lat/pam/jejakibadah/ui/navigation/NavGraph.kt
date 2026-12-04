package lat.pam.jejakibadah.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

/**
 * KERANGKA — Navigation Compose (pengganti when(route) di MainActivity.kt L89-179).
 *
 * Pemilik tugas: Orang 4 (feat/autentikasi-keamanan-nav).
 * Dependensi androidx.navigation:navigation-compose:2.10.2 sudah ditambahkan ke gradle.
 *
 * Setelah NavGraph ini jadi:
 *  - MainActivity cukup memanggil JejakIbadahNavGraph(...) dan menghapus cabang when(route),
 *  - BackHandler manual (L80-86) tidak lagi diperlukan,
 *  - state sesi/login menentukankan startDestination (dibaca dari UserPreferencesRepository milik Orang 2).
 */
@Composable
fun JejakIbadahNavGraph(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Routes.ONBOARDING,
) {
    NavHost(navController = navController, startDestination = startDestination) {

        composable(Routes.ONBOARDING) {
            TODO("Orang 4: layar onboarding yang sekarang ada di MainActivity")
        }

        composable(Routes.LOGIN) {
            TODO("Orang 4: LoginScreen(onSuccess = { navController.navigate(Routes.BERANDA) { popUpTo(0) } })")
        }

        composable(Routes.BERANDA) {
            TODO("Orang 4: HomeScreen — hubungkan ke bottom navbar AppBottomNavbar")
        }

        composable(Routes.JEJAK) {
            TODO("Orang 4: JejakScreen")
        }

        composable(Routes.DZIKIR) {
            TODO("Orang 4: DzikirScreen")
        }

        composable(Routes.KIBLAT) {
            TODO("Orang 4: KiblatScreen")
        }

        composable(Routes.SETTINGS) {
            TODO("Orang 4: SettingsScreen dengan back stack yang benar")
        }
    }
}

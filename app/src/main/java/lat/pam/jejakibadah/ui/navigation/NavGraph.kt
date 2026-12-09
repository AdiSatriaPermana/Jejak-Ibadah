package lat.pam.jejakibadah.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import lat.pam.jejakibadah.AuthViewModel
import lat.pam.jejakibadah.DzikirScreen
import lat.pam.jejakibadah.FiturScreen
import lat.pam.jejakibadah.HomeScreen
import lat.pam.jejakibadah.IzinScreen
import lat.pam.jejakibadah.JejakScreen
import lat.pam.jejakibadah.KiblatScreen
import lat.pam.jejakibadah.LoginScreen
import lat.pam.jejakibadah.SettingsScreen
import lat.pam.jejakibadah.WelcomeScreen

@Composable
fun JejakIbadahNavGraph(
    authViewModel: AuthViewModel,
    isDarkTheme: Boolean,
    selectedThemeMode: Int,
    onThemeModeChange: (Int) -> Unit,
    onOnboardingCompleted: (Boolean) -> Unit,
    onPersistTab: (Int) -> Unit,
    onIzinSelesai: () -> Unit,
    onIntroCompleted: () -> Unit,
    navController: NavHostController = rememberNavController(),
    startDestination: String = Routes.ONBOARDING,
) {
    val authState by authViewModel.uiState.collectAsState()

    val navigateToMainTab: (Int) -> Unit = { tabIndex ->
        val targetRoute = when (tabIndex) {
            0 -> Routes.BERANDA
            1 -> Routes.JEJAK
            2 -> Routes.DZIKIR
            3 -> Routes.KIBLAT
            else -> Routes.BERANDA
        }
        onPersistTab(tabIndex)
        navController.navigate(targetRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Ketika login / register berhasil dan currentUser terisi, langsung masuk ke Beranda
    LaunchedEffect(authState.currentUser) {
        if (authState.currentUser != null) {
            onOnboardingCompleted(true)
            val currentRoute = navController.currentBackStackEntry?.destination?.route
            if (currentRoute == Routes.ONBOARDING || currentRoute == Routes.LOGIN) {
                navController.navigate(Routes.BERANDA) {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(tween(180)) },
        exitTransition = { fadeOut(tween(140)) },
        popEnterTransition = { fadeIn(tween(180)) },
        popExitTransition = { fadeOut(tween(140)) }
    ) {
        // ---- Alur intro sekali jalan: Selamat datang → Fitur → Izin ----
        composable(Routes.WELCOME) {
            WelcomeScreen(
                isDarkTheme = isDarkTheme,
                onToggleTheme = { onThemeModeChange(if (isDarkTheme) 0 else 1) },
                onMulai = { navController.navigate(Routes.FITUR) }
            )
        }

        composable(Routes.FITUR) {
            FiturScreen(
                isDarkTheme = isDarkTheme,
                onToggleTheme = { onThemeModeChange(if (isDarkTheme) 0 else 1) },
                onKembali = { navController.popBackStack() },
                onLanjut = { navController.navigate(Routes.IZIN) }
            )
        }

        composable(Routes.IZIN) {
            IzinScreen(
                isDarkTheme = isDarkTheme,
                onToggleTheme = { onThemeModeChange(if (isDarkTheme) 0 else 1) },
                onKembali = { navController.popBackStack() },
                onIzinSelesai = onIzinSelesai,
                onSelesai = {
                    // Tandai intro selesai (hanya sekali seumur hidup aplikasi)
                    onIntroCompleted()
                    // Sudah masuk (sesi tersimpan) → Beranda, selain itu → Login
                    val target = if (authState.currentUser != null) {
                        Routes.BERANDA
                    } else {
                        Routes.ONBOARDING
                    }
                    navController.navigate(target) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ONBOARDING) {
            LoginScreen(
                authViewModel = authViewModel,
                isDarkTheme = isDarkTheme,
                onToggleTheme = { onThemeModeChange(if (isDarkTheme) 0 else 1) },
                onLoginSuccess = {
                    onOnboardingCompleted(true)
                    navController.navigate(Routes.BERANDA) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onContinueOffline = {
                    authViewModel.continueAsOfflineGuest()
                    onOnboardingCompleted(true)
                    navController.navigate(Routes.BERANDA) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateBack = {
                    onOnboardingCompleted(true)
                    navController.navigate(Routes.BERANDA) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                authViewModel = authViewModel,
                isDarkTheme = isDarkTheme,
                onToggleTheme = { onThemeModeChange(if (isDarkTheme) 0 else 1) },
                onLoginSuccess = {
                    onOnboardingCompleted(true)
                    navController.navigate(Routes.BERANDA) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onContinueOffline = {
                    authViewModel.continueAsOfflineGuest()
                    onOnboardingCompleted(true)
                    navController.navigate(Routes.BERANDA) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Routes.BERANDA) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Routes.BERANDA) {
            HomeScreen(
                isDarkTheme = isDarkTheme,
                onNavigateTab = navigateToMainTab,
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.JEJAK) {
            JejakScreen(
                isDarkTheme = isDarkTheme,
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onNavigateTab = navigateToMainTab
            )
        }

        composable(Routes.DZIKIR) {
            DzikirScreen(
                isDarkTheme = isDarkTheme,
                onNavigateTab = navigateToMainTab
            )
        }

        composable(Routes.KIBLAT) {
            KiblatScreen(
                isDarkTheme = isDarkTheme,
                onNavigateTab = navigateToMainTab
            )
        }

        composable(
            route = Routes.SETTINGS,
            enterTransition = {
                fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 18 }
            },
            exitTransition = {
                fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 18 }
            },
            popEnterTransition = { fadeIn(tween(180)) },
            popExitTransition = {
                fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 18 }
            }
        ) {
            SettingsScreen(
                selectedThemeMode = selectedThemeMode,
                userEmail = authState.currentUser?.email,
                onThemeModeChange = onThemeModeChange,
                onOpenLogin = {
                    navController.navigate(Routes.LOGIN) {
                        launchSingleTop = true
                    }
                },
                onLogout = {
                    authViewModel.logout()
                    onOnboardingCompleted(false)
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
package lat.pam.jejakibadah

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lat.pam.jejakibadah.ui.navigation.JejakIbadahNavGraph
import lat.pam.jejakibadah.ui.navigation.Routes
import lat.pam.jejakibadah.ui.theme.JejakIbadahTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val authViewModel: AuthViewModel = viewModel()
            val preferences = remember { (applicationContext as JejakIbadahApplication).preferences }
            val scope = rememberCoroutineScope()

            val themeModeTersimpan by preferences.themeMode.collectAsState(initial = "SYSTEM")
            val themeMode = when (themeModeTersimpan) {
                "LIGHT" -> 0
                "DARK" -> 1
                else -> 2
            }
            val simpanTema: (Int) -> Unit = { index ->
                val mode = when (index) {
                    0 -> "LIGHT"
                    1 -> "DARK"
                    else -> "SYSTEM"
                }
                scope.launch { preferences.setThemeMode(mode) }
            }

            // Tentukan startDestination sekali saat aplikasi dibuka dari DataStore
            var startDestination by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                val masuk = preferences.isLoggedIn.first()
                val onboarding = preferences.onboardingDone.first()
                val savedTab = preferences.currentTab.first()

                startDestination = if (!onboarding && !masuk) {
                    Routes.ONBOARDING
                } else {
                    when (savedTab) {
                        0 -> Routes.BERANDA
                        1 -> Routes.JEJAK
                        2 -> Routes.DZIKIR
                        3 -> Routes.KIBLAT
                        else -> Routes.BERANDA
                    }
                }
            }

            val useDarkTheme = when (themeMode) {
                0 -> false
                1 -> true
                else -> isSystemInDarkTheme()
            }

            DisposableEffect(useDarkTheme) {
                this@MainActivity.enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { useDarkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                        android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
                    ) { useDarkTheme }
                )
                onDispose { }
            }

            JejakIbadahTheme(darkTheme = useDarkTheme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    val initialRoute = startDestination
                    if (initialRoute != null) {
                        JejakIbadahNavGraph(
                            authViewModel = authViewModel,
                            isDarkTheme = useDarkTheme,
                            selectedThemeMode = themeMode,
                            onThemeModeChange = simpanTema,
                            onOnboardingCompleted = { selesai ->
                                scope.launch { preferences.setOnboardingDone(selesai) }
                            },
                            onPersistTab = { tab ->
                                scope.launch { preferences.setCurrentTab(tab) }
                            },
                            startDestination = initialRoute
                        )
                    }
                }
            }
        }
    }
}
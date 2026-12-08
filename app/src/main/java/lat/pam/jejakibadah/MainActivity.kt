package lat.pam.jejakibadah

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lat.pam.jejakibadah.service.alarm.AzanAlarmScheduler
import lat.pam.jejakibadah.service.location.LocationTracker
import lat.pam.jejakibadah.ui.theme.JejakIbadahTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val coroutineScope = rememberCoroutineScope()
            val locationTracker = remember { LocationTracker(context) }
            val azanScheduler = remember { AzanAlarmScheduler(context) }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                coroutineScope.launch {
                    locationTracker.ambilLokasiTerakhir()
                    azanScheduler.jadwalkanSemuaHarian()
                }
            }

            // Minta izin GPS & Notifikasi + jadwalkan alarm harian saat aplikasi dibuka
            LaunchedEffect(Unit) {
                val permissionsToRequest = buildList {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()

                permissionLauncher.launch(permissionsToRequest)
                locationTracker.ambilLokasiTerakhir()
                azanScheduler.jadwalkanSemuaHarian()
            }

            val authViewModel: AuthViewModel = viewModel()
            val authState by authViewModel.uiState.collectAsState()

            // 0 = Terang, 1 = Gelap, 2 = Sistem — kini disimpan di DataStore
            // (Fase 8 — Orang 2): pilihan tema bertahan setelah aplikasi dibuka ulang.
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
            var showSettings by rememberSaveable { mutableStateOf(false) }

            // --- Sesi, onboarding & tab dari DataStore (Fase 9 — Orang 2) ---
            // Dulu sesi disimpan di SharedPreferences (AuthViewModel) dan
            // currentTab/isOnboardingCompleted di rememberSaveable — keduanya
            // hilang saat aplikasi ditutup.
            var sesiAwal by remember { mutableStateOf<Pair<Boolean, Boolean>?>(null) }
            LaunchedEffect(Unit) {
                val masuk = preferences.isLoggedIn.first()
                val onboarding = preferences.onboardingDone.first()
                sesiAwal = onboarding to masuk
            }
            val currentTabTersimpan by preferences.currentTab.collectAsState(initial = 0)

            // Override lokal agar respons UI seketika; DataStore tetap sumber bawaan.
            var onboardingLokal by remember { mutableStateOf<Boolean?>(null) }
            var currentTabLokal by remember { mutableStateOf<Int?>(null) }

            val isOnboardingCompleted = onboardingLokal
                ?: sesiAwal?.let { (onboarding, masuk) -> onboarding || masuk }
                ?: false
            val currentTab = currentTabLokal ?: currentTabTersimpan

            val setOnboarding: (Boolean) -> Unit = { selesai ->
                onboardingLokal = selesai
                scope.launch { preferences.setOnboardingDone(selesai) }
            }
            val pindahTab: (Int) -> Unit = { tab ->
                currentTabLokal = tab
                scope.launch { preferences.setCurrentTab(tab) }
            }

            // Tampilkan layar "loading" sampai sesi terbaca — menutup bug gerbang
            // login yang sempat kedip/tersangkut di L67-70 (dulu L67-70 membaca
            // SharedPreferences yang sudah tidak dipakai).
            val menungguSesi = onboardingLokal == null && sesiAwal == null

            // Jika sesi login tersimpan di DataStore, lewati layar Login otomatis.
            // Catatan: inilah jalur navigasi setelah login/daftar — LoginScreen
            // tidak pernah memanggil onLoginSuccess (bug lama di L67-70).
            LaunchedEffect(authState.currentUser) {
                if (authState.currentUser != null) {
                    setOnboarding(true)
                }
            }

            val useDarkTheme = when (themeMode) {
                0 -> false
                1 -> true
                else -> isSystemInDarkTheme()
            }

            // System bar (status bar & nav bar) mengikuti tema APLIKASI, bukan tema sistem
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

            // Menyimpan state tiap tab (posisi scroll, rememberSaveable) saat pindah tab
            val saveableStateHolder = rememberSaveableStateHolder()

            // Menangani tombol Back sistem agar tidak langsung keluar aplikasi
            BackHandler(enabled = showSettings || currentTab != 0) {
                if (showSettings) {
                    showSettings = false
                } else if (currentTab != 0) {
                    pindahTab(0)
                }
            }

            JejakIbadahTheme(darkTheme = useDarkTheme) {
                val screenRouteKey = when {
                    // Kotak kosong sesaat hingga DataStore terbaca (Fase 9) —
                    // mencegah layar Login kedip di awal aplikasi.
                    menungguSesi -> "loading"
                    !isOnboardingCompleted -> "onboarding"
                    showSettings -> "settings"
                    else -> "tab_$currentTab"
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AnimatedContent(
                        targetState = screenRouteKey,
                        transitionSpec = {
                            if (targetState == "settings" || initialState == "settings") {
                                (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 18 })
                                    .togetherWith(fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 18 })
                            } else {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                            }
                        },
                        label = "screen_transition"
                    ) { route ->
                        when (route) {
                            "loading" -> {
                                // Kotak kosong; warna latar sudah di Box induk.
                                Box(modifier = Modifier.fillMaxSize())
                            }
                            "onboarding" -> {
                                LoginScreen(
                                    authViewModel = authViewModel,
                                    isDarkTheme = useDarkTheme,
                                    onToggleTheme = {
                                        simpanTema(if (useDarkTheme) 0 else 1)
                                    },
                                    onLoginSuccess = {
                                        setOnboarding(true)
                                    },
                                    onContinueOffline = {
                                        authViewModel.continueAsOfflineGuest()
                                        setOnboarding(true)
                                    },
                                    onNavigateBack = {
                                        setOnboarding(true)
                                    }
                                )
                            }
                            "settings" -> {
                                SettingsScreen(
                                    selectedThemeMode = themeMode,
                                    userEmail = authState.currentUser?.email,
                                    onThemeModeChange = simpanTema,
                                    onOpenLogin = {
                                        showSettings = false
                                        setOnboarding(false)
                                    },
                                    onLogout = {
                                        authViewModel.logout()
                                        showSettings = false
                                        setOnboarding(false)
                                    },
                                    onNavigateBack = { showSettings = false }
                                )
                            }
                            else -> {
                                val tabIndex = route.removePrefix("tab_").toIntOrNull() ?: 0
                                saveableStateHolder.SaveableStateProvider(tabIndex) {
                                    when (tabIndex) {
                                        0 -> HomeScreen(
                                            isDarkTheme = useDarkTheme,
                                            onNavigateTab = { pindahTab(it) },
                                            onOpenSettings = { showSettings = true }
                                        )
                                        1 -> JejakScreen(
                                            isDarkTheme = useDarkTheme,
                                            onOpenSettings = { showSettings = true },
                                            onNavigateTab = { pindahTab(it) }
                                        )
                                        2 -> DzikirScreen(
                                            isDarkTheme = useDarkTheme,
                                            onNavigateTab = { pindahTab(it) }
                                        )
                                        3 -> KiblatScreen(
                                            isDarkTheme = useDarkTheme,
                                            onNavigateTab = { pindahTab(it) }
                                        )
                                        else -> HomeScreen(
                                            isDarkTheme = useDarkTheme,
                                            onNavigateTab = { pindahTab(it) },
                                            onOpenSettings = { showSettings = true }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
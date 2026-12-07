package lat.pam.jejakibadah

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lat.pam.jejakibadah.ui.components.settings.AccountSection
import lat.pam.jejakibadah.ui.components.settings.DataSection
import lat.pam.jejakibadah.ui.components.settings.PrayerSection
import lat.pam.jejakibadah.ui.components.settings.ThemeSection
import lat.pam.jejakibadah.ui.theme.*
import lat.pam.jejakibadah.util.CsvExporter

@Composable
fun SettingsScreen(
    selectedThemeMode: Int = 2,
    userEmail: String? = null,
    onThemeModeChange: (Int) -> Unit = {},
    onOpenLogin: () -> Unit = {},
    onLogout: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val isDark = when (selectedThemeMode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }

    val context = LocalContext.current
    val repository = remember {
        (context.applicationContext as JejakIbadahApplication).ibadahRepository
    }
    val preferences = remember {
        (context.applicationContext as JejakIbadahApplication).preferences
    }
    val scope = rememberCoroutineScope()

    val userEmailSesi by preferences.userEmail.collectAsState(initial = "")
    val userNameSesi by preferences.userName.collectAsState(initial = "")
    val isLoggedInSesi by preferences.isLoggedIn.collectAsState(initial = false)
    val emailAkun = userEmail?.takeIf { it.isNotBlank() }
        ?: userEmailSesi.takeIf { it.isNotBlank() }
    val isSignedIn = emailAkun != null || isLoggedInSesi

    var selectedCity by remember { mutableStateOf("Bandung, Jawa Barat") }
    var gpsAuto by remember { mutableStateOf(true) }
    var calculationMethod by remember { mutableStateOf("Kemenag RI") }
    var ihtiyatiMinutes by remember { mutableIntStateOf(2) }
    var azanMode by remember { mutableStateOf("Azan Penuh") }
    var hijriCorrection by remember { mutableIntStateOf(0) }
    var sunnahFastingReminder by remember { mutableStateOf(true) }
    var statusToastMessage by remember { mutableStateOf<String?>(null) }

    val activeAccent = if (isDark) BrandCyan else BrandBlue

    val themeModeLabel = when (selectedThemeMode) {
        0 -> "Terang"
        1 -> "Gelap"
        else -> "Sistem"
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            onClick = onNavigateBack,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Text(
                            text = "Pengaturan",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isDark) Color(0xFF0C2340) else Color(0xFFEFF6FF))
                            .border(
                                1.dp,
                                if (isDark) BrandCyan.copy(alpha = 0.35f) else Color(0xFFDBEAFE),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "v1.0.0",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = activeAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    AccountSection(
                        isLoggedIn = isSignedIn,
                        fullName = userNameSesi,
                        email = emailAkun ?: userEmailSesi,
                        onLogout = {
                            onLogout()
                            statusToastMessage = "Berhasil keluar. Kini menggunakan Mode Offline Lokal."
                        },
                        onOpenLogin = onOpenLogin
                    )
                }

                if (statusToastMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) EmeraldBgDark else EmeraldBgLight,
                            border = BorderStroke(
                                1.dp,
                                if (isDark) EmeraldDark.copy(alpha = 0.4f) else EmeraldLight.copy(alpha = 0.35f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isDark) EmeraldDark else EmeraldLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = statusToastMessage ?: "",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isDark) EmeraldDark else EmeraldLight,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Tutup",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = activeAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .clickable { statusToastMessage = null }
                                        .padding(start = 6.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    PrayerSection(
                        selectedCity = selectedCity,
                        gpsAuto = gpsAuto,
                        calculationMethod = calculationMethod,
                        ihtiyatiMinutes = ihtiyatiMinutes,
                        azanMode = azanMode,
                        onCityChange = { selectedCity = it },
                        onGpsAutoChange = { gpsAuto = it },
                        onMethodChange = { calculationMethod = it },
                        onIhtiyatiChange = { ihtiyatiMinutes = it },
                        onAzanModeChange = { azanMode = it }
                    )
                }

                item {
                    ThemeSection(
                        themeMode = themeModeLabel,
                        onThemeModeChange = { label ->
                            val modeIndex = when (label) {
                                "Terang" -> 0
                                "Gelap" -> 1
                                else -> 2
                            }
                            onThemeModeChange(modeIndex)
                        },
                        hijriCorrection = hijriCorrection,
                        onHijriCorrectionChange = { hijriCorrection = it },
                        sunnahFastingReminder = sunnahFastingReminder,
                        onSunnahFastingReminderChange = { sunnahFastingReminder = it }
                    )
                }

                item {
                    DataSection(
                        onExportCsv = {
                            scope.launch {
                                val logs = repository.allLogs.first()
                                if (logs.isEmpty()) {
                                    statusToastMessage = "Belum ada riwayat ibadah untuk diekspor."
                                    return@launch
                                }
                                runCatching {
                                    val namaPerId = repository.jenisIbadahAktif.first()
                                        .associate { it.id to it.nama }
                                    val berkas = CsvExporter.eksporRiwayatCsv(context, logs, namaPerId)
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        berkas
                                    )
                                    val bagikan = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "Riwayat Ibadah — Jejak Ibadah")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(bagikan, "Bagikan riwayat ibadah")
                                    )
                                }.onSuccess {
                                    statusToastMessage = "CSV diekspor — pilih aplikasi untuk membagikannya."
                                }.onFailure {
                                    statusToastMessage = "Gagal mengekspor CSV: ${it.message}"
                                }
                            }
                        },
                        onClearAllData = {
                            scope.launch {
                                repository.hapusSemuaData()
                                statusToastMessage = "Semua data ibadah lokal berhasil direset."
                            }
                        },
                        onShowAboutInfo = {
                            statusToastMessage = "Jejak Ibadah v1.0.0 — Bebas iklan & privasi terjaga."
                        }
                    )
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isSignedIn) "Terenkripsi & Tersinkronisasi" else "Aman & Privat (Mode Lokal)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = activeAccent
                            )
                        }
                        Text(
                            text = if (isSignedIn) {
                                "Data ibadah dicadangkan otomatis ke akun Anda"
                            } else {
                                "Data tersimpan aman di perangkat Anda"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
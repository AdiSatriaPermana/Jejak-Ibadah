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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lat.pam.jejakibadah.data.local.SalatPreferences
import lat.pam.jejakibadah.service.alarm.AzanAlarmScheduler
import lat.pam.jejakibadah.service.alarm.AzanReceiver
import lat.pam.jejakibadah.service.location.LocationTracker
import lat.pam.jejakibadah.util.CsvExporter
import lat.pam.jejakibadah.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    selectedThemeMode: Int = 2,
    userEmail: String? = null,
    onThemeModeChange: (Int) -> Unit = {},
    onOpenLogin: () -> Unit = {},
    onLogout: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val salatPrefs = remember { SalatPreferences(context) }
    val locationTracker = remember { LocationTracker(context) }
    val azanScheduler = remember { AzanAlarmScheduler(context) }

    val isDark = when (selectedThemeMode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }

    // --- Data NYATA dari Room (Fase 8 — Orang 2) ---
    // `context` sudah dideklarasi di atas.
    val repository = remember {
        (context.applicationContext as JejakIbadahApplication).ibadahRepository
    }
    val preferences = remember {
        (context.applicationContext as JejakIbadahApplication).preferences
    }
    val scope = rememberCoroutineScope()

    // --- Kartu akun membaca sesi dari DataStore (Fase 9 — Orang 2) ---
    // `userEmail` dari MainActivity hanya menangani sesi in-memory
    // ("Ingat saya" matang); bila kosong, jatuh ke DataStore.
    val userEmailSesi by preferences.userEmail.collectAsState(initial = "")
    val isLoggedInSesi by preferences.isLoggedIn.collectAsState(initial = false)
    val emailAkun = userEmail?.takeIf { it.isNotBlank() }
        ?: userEmailSesi.takeIf { it.isNotBlank() }
    val isSignedIn = emailAkun != null || isLoggedInSesi

    // State Interaktif tersambung langsung ke SalatPreferences
    val selectedCity by salatPrefs.namaKota.collectAsState()
    val metodeCode by salatPrefs.metodeSalat.collectAsState()
    val ihtiyatiMinutes by salatPrefs.ihtiyatiMenit.collectAsState()
    val sunnahFastingReminder by salatPrefs.pengingatPuasa.collectAsState()
    val selectedAzanAudio by salatPrefs.audioAzan.collectAsState()

    var gpsAuto by remember { mutableStateOf(true) }
    var azanMode by remember { mutableStateOf("Azan Penuh") }
    var hijriCorrection by remember { mutableIntStateOf(0) }

    val calculationMethodLabel = when (metodeCode) {
        "MWL" -> "MWL (Rabithah)"
        "UMM_AL_QURA" -> "Umm al-Qura"
        else -> "Kemenag RI"
    }

    val daftarAudioAzan = remember {
        listOf(
            Triple("azan_makkah", "Makkah Al-Mukarramah", "Masjidil Haram • Syekh Ali Mulla"),
            Triple("azan_madinah", "Madinah Al-Munawwarah", "Masjid Nabawi • Syekh Essam Bukhari"),
            Triple("azan_mishary", "Mishary Rashid Alafasy", "Kuwait • Irama Hijaz Lembut"),
            Triple("azan_subuh", "Azan Subuh (At-Tathwib)", "Lafaz Ash-shalatu khairum minan-naum")
        )
    }

    val labelAudioAktif = daftarAudioAzan.firstOrNull { it.first == selectedAzanAudio }?.second
        ?: "Makkah Al-Mukarramah"

    // State BottomSheet Konfirmasi & Info
    var showAzanPickerSheet by remember { mutableStateOf(false) }
    var showResetSheet by remember { mutableStateOf(false) }
    var showAntiDelaySheet by remember { mutableStateOf(false) }
    var showLogoutSheet by remember { mutableStateOf(false) }
    var statusToastMessage by remember { mutableStateOf<String?>(null) }

    val activeAccent = if (isDark) BrandCyan else BrandBlue
    val iconContainerBg = if (isDark) Color(0xFF0C2340) else Color(0xFFEFF6FF)
    val iconContainerBorder = if (isDark) BrandCyan.copy(alpha = 0.28f) else Color(0xFFDBEAFE)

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
                // Kartu Status Akun & Pencadangan Cloud
                item {
                    Surface(
                        onClick = {
                            if (isSignedIn) {
                                showLogoutSheet = true
                            } else {
                                onOpenLogin()
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = if (isSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.Person,
                                    tint = if (isSignedIn) (if (isDark) EmeraldDark else EmeraldLight) else activeAccent,
                                    bg = if (isSignedIn) (if (isDark) EmeraldBgDark else EmeraldBgLight) else iconContainerBg,
                                    border = if (isSignedIn) (if (isDark) EmeraldDark.copy(alpha = 0.4f) else EmeraldLight.copy(alpha = 0.35f)) else iconContainerBorder
                                )
                                Column {
                                    Text(
                                        text = if (isSignedIn) (emailAkun ?: userEmailSesi) else "Mode Offline Lokal",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (isSignedIn) {
                                            "Pencadangan streak & ibadah aktif"
                                        } else {
                                            "Masuk akun untuk cadangkan streak ke cloud"
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSignedIn) {
                                            if (isDark) Color(0xFF450A0A) else Color(0xFFFEF2F2)
                                        } else {
                                            BrandBlue
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (isSignedIn) "Keluar" else "Masuk",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSignedIn) {
                                        if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
                                    } else {
                                        Color.White
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Banner feedback singkat jika ada aksi yang ditekan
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

                // =========================================================
                // SECTION 1: JADWAL & AZAN
                // =========================================================
                item {
                    SettingsSectionBlock(title = "JADWAL & AZAN") {
                        SettingsNavigationRow(
                            icon = Icons.Rounded.LocationOn,
                            title = "Kota & Koordinat",
                            subtitle = selectedCity,
                            badgeText = if (gpsAuto) "Otomatis (GPS)" else "Manual",
                            isPillBadge = true,
                            isDark = isDark,
                            iconBg = iconContainerBg,
                            iconBorder = iconContainerBorder,
                            onClick = {
                                gpsAuto = !gpsAuto
                                if (gpsAuto) {
                                    coroutineScope.launch {
                                        val loc = locationTracker.ambilLokasiTerakhir()
                                        azanScheduler.jadwalkanSemuaHarian()
                                        statusToastMessage = if (loc != null) {
                                            "Lokasi GPS diperbarui & alarm azan dijadwalkan ulang"
                                        } else {
                                            "Menggunakan lokasi tersimpan terakhir"
                                        }
                                    }
                                } else {
                                    salatPrefs.simpanLokasi("Jakarta Pusat, ID", -6.1862, 106.8341)
                                    azanScheduler.jadwalkanSemuaHarian()
                                    statusToastMessage = "Lokasi diubah ke Jakarta Pusat, ID"
                                }
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        SettingsNavigationRow(
                            icon = Icons.Rounded.Settings,
                            title = "Metode Perhitungan",
                            subtitle = null,
                            badgeText = calculationMethodLabel,
                            isPillBadge = false,
                            isDark = isDark,
                            iconBg = iconContainerBg,
                            iconBorder = iconContainerBorder,
                            onClick = {
                                val nextCode = when (metodeCode) {
                                    "KEMENAG_RI" -> "MWL"
                                    "MWL" -> "UMM_AL_QURA"
                                    else -> "KEMENAG_RI"
                                }
                                salatPrefs.simpanMetode(nextCode)
                                azanScheduler.jadwalkanSemuaHarian()
                                statusToastMessage = "Metode diperbarui & alarm dijadwalkan ulang"
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        // Koreksi Ihtiyati (+2 Menit stepper)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = Icons.Rounded.CheckCircle,
                                    tint = activeAccent,
                                    bg = iconContainerBg,
                                    border = iconContainerBorder
                                )
                                Text(
                                    text = "Koreksi Ihtiyati",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDark) DarkCanvas else Color(0xFFF1F5F9))
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Kurangi",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable {
                                            if (ihtiyatiMinutes > 0) {
                                                salatPrefs.simpanIhtiyati(ihtiyatiMinutes - 1)
                                                azanScheduler.jadwalkanSemuaHarian()
                                            }
                                        }
                                )
                                Text(
                                    text = "+$ihtiyatiMinutes Menit",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Tambah",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable {
                                            if (ihtiyatiMinutes < 5) {
                                                salatPrefs.simpanIhtiyati(ihtiyatiMinutes + 1)
                                                azanScheduler.jadwalkanSemuaHarian()
                                            }
                                        }
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        SettingsNavigationRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Mode Notifikasi Azan",
                            subtitle = "Subuh, Zuhur, Asar, Magrib, Isya",
                            badgeText = azanMode,
                            isPillBadge = false,
                            isDark = isDark,
                            iconBg = iconContainerBg,
                            iconBorder = iconContainerBorder,
                            onClick = {
                                azanMode = when (azanMode) {
                                    "Azan Penuh" -> "Takbir Singkat"
                                    "Takbir Singkat" -> "Getar Saja"
                                    else -> "Azan Penuh"
                                }
                                azanScheduler.jadwalkanSemuaHarian()
                                statusToastMessage = "Mode azan diubah ke $azanMode"
                            }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        // Pilihan Variasi Suara Muadzin
                        SettingsNavigationRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Pilihan Suara Muadzin",
                            subtitle = "Pilih lantunan azan sesuai selera",
                            badgeText = labelAudioAktif,
                            isPillBadge = true,
                            isDark = isDark,
                            iconBg = iconContainerBg,
                            iconBorder = iconContainerBorder,
                            onClick = { showAzanPickerSheet = true }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        // Tombol Tes Bunyi & Notifikasi Azan
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val testIntent = Intent(context, AzanReceiver::class.java).apply {
                                        action = AzanReceiver.ACTION_AZAN_ALARM
                                        putExtra(AzanReceiver.EXTRA_WAKTU_SALAT, "MAGRIB")
                                        putExtra(AzanReceiver.EXTRA_IS_TEST, true)
                                    }
                                    context.sendBroadcast(testIntent)
                                    statusToastMessage = "Menguji notifikasi & suara: $labelAudioAktif"
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Text(
                                    text = "Tes Bunyi & Notifikasi Azan",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    AzanReceiver.hentikanAudio()
                                    statusToastMessage = "Audio azan dihentikan."
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Text(
                                    text = "Stop",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        // Panduan Anti-Delay Notifikasi
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isDark) Color(0xFF281C0E).copy(alpha = 0.45f) else Color(0xFFFFFBEB))
                                .clickable { showAntiDelaySheet = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = Icons.Rounded.Warning,
                                    tint = if (isDark) AmberDark else AmberLight,
                                    bg = if (isDark) Color(0xFF451A03).copy(alpha = 0.65f) else Color(0xFFFEF3C7),
                                    border = if (isDark) AmberDark.copy(alpha = 0.35f) else Color(0xFFFDE68A)
                                )
                                Column {
                                    Text(
                                        text = "Panduan Anti-Delay Notifikasi",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Xiaomi, Oppo, Vivo, Samsung",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF451A03) else Color(0xFFFEF3C7))
                                        .border(
                                            1.dp,
                                            if (isDark) AmberDark.copy(alpha = 0.4f) else Color(0xFFFCD34D),
                                            CircleShape
                                        )
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Info Penting",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) AmberDark else Color(0xFFB45309),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // =========================================================
                // SECTION 2: TAMPILAN & KALENDER
                // =========================================================
                item {
                    SettingsSectionBlock(title = "TAMPILAN & KALENDER") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = Icons.Rounded.Star,
                                    tint = activeAccent,
                                    bg = iconContainerBg,
                                    border = iconContainerBorder
                                )
                                Text(
                                    text = "Tema Aplikasi",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isDark) DarkCanvas else Color(0xFFF1F5F9))
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val themeOptions = listOf("Terang", "Gelap", "Sistem")
                                themeOptions.forEachIndexed { index, label ->
                                    val active = selectedThemeMode == index
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (active) BrandBlue else Color.Transparent)
                                            .clickable { onThemeModeChange(index) }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        // Koreksi Tanggal Hijriah (-1 / 0 Hari / +1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = Icons.Rounded.DateRange,
                                    tint = activeAccent,
                                    bg = iconContainerBg,
                                    border = iconContainerBorder
                                )
                                Text(
                                    text = "Koreksi Tanggal Hijriah",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isDark) DarkCanvas else Color(0xFFF1F5F9))
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                                    .padding(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "-1",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clickable { hijriCorrection = -1 }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isDark) DarkSubCard else Color.White)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "${if (hijriCorrection > 0) "+$hijriCorrection" else hijriCorrection} Hari",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Text(
                                    text = "+1",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clickable { hijriCorrection = 1 }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        // Pengingat Puasa Sunnah
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = Icons.Rounded.Notifications,
                                    tint = activeAccent,
                                    bg = iconContainerBg,
                                    border = iconContainerBorder
                                )
                                Column {
                                    Text(
                                        text = "Pengingat Puasa Sunnah",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Senin-Kamis & Ayyamul Bidh",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Switch(
                                checked = sunnahFastingReminder,
                                onCheckedChange = { salatPrefs.simpanPengingatPuasa(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = BrandBlue
                                )
                            )
                        }
                    }
                }

                // =========================================================
                // SECTION 3: DATA & PRIVASI
                // =========================================================
                item {
                    SettingsSectionBlock(title = "DATA & PRIVASI") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // Fase 8: tulis CSV nyata lalu bagikan via FileProvider.
                                    scope.launch {
                                        val logs = repository.allLogs.first()
                                        if (logs.isEmpty()) {
                                            statusToastMessage =
                                                "Belum ada riwayat ibadah untuk diekspor."
                                            return@launch
                                        }
                                        runCatching {
                                            val namaPerId = repository.jenisIbadahAktif.first()
                                                .associate { it.id to it.nama }
                                            val berkas =
                                                CsvExporter.eksporRiwayatCsv(context, logs, namaPerId)
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                berkas
                                            )
                                            val bagikan = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/csv"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                putExtra(
                                                    Intent.EXTRA_SUBJECT,
                                                    "Riwayat Ibadah — Jejak Ibadah"
                                                )
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(
                                                    bagikan,
                                                    "Bagikan riwayat ibadah"
                                                )
                                            )
                                        }.onSuccess {
                                            statusToastMessage =
                                                "CSV diekspor — pilih aplikasi untuk membagikannya."
                                        }.onFailure {
                                            statusToastMessage =
                                                "Gagal mengekspor CSV: ${it.message}"
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = Icons.Rounded.Share,
                                    tint = activeAccent,
                                    bg = iconContainerBg,
                                    border = iconContainerBorder
                                )
                                Text(
                                    text = "Ekspor Riwayat Ibadah",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isDark) DarkCanvas else Color(0xFFF1F5F9))
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "CSV / Excel",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    statusToastMessage = "Jejak Ibadah v1.0.0 — Bebas iklan & privasi terjaga."
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = Icons.Rounded.Info,
                                    tint = activeAccent,
                                    bg = iconContainerBg,
                                    border = iconContainerBorder
                                )
                                Column {
                                    Text(
                                        text = "Tentang Jejak Ibadah",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Versi 1.0.0 • Bebas Iklan & Pelacak",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showResetSheet = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                SettingsLeadingIcon(
                                    icon = Icons.Rounded.Delete,
                                    tint = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626),
                                    bg = if (isDark) Color(0xFF450A0A).copy(alpha = 0.65f) else Color(0xFFFEF2F2),
                                    border = if (isDark) Color(0xFF991B1B).copy(alpha = 0.5f) else Color(0xFFFECACA)
                                )
                                Column {
                                    Text(
                                        text = "Hapus Semua Data",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
                                    )
                                    Text(
                                        text = "Reset total semua histori ibadah lokal",
                                        fontSize = 10.sp,
                                        color = if (isDark) Color(0xFFFCA5A5).copy(alpha = 0.7f) else Color(0xFFEF4444)
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFFF87171) else Color(0xFFEF4444),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // =========================================================
                // FOOTER PRIVACY GUARANTEE
                // =========================================================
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

    // BottomSheet Pemilih Audio Azan Sesuai Selera User
    if (showAzanPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                AzanReceiver.hentikanAudio()
                showAzanPickerSheet = false
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pilih Suara Muadzin",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ketuk untuk memilih atau tekan Pratinjau untuk mendengar suara:",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                daftarAudioAzan.forEach { (resName, title, desc) ->
                    val isSelected = selectedAzanAudio == resName
                    Surface(
                        onClick = {
                            salatPrefs.simpanAudioAzan(resName)
                            statusToastMessage = "Suara azan diatur ke $title"
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) BrandBlue.copy(alpha = 0.1f) else MaterialTheme.colorScheme.background,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) BrandBlue else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) activeAccent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = desc,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    salatPrefs.simpanAudioAzan(resName)
                                    AzanReceiver.putarAudioAzan(
                                        context = context,
                                        waktuSalat = if (resName == "azan_subuh") "SUBUH" else "MAGRIB",
                                        pilihanResName = resName
                                    )
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(
                                    text = "Pratinjau",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        AzanReceiver.hentikanAudio()
                        showAzanPickerSheet = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("Selesai", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // BottomSheet Konfirmasi Keluar Akun
    if (showLogoutSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLogoutSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Keluar dari Akun?",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Aplikasi akan beralih ke Mode Offline Lokal. Catatan ibadah yang sudah tersimpan di perangkat tetap aman.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showLogoutSheet = false },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Batal", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            showLogoutSheet = false
                            onLogout()
                            statusToastMessage = "Berhasil keluar. Kini menggunakan Mode Offline Lokal."
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Keluar Akun", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // BottomSheet Panduan Anti-Delay Notifikasi
    if (showAntiDelaySheet) {
        ModalBottomSheet(
            onDismissRequest = { showAntiDelaySheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsLeadingIcon(
                        icon = Icons.Rounded.Warning,
                        tint = if (isDark) AmberDark else AmberLight,
                        bg = if (isDark) Color(0xFF451A03).copy(alpha = 0.65f) else Color(0xFFFEF3C7),
                        border = if (isDark) AmberDark.copy(alpha = 0.35f) else Color(0xFFFDE68A)
                    )
                    Text(
                        text = "Panduan Anti-Delay Notifikasi",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "Agar pengingat adzan tidak tertunda pada perangkat Xiaomi, Oppo, Vivo, atau Samsung:\n\n" +
                            "1. Buka Pengaturan Baterai aplikasi Jejak Ibadah.\n" +
                            "2. Pilih 'Tidak Dibatasi' (Unrestricted).\n" +
                            "3. Aktifkan izin 'Mulai Otomatis' (Autostart) dan 'Alarm & Pengingat'.",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = { showAntiDelaySheet = false },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text("Mengerti", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // BottomSheet Konfirmasi Hapus Semua Data
    if (showResetSheet) {
        ModalBottomSheet(
            onDismissRequest = { showResetSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Hapus Semua Data?",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Seluruh catatan salat harian, statistik streak, dan progres dzikir lokal akan dihapus permanen.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showResetSheet = false },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Batal", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            showResetSheet = false
                            // Fase 8: hapus nyata dari Room (bukan toast palsu).
                            scope.launch {
                                repository.hapusSemuaData()
                                statusToastMessage = "Semua data ibadah lokal berhasil direset."
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Text("Hapus Permanen", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionBlock(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsLeadingIcon(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    border: Color
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    badgeText: String,
    isPillBadge: Boolean,
    isDark: Boolean,
    iconBg: Color,
    iconBorder: Color,
    onClick: () -> Unit
) {
    val activeAccent = if (isDark) BrandCyan else BrandBlue

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            SettingsLeadingIcon(
                icon = icon,
                tint = activeAccent,
                bg = iconBg,
                border = iconBorder
            )
            Column {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isPillBadge) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) Color(0xFF0C2340) else Color(0xFFEFF6FF))
                        .border(
                            1.dp,
                            if (isDark) BrandCyan.copy(alpha = 0.35f) else Color(0xFFDBEAFE),
                            CircleShape
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = activeAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Text(
                    text = badgeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = activeAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
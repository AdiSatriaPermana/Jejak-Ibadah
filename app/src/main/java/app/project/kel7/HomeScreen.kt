package app.project.kel7

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import app.project.kel7.data.preferences.UserPreferencesRepository
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import app.project.kel7.util.HijriCalendarHelper
import app.project.kel7.data.local.SalatPreferences
import app.project.kel7.domain.PrayerTimeCalculator
import app.project.kel7.domain.StreakCalculator
import app.project.kel7.service.alarm.AzanAlarmScheduler
import app.project.kel7.service.alarm.PengingatScheduler
import app.project.kel7.service.location.GpsTidakTersediaException
import app.project.kel7.service.location.IzinLokasiTidakAdaException
import app.project.kel7.service.location.LocationTracker
import app.project.kel7.service.location.QiblaCalculator
import app.project.kel7.ui.components.KeteranganHari
import app.project.kel7.ui.components.KeteranganHariDialog
import app.project.kel7.ui.components.buatKeteranganHari
import app.project.kel7.ui.theme.*
import app.project.kel7.util.HariBesar
import app.project.kel7.util.HariBesarIslam
import app.project.kel7.util.JenisHariBesar
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.ui.semantics.Role
import kotlin.math.roundToInt

data class PrayerSlot(
    val name: String,
    val time: String,
    val isDone: Boolean = false,
    val isNext: Boolean = false
)

/** Status kalibrasi lokasi dari tag lokasi di top bar Beranda. */
private sealed interface KalibrasiStatus {
    object Idle : KalibrasiStatus
    object Loading : KalibrasiStatus
    object Sukses : KalibrasiStatus
    data class Gagal(val pesan: String) : KalibrasiStatus
}

enum class IbadahCategory {
    SALAT, DZIKIR, TILAWAH
}

data class DailyIbadahItem(
    val id: Int,
    val kode: String,
    val prayerKey: String? = null,
    val title: String,
    val subtitle: String,
    val streakDays: Int,
    val isCompleted: Boolean,
    val statusLabel: String,
    val category: IbadahCategory,
    val icon: ImageVector,
    val iconTint: Color
)

/** Urutan baris checklist di Beranda (5 salat wajib lengkap + dzikir pagi + tilawah; data dari Room). */
private val URUTAN_CHECKLIST =
    listOf(
        "SALAT_SUBUH", "SALAT_ZUHUR", "SALAT_ASAR",
        "SALAT_MAGRIB", "SALAT_ISYA",
        "DZIKIR_PAGI", "TILAWAH"
    )

/** Status log yang dihitung "selesai" untuk chip & strip. */
private val STATUS_SELESAI = setOf("TEPAT_WAKTU", "TERLAMBAT", "FREEZE")

/** Data presentasi per kode jenis ibadah (ikon, warna, kunci salat, jam tampilan). */
private data class TampilanIbadah(
    val prayerKey: String?,
    val waktu: String,
    val subtitleSelesai: String?,
    val subtitleDasar: String,
    val icon: ImageVector,
    val iconTint: Color,
    val kategori: IbadahCategory
)

private fun tampilanIbadah(kode: String): TampilanIbadah? = when (kode) {
    "SALAT_SUBUH" -> TampilanIbadah("Subuh", "04:08", null, "", Icons.Rounded.WbTwilight, EmeraldLight, IbadahCategory.SALAT)
    "SALAT_ZUHUR" -> TampilanIbadah("Zuhur", "11:44", null, "", Icons.Rounded.WbSunny, AmberLight, IbadahCategory.SALAT)
    "SALAT_ASAR" -> TampilanIbadah("Asar", "15:12", null, "", Icons.Rounded.Schedule, BrandBlue, IbadahCategory.SALAT)
    "SALAT_MAGRIB" -> TampilanIbadah("Magrib", "18:05", null, "", Icons.Rounded.WbTwilight, Color(0xFFF97316), IbadahCategory.SALAT)
    "SALAT_ISYA" -> TampilanIbadah("Isya", "19:15", null, "", Icons.Rounded.NightsStay, Color(0xFF6D28D9), IbadahCategory.SALAT)
    "DZIKIR_PAGI" -> TampilanIbadah(null, "", "Al-Ma'tsurat", "Dzikir Pagi", Icons.Rounded.AutoAwesome, Color(0xFF0D9488), IbadahCategory.DZIKIR)
    "TILAWAH" -> TampilanIbadah(null, "", null, "Juz 14 • Hal 270", Icons.AutoMirrored.Rounded.MenuBook, Color(0xFF4F46E5), IbadahCategory.TILAWAH)
    else -> null
}

/** Subtitle baris checklist — diturunkan dari status log Room, bukan state in-memory. */
private fun subtitleIbadah(
    t: TampilanIbadah,
    status: String,
    jumlah: Int?,
    tilawahSesiIni: String?
): String = when (t.kategori) {
    IbadahCategory.SALAT -> {
        val suffix = when (status) {
            "TEPAT_WAKTU" -> if (jumlah == 1) "Berjamaah" else "Tepat Waktu"
            "TERLAMBAT" -> "Terlambat"
            "FREEZE" -> "Freeze"
            else -> "Menanti"
        }
        "${t.waktu} • $suffix"
    }
    IbadahCategory.DZIKIR ->
        if (status in STATUS_SELESAI) t.subtitleSelesai ?: t.subtitleDasar else t.subtitleDasar
    IbadahCategory.TILAWAH ->
        tilawahSesiIni ?: jumlah?.let { "Hal $it" } ?: t.subtitleDasar
}

/** Chip status ringkas di kanan baris checklist. */
private fun labelIbadah(status: String, kategori: IbadahCategory): String = when (status) {
    "TEPAT_WAKTU" -> if (kategori == IbadahCategory.SALAT) "Tepat" else "Selesai"
    "TERLAMBAT" -> "Telat"
    "FREEZE" -> "Freeze"
    else -> "Catat"
}

/** Ambil angka terakhir dari input progres tilawah (mis. "Juz 14 • Hal 270" -> 270). */
private fun angkaTerakhir(teks: String): Int? =
    Regex("\\d+").findAll(teks).lastOrNull()?.value?.toIntOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onNavigateTab: (Int) -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val salatPrefs = remember { SalatPreferences(context) }

    // Observasi kota, koordinat, metode & ihtiyati secara reaktif dari SalatPreferences
    val cityName by salatPrefs.namaKota.collectAsState()
    val latitude by salatPrefs.latitude.collectAsState()
    val longitude by salatPrefs.longitude.collectAsState()
    val metodeSalat by salatPrefs.metodeSalat.collectAsState()
    val ihtiyatiMenit by salatPrefs.ihtiyatiMenit.collectAsState()

    val metodeLabel = when (metodeSalat) {
        "MWL" -> "MWL"
        "UMM_AL_QURA" -> "Umm al-Qura"
        else -> "Kemenag RI"
    }

    // Hitung jadwal salat harian secara dinamis dengan adhan2
    val jadwalHarian = remember(latitude, longitude, metodeSalat, ihtiyatiMenit) {
        PrayerTimeCalculator.hitungJadwal(
            latitude = latitude,
            longitude = longitude,
            metodeSalat = metodeSalat,
            ihtiyatiMenit = ihtiyatiMenit
        )
    }

    // Arah kiblat NYATA dari koordinat tersimpan — menggantikan angka "295°" hardcoded
    val qiblaInfo = remember(latitude, longitude) {
        QiblaCalculator.calculate(latitude, longitude)
    }

    // Tanggal Masehi hari ini otomatis
    val userPreferences = remember { UserPreferencesRepository(context) }
    val hijriCorrection by userPreferences.hijriCorrection.collectAsState(initial = 0)

    val todayDateText = remember(hijriCorrection) {
        val today = LocalDate.now()
        val hijri = HijriCalendarHelper.toHijri(
            date = today,
            correctionDays = hijriCorrection
        )
        val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
        "${hijri.formattedFull} • ${today.format(formatter)}"
    }

    // --- Kabar Hari Ini (Fase 4): puasa/hari besar hari ini → besok → event terdekat ---
    val kabarHariIni = remember(hijriCorrection) {
        hitungKabarHariIni(LocalDate.now(), hijriCorrection)
    }
    // Dialog keterangan hari — dibuka dari card Kabar Hari Ini (sama dgn dialog kalender)
    var keteranganTerpilih by remember { mutableStateOf<KeteranganHari?>(null) }

    // Hitung mundur real-time menuju salat berikutnya dari jadwalHarian
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val (nextCalculatedPrayerName, remainingMillis) = remember(jadwalHarian, nowMillis) {
        PrayerTimeCalculator.salatBerikutnya(jadwalHarian, nowMillis)
    }

    val formattedCountdown = remember(remainingMillis) {
        val totalSeconds = (remainingMillis / 1000L).coerceAtLeast(0L)
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        String.format(Locale.US, "-%02d:%02d:%02d", h, m, s)
    }

    // --- Data ibadah NYATA dari Room (Fase 6 — Orang 2) ---
    // `context` sudah dideklarasi di atas (dipakai juga oleh SalatPreferences).
    val repository = remember {
        (context.applicationContext as JejakIbadahApplication).ibadahRepository
    }
    val scope = rememberCoroutineScope()
    val todayIso = remember { LocalDate.now().toString() }

    // --- Kalibrasi lokasi dari tag lokasi di top bar (Fase 3) ---
    // Penyimpanan lewat SalatPreferences.shared StateFlow → jadwal salat & kiblat
    // di Beranda ikut menghitung ulang otomatis, dan tag kota berubah reaktif.
    val locationTracker = remember { LocationTracker(context) }
    val azanScheduler = remember { AzanAlarmScheduler(context) }
    val pengingatScheduler = remember { PengingatScheduler(context) }
    var kalibrasiStatus by remember { mutableStateOf<KalibrasiStatus>(KalibrasiStatus.Idle) }
    var izinDitolak by remember { mutableStateOf(false) }

    // Kalibrasi GPS: loading → sukses (jadwal azan dijadwalkan ulang) / gagal (pesan ramah).
    fun jalankanKalibrasiSekarang() {
        kalibrasiStatus = KalibrasiStatus.Loading
        scope.launch {
            val hasil = locationTracker.kalibrasiLokasi()
            kalibrasiStatus = if (hasil.isSuccess) {
                // Alarm azan ikut menyesuaikan koordinat & jadwal baru.
                azanScheduler.jadwalkanSemuaHarian()
                // Pengingat puasa/hari besar dihitung ulang dengan koreksi Hijriah terbaru.
                pengingatScheduler.jadwalkanSemua()
                KalibrasiStatus.Sukses
            } else {
                KalibrasiStatus.Gagal(
                    when (hasil.exceptionOrNull()) {
                        is IzinLokasiTidakAdaException -> "Izin lokasi belum diberikan"
                        is GpsTidakTersediaException -> "Sinyal GPS belum ketemu, coba lagi"
                        else -> "Kalibrasi gagal, coba lagi"
                    }
                )
            }
        }
    }

    val izinLokasiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->
        val diberikan = hasil[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            hasil[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (diberikan) {
            izinDitolak = false
            jalankanKalibrasiSekarang()
        } else {
            izinDitolak = true
            kalibrasiStatus =
                KalibrasiStatus.Gagal("Izin lokasi ditolak — ketuk lagi untuk buka Pengaturan")
        }
    }

    fun mulaiKalibrasi() {
        when {
            locationTracker.hasLocationPermission() -> jalankanKalibrasiSekarang()
            // Izin pernah ditolak → arahkan ke pengaturan aplikasi.
            izinDitolak -> {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
            else -> izinLokasiLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Status sukses/gagal bersifat sementara agar tag kembali normal dengan sendirinya.
    LaunchedEffect(kalibrasiStatus) {
        when (kalibrasiStatus) {
            is KalibrasiStatus.Sukses -> {
                delay(4_000L)
                kalibrasiStatus = KalibrasiStatus.Idle
            }
            is KalibrasiStatus.Gagal -> {
                delay(7_000L)
                kalibrasiStatus = KalibrasiStatus.Idle
            }
            else -> Unit
        }
    }

    val jenisAktif by repository.jenisIbadahAktif.collectAsState(initial = emptyList())
    val logsHariIni by repository.logsByTanggal(todayIso).collectAsState(initial = emptyList())
    val semuaLogs by repository.allLogs.collectAsState(initial = emptyList())

    // Teks bebas progres tilawah untuk sesi berjalan; nilai terakhir tetap tersimpan di Room (kolom jumlah).
    var tilawahSubtitle by rememberSaveable { mutableStateOf<String?>(null) }

    val ibadahList: List<DailyIbadahItem> =
        remember(jenisAktif, logsHariIni, semuaLogs, tilawahSubtitle, jadwalHarian) {
            URUTAN_CHECKLIST.mapNotNull { kode ->
                val tampilanDasar = tampilanIbadah(kode) ?: return@mapNotNull null
                // Jam tampilan checklist ikut jadwal dinamis (GPS + metode — Orang 1).
                val jamDinamis = when (kode) {
                    "SALAT_SUBUH" -> jadwalHarian.subuh
                    "SALAT_ZUHUR" -> jadwalHarian.zuhur
                    "SALAT_ASAR" -> jadwalHarian.asar
                    "SALAT_MAGRIB" -> jadwalHarian.magrib
                    "SALAT_ISYA" -> jadwalHarian.isya
                    else -> null
                }
                val tampilan = if (jamDinamis != null) {
                    tampilanDasar.copy(waktu = jamDinamis)
                } else tampilanDasar
                val type = jenisAktif.firstOrNull { it.kode == kode } ?: return@mapNotNull null
                val log = logsHariIni.firstOrNull { it.typeId == type.id }
                val status = log?.status ?: "BELUM"
                DailyIbadahItem(
                    id = type.id,
                    kode = kode,
                    prayerKey = tampilan.prayerKey,
                    title = type.nama,
                    subtitle = subtitleIbadah(tampilan, status, log?.jumlah, tilawahSubtitle),
                    streakDays = StreakCalculator.streakAktif(
                        semuaLogs.filter { it.typeId == type.id },
                        todayIso
                    ),
                    isCompleted = status in STATUS_SELESAI,
                    statusLabel = labelIbadah(status, tampilan.kategori),
                    category = tampilan.kategori,
                    icon = tampilan.icon,
                    iconTint = tampilan.iconTint
                )
            }
        }

    // Sinkronisasi otomatis antara checklist salat & strip 5 waktu di atas
    val completedPrayers = ibadahList
        .filter { it.prayerKey != null && it.isCompleted }
        .mapNotNull { it.prayerKey }
        .toSet()

    val baseSchedule = listOf(
        "Subuh" to jadwalHarian.subuh,
        "Zuhur" to jadwalHarian.zuhur,
        "Asar" to jadwalHarian.asar,
        "Magrib" to jadwalHarian.magrib,
        "Isya" to jadwalHarian.isya
    )

    val prayerSlots = baseSchedule.map { (name, time) ->
        PrayerSlot(
            name = name,
            time = time,
            isDone = name in completedPrayers,
            isNext = name == nextCalculatedPrayerName
        )
    }

    // State BottomSheet Interaktif untuk Pencatatan Detail
    var selectedSalatForSheet by remember { mutableStateOf<DailyIbadahItem?>(null) }
    var isBerjamaahChecked by rememberSaveable { mutableStateOf(true) }
    var tilawahSheetItem by remember { mutableStateOf<DailyIbadahItem?>(null) }
    var tilawahProgressInput by rememberSaveable { mutableStateOf("Juz 14 • Hal 270") }

    val completedCount = ibadahList.count { it.isCompleted }

    val haptic = LocalHapticFeedback.current
    // -1 = "belum pernah termuat" — muat awal dari Room tidak boleh memicu haptic.
    var lastCompleted by remember { mutableIntStateOf(-1) }
    LaunchedEffect(completedCount) {
        if (lastCompleted >= 0 && completedCount > lastCompleted) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastCompleted = completedCount
    }

    val hazeState = rememberHazeState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            // Sumber blur untuk navbar liquid glass
            .hazeSource(hazeState)
    ) {
        LazyColumn(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 12.dp,
                bottom = BottomNavSafePadding + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Top Bar
            item {
                DashboardTopBar(
                    city = cityName,
                    dateText = todayDateText,
                    isDark = isDarkTheme,
                    kalibrasiStatus = kalibrasiStatus,
                    onKalibrasiClick = { mulaiKalibrasi() },
                    onSettingsClick = onOpenSettings
                )
            }

            // 2. Hero Card (Menuju Salat Berikutnya + Pintasan Kiblat)
            item {
                val nextSlot = prayerSlots.firstOrNull { it.isNext }
                NextPrayerHeroCard(
                    isDark = isDarkTheme,
                    nextPrayerName = nextSlot?.name ?: nextCalculatedPrayerName,
                    nextPrayerTime = nextSlot?.time ?: jadwalHarian.subuh,
                    countdownText = formattedCountdown,
                    methodLabel = metodeLabel,
                    qiblaBearingText = "Arah ${qiblaInfo.bearingDegrees.roundToInt()}° ${qiblaInfo.cardinalDirection}",
                    allDoneToday = completedPrayers.size >= 5,
                    onOpenQibla = { onNavigateTab(3) }
                )
            }

            // 3. Prayer Strip (Imsak, Duha & 5 Waktu Salat tersinkron)
            item {
                PrayerTimesStrip(
                    prayers = prayerSlots,
                    imsakTime = jadwalHarian.imsak,
                    duhaTime = jadwalHarian.duha,
                    isDark = isDarkTheme,
                    onPrayerClick = { name ->
                        ibadahList.firstOrNull { it.prayerKey == name }?.let { salat ->
                            isBerjamaahChecked = salat.subtitle.contains("Berjamaah", ignoreCase = true)
                            selectedSalatForSheet = salat
                        }
                    }
                )
            }

            // 4. Header Section Ibadah Hari Ini
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isDarkTheme) BrandCyan else BrandBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Ibadah hari ini",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Progres ringkas sebagai teks biasa — tanpa chip biru
                    Text(
                        text = "$completedCount/${ibadahList.size} Selesai",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 5. List Checklist Ibadah Harian (1 Baris Clean)
            items(ibadahList, key = { it.id }) { item ->
                IbadahChecklistCard(
                    item = item,
                    isDark = isDarkTheme,
                    onCardClick = {
                        when (item.category) {
                            IbadahCategory.SALAT -> {
                                isBerjamaahChecked = item.subtitle.contains("Berjamaah", ignoreCase = true)
                                selectedSalatForSheet = item
                            }
                            IbadahCategory.TILAWAH -> {
                                tilawahProgressInput = item.subtitle
                                tilawahSheetItem = item
                            }
                            IbadahCategory.DZIKIR -> {
                                val sedangSelesai = item.isCompleted
                                scope.launch {
                                    repository.catatIbadah(
                                        tanggal = todayIso,
                                        typeKode = item.kode,
                                        status = if (sedangSelesai) "BELUM" else "TEPAT_WAKTU"
                                    )
                                }
                            }
                        }
                    }
                )
            }

            // 6. Card "Kabar Hari Ini" — puasa/hari besar terdekat (Fase 4)
            // Hanya tampil bila ada kejadian Islam dalam 400 hari ke depan.
            kabarHariIni?.let { kabar ->
                item {
                    PengingatHariIniCard(
                        kabar = kabar,
                        isDark = isDarkTheme,
                        onClick = { keteranganTerpilih = kabar.keterangan }
                    )
                }
            }
        }

        // Dialog keterangan hari dari card Kabar Hari Ini (dialog sama dgn kalender)
        keteranganTerpilih?.let { info ->
            KeteranganHariDialog(
                info = info,
                onDismiss = { keteranganTerpilih = null }
            )
        }

        // 6. Floating Pill Bottom Navigation Bar
        AppBottomNavbar(
            selectedIndex = 0,
            isDark = isDarkTheme,
            onSelectTab = onNavigateTab,
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // BottomSheet Pencatatan Salat (Ramah Jempol)
        selectedSalatForSheet?.let { salat ->
            val timePrefix = salat.subtitle.substringBefore("•").trim()
            ModalBottomSheet(
                onDismissRequest = { selectedSalatForSheet = null },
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(salat.iconTint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = salat.icon,
                                contentDescription = null,
                                tint = salat.iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Catat ${salat.title}",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Jadwal masuk pukul $timePrefix WIB",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Toggle Berjamaah
                    Surface(
                        onClick = { isBerjamaahChecked = !isBerjamaahChecked },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDarkTheme) DarkSubCard else Color(0xFFF8FAFC),
                        border = BorderStroke(
                            1.dp,
                            if (isBerjamaahChecked) BrandBlue.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Salat Berjamaah",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tandai jika dilaksanakan berjamaah",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isBerjamaahChecked,
                                onCheckedChange = { isBerjamaahChecked = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = BrandBlue
                                )
                            )
                        }
                    }

                    // Tombol Utama: Tepat Waktu
                    Button(
                        onClick = {
                            scope.launch {
                                repository.catatIbadah(
                                    tanggal = todayIso,
                                    typeKode = salat.kode,
                                    status = "TEPAT_WAKTU",
                                    jumlah = if (isBerjamaahChecked) 1 else 0
                                )
                            }
                            selectedSalatForSheet = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Simpan Tepat Waktu",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Tombol Sekunder: Terlambat & Reset
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    repository.catatIbadah(
                                        tanggal = todayIso,
                                        typeKode = salat.kode,
                                        status = "TERLAMBAT",
                                        jumlah = if (isBerjamaahChecked) 1 else 0
                                    )
                                }
                                selectedSalatForSheet = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text(
                                text = "Tandai Terlambat",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (salat.isCompleted) {
                            OutlinedButton(
                                onClick = {
                                    // "Belum dicatat" — mengosongkan status tanpa menghapus riwayat.
                                    scope.launch {
                                        repository.catatIbadah(
                                            tanggal = todayIso,
                                            typeKode = salat.kode,
                                            status = "BELUM"
                                        )
                                    }
                                    selectedSalatForSheet = null
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Text(
                                    text = "Reset",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        // BottomSheet Progres Tilawah Al-Qur'an
        tilawahSheetItem?.let { tilawah ->
            ModalBottomSheet(
                onDismissRequest = { tilawahSheetItem = null },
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
                        text = "Progres Tilawah Hari Ini",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Catat batas juz & halaman terakhir dibaca:",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = tilawahProgressInput,
                        onValueChange = { tilawahProgressInput = it },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val halaman = angkaTerakhir(tilawahProgressInput)
                                tilawahSubtitle = tilawahProgressInput
                                scope.launch {
                                    repository.catatIbadah(
                                        tanggal = todayIso,
                                        typeKode = tilawah.kode,
                                        // Menyimpan batas ≠ menyelesaikan — status tetap "BELUM" bila belum selesai.
                                        status = if (tilawah.isCompleted) "TEPAT_WAKTU" else "BELUM",
                                        jumlah = halaman
                                    )
                                }
                                tilawahSheetItem = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("Simpan Batas", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                val halaman = angkaTerakhir(tilawahProgressInput)
                                tilawahSubtitle = tilawahProgressInput
                                scope.launch {
                                    repository.catatIbadah(
                                        tanggal = todayIso,
                                        typeKode = tilawah.kode,
                                        status = "TEPAT_WAKTU",
                                        jumlah = halaman
                                    )
                                }
                                tilawahSheetItem = null
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("Selesai Hari Ini", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Top bar Beranda: tag lokasi kini tombol kalibrasi — ketuk untuk mengambil fix GPS
 * segar & menyesuaikan jadwal salat. Status tampil di baris bawah (loading/gagal).
 */
@Composable
private fun DashboardTopBar(
    city: String,
    dateText: String,
    isDark: Boolean,
    kalibrasiStatus: KalibrasiStatus,
    onKalibrasiClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val aksen = if (isDark) BrandCyan else BrandBlue
    val memuat = kalibrasiStatus is KalibrasiStatus.Loading

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        enabled = !memuat,
                        onClickLabel = "Kalibrasi lokasi saat ini",
                        role = Role.Button,
                        onClick = onKalibrasiClick
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                if (memuat) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = aksen
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = "Kalibrasi lokasi saat ini",
                        tint = aksen,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = city,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = aksen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (kalibrasiStatus is KalibrasiStatus.Sukses) {
                    Text(
                        text = "Terkalibrasi",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .background(Color(0xFF0D9488), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            // Baris kedua: tanggal normal; saat kalibrasi menampilkan status proses/hasil.
            val (barisBawah, warnaBawah) = when (kalibrasiStatus) {
                is KalibrasiStatus.Loading ->
                    "Mengkalibrasi lokasi…" to MaterialTheme.colorScheme.onSurfaceVariant
                is KalibrasiStatus.Gagal ->
                    kalibrasiStatus.pesan to MaterialTheme.colorScheme.error
                else -> dateText to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Text(
                text = barisBawah,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = warnaBawah,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Ikon pengaturan polos — tanpa bingkai lingkaran (declutter Ruang Tenang)
        IconButton(onClick = onSettingsClick) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Pengaturan",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Kartu menuju salat berikutnya — permukaan datar sebagai jangkar tenang.
 * Angka 34sp jadi fokus utama; tanpa gradien & tanpa progres palsu,
 * arah kiblat memakai bearing nyata dari koordinat pengguna.
 */
@Composable
private fun NextPrayerHeroCard(
    isDark: Boolean,
    nextPrayerName: String,
    nextPrayerTime: String,
    countdownText: String,
    methodLabel: String,
    qiblaBearingText: String,
    allDoneToday: Boolean,
    onOpenQibla: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (allDoneToday) "Alhamdulillah, tuntas" else "Menuju $nextPrayerName",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Hitung mundur netral — bukan pil hitam di atas bidang biru
                Text(
                    text = if (allDoneToday) "Selesai" else countdownText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = nextPrayerTime,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 36.sp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "WIB",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = methodLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    // Pintasan kiblat dengan bearing nyata (bukan "295°" hardcoded)
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onOpenQibla() }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = "Buka Kompas Kiblat",
                            tint = if (isDark) BrandCyan else BrandBlue,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = qiblaBearingText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrayerTimesStrip(
    prayers: List<PrayerSlot>,
    imsakTime: String,
    duhaTime: String,
    isDark: Boolean,
    onPrayerClick: (String) -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NightsStay,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Imsak: ",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = imsakTime,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Duha: ",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = duhaTime,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                prayers.forEach { slot ->
                    val slotBg = when {
                        slot.isNext -> BrandBlue
                        isDark -> DarkSubCard
                        else -> Color(0xFFF8FAFC)
                    }
                    val slotBorder = when {
                        slot.isNext -> BrandCyan.copy(alpha = 0.4f)
                        slot.isDone -> MaterialTheme.colorScheme.outline
                        else -> Color.Transparent
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(slotBg)
                            .clickable { onPrayerClick(slot.name) }
                            .border(1.dp, slotBorder, RoundedCornerShape(13.dp))
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = slot.name,
                            fontSize = 10.sp,
                            fontWeight = if (slot.isNext) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (slot.isNext) Color(0xFFDBEAFE) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = slot.time,
                            fontSize = 11.sp,
                            fontWeight = if (slot.isNext) FontWeight.ExtraBold else FontWeight.Bold,
                            color = if (slot.isNext) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                        // Tanpa ikon check/bell/jam per-slot — penanda slot berikutnya
                        // tetap lewat latar biru, slot selesai lewat border outline.
                    }
                }
            }
        }
    }
}

@Composable
private fun IbadahChecklistCard(
    item: DailyIbadahItem,
    isDark: Boolean,
    onCardClick: () -> Unit
) {
    Surface(
        onClick = onCardClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isCompleted) {
                if (isDark) EmeraldDark.copy(alpha = 0.28f) else EmeraldLight.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Ikon kategori polos 20dp — tanpa tile berwarna (declutter)
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = item.iconTint,
                modifier = Modifier.size(20.dp)
            )

            // Judul & keterangan waktu
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = item.subtitle,
                    fontSize = 11.sp,
                    color = if (!item.isCompleted && item.category == IbadahCategory.SALAT) {
                        if (isDark) BrandCyan else BrandBlue
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Streak sebagai teks netral — tanpa chip api berwarna
            Text(
                text = "${item.streakDays} hari",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )

            // Tombol Status Ringkas (1 Baris)
            when {
                item.isCompleted -> {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isDark) EmeraldBgDark.copy(alpha = 0.8f) else EmeraldBgLight)
                            .border(
                                1.dp,
                                if (isDark) EmeraldDark.copy(alpha = 0.4f) else EmeraldLight.copy(alpha = 0.3f),
                                CircleShape
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (isDark) EmeraldDark else EmeraldLight,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = item.statusLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) EmeraldDark else EmeraldLight,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                item.category == IbadahCategory.TILAWAH -> {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Lanjut",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isDark) BrandBlue.copy(alpha = 0.18f) else BrandBlue.copy(alpha = 0.1f))
                            .border(1.dp, BrandBlue.copy(alpha = 0.35f), CircleShape)
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Catat",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) BrandCyan else BrandBlue,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

// --- Kabar Hari Ini (Fase 4) ------------------------------------------------

/** Data tampilan card "Kabar Hari Ini" di bagian bawah Beranda. */
private data class KabarHariIni(
    /** Label kanan atas: "Hari Ini" / "Besok" / "15 Agustus" */
    val periode: String,
    /** Judul utama, mis. "Puasa Arafah" */
    val judul: String,
    /** "9 Zulhijah 1448 H • Sabtu, 15 Agustus 2026" */
    val tanggalLine: String,
    /** Payload dialog — sama dengan yang dibuka dari cell kalender */
    val keterangan: KeteranganHari
)

/**
 * Menentukan kejadian Islam yang paling relevan untuk card Kabar Hari Ini.
 * Prioritas: puasa hari ini → hari besar hari ini → puasa/hari besar besok →
 * puasa sunnah besok → event tetap terdekat (scan s/d 400 hari, fleksibel
 * terhadap pergeseran Hijriah ±11 hari/tahun). Null bila tidak ada kejadian.
 *
 * Puasa berulang (Ayyamul Bidh / Senin & Kamis) hanya diprioritaskan bila tidak
 * ada hari besar tetap pada hari itu — konsisten dengan penanda kalender.
 */
private fun hitungKabarHariIni(hariIni: LocalDate, correctionDays: Int): KabarHariIni? {
    val formatterMasehi =
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID"))
    val formatterPendek =
        DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("id-ID"))

    fun buat(periode: String, masehi: LocalDate, event: HariBesar?, puasa: String?): KabarHariIni {
        val hijri = HijriCalendarHelper.toHijri(masehi, correctionDays)
        val info = buatKeteranganHari(event, puasa, hijri, masehi)
        return KabarHariIni(
            periode = periode,
            judul = info.judul,
            tanggalLine = "${info.tanggalHijri} • ${masehi.format(formatterMasehi)}",
            keterangan = info
        )
    }

    // 1 & 2. Hari ini — hari besar tetap (puasa atau peringatan) selalu didahulukan
    val eventHariIni = HariBesarIslam.untukTanggal(hariIni, correctionDays)
    when (eventHariIni?.jenis) {
        JenisHariBesar.PUASA -> return buat("Hari Ini", hariIni, eventHariIni, null)
        JenisHariBesar.HARI_BESAR -> return buat("Hari Ini", hariIni, eventHariIni, null)
        null -> Unit
    }
    // 3. Puasa sunnah berulang hari ini (bila tidak ada hari besar tetap)
    HariBesarIslam.puasaSunnahHariIni(hariIni, correctionDays)?.let {
        return buat("Hari Ini", hariIni, null, it)
    }

    // 4 & 5. Besok — hari besar tetap lalu puasa sunnah berulang
    val besok = hariIni.plusDays(1)
    HariBesarIslam.untukTanggal(besok, correctionDays)?.let {
        return buat("Besok", besok, it, null)
    }
    HariBesarIslam.puasaSunnahHariIni(besok, correctionDays)?.let {
        return buat("Besok", besok, null, it)
    }

    // 6. Event tetap terdekat setelah besok
    for (i in 2..400L) {
        val tanggal = hariIni.plusDays(i)
        val event = HariBesarIslam.untukTanggal(tanggal, correctionDays) ?: continue
        return buat(tanggal.format(formatterPendek), tanggal, event, null)
    }
    return null
}

/**
 * Card "Kabar Hari Ini" — ringkasan puasa sunnah / hari besar Islam terdekat.
 * Ketuk untuk membuka dialog keterangan hari yang sama dengan kalender Hijriah.
 */
@Composable
private fun PengingatHariIniCard(
    kabar: KabarHariIni,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val accent = if (kabar.keterangan.isPuasa) {
        if (isDark) BrandCyan else BrandBlue
    } else {
        MaterialTheme.colorScheme.secondary
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kabar hari ini",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = kabar.periode,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = kabar.judul,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = kabar.tanggalLine,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
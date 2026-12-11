package lat.pam.jejakibadah

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import lat.pam.jejakibadah.data.local.SalatPreferences
import lat.pam.jejakibadah.domain.PrayerTimeCalculator
import lat.pam.jejakibadah.domain.StreakCalculator
import lat.pam.jejakibadah.ui.theme.*

data class PrayerSlot(
    val name: String,
    val time: String,
    val isDone: Boolean = false,
    val isNext: Boolean = false
)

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

/** Urutan 5 baris checklist di Beranda (paritas dengan desain lama; data dari Room). */
private val URUTAN_CHECKLIST =
    listOf("SALAT_SUBUH", "SALAT_ZUHUR", "SALAT_ASAR", "DZIKIR_PAGI", "TILAWAH")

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

    // Tanggal Masehi hari ini otomatis
    val todayDateText = remember {
        val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
        "12 Jumadil Awal 1448 H • ${LocalDate.now().format(formatter)}"
    }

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
                    zuhurTimeText = jadwalHarian.zuhur,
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
                            text = "IBADAH HARI INI",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (isDarkTheme) BrandBlue.copy(alpha = 0.2f) else BrandBlue.copy(alpha = 0.1f),
                        border = BorderStroke(
                            1.dp,
                            if (isDarkTheme) BrandCyan.copy(alpha = 0.3f) else BrandBlue.copy(alpha = 0.2f)
                        )
                    ) {
                        Text(
                            text = "$completedCount/${ibadahList.size} Selesai",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) BrandCyan else BrandBlue,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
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

@Composable
private fun DashboardTopBar(
    city: String,
    dateText: String,
    isDark: Boolean,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = "Lokasi",
                    tint = if (isDark) BrandCyan else BrandBlue,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = city,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) BrandCyan else BrandBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = dateText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            onClick = onSettingsClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Pengaturan",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun NextPrayerHeroCard(
    isDark: Boolean,
    nextPrayerName: String,
    nextPrayerTime: String,
    countdownText: String,
    methodLabel: String,
    zuhurTimeText: String,
    allDoneToday: Boolean,
    onOpenQibla: () -> Unit
) {
    val heroProgress by animateFloatAsState(
        targetValue = if (allDoneToday) 1f else 0.68f,
        label = "heroProgress"
    )
    val gradientColors = if (isDark) {
        listOf(BrandBlue, Color(0xFF004F8B))
    } else {
        listOf(BrandBlue, BrandDarkBlue)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isDark) 12.dp else 10.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = BrandBlue.copy(alpha = 0.35f),
                spotColor = BrandBlue.copy(alpha = 0.35f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(gradientColors))
            .border(
                width = 1.dp,
                color = if (isDark) BrandCyan.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(18.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF34D399))
                    )
                    Text(
                        text = if (allDoneToday) "ALHAMDULILLAH • TUNTAS" else "MENUJU ${nextPrayerName.uppercase()}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (allDoneToday) "Selesai" else countdownText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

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
                        color = Color.White,
                        lineHeight = 36.sp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "WIB",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = methodLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f))
                            .clickable { onOpenQibla() }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = "Buka Kompas Kiblat",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Arah 295° NW",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(heroProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (isDark) Color(0xFF67E8F9) else Color.White)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Zuhur $zuhurTimeText",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Text(
                    text = if (allDoneToday) "100% terlewati" else "68% terlewati",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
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
                        when {
                            slot.isDone -> Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selesai",
                                tint = if (isDark) EmeraldDark else EmeraldLight,
                                modifier = Modifier.size(14.dp)
                            )
                            slot.isNext -> Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Berikutnya",
                                tint = Color(0xFFDBEAFE),
                                modifier = Modifier.size(14.dp)
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Menanti",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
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
            // Ikon kategori membulat
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(item.iconTint.copy(alpha = if (isDark) 0.18f else 0.11f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = item.iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }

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

            // Chip Streak dengan Ikon Api Vektor
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDark) AmberBgDark.copy(alpha = 0.7f) else AmberBgLight)
                    .border(
                        1.dp,
                        if (isDark) AmberDark.copy(alpha = 0.25f) else AmberLight.copy(alpha = 0.2f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = "Streak",
                    tint = if (isDark) AmberDark else AmberLight,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "${item.streakDays}h",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) AmberDark else AmberLight,
                    maxLines = 1,
                    softWrap = false
                )
            }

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
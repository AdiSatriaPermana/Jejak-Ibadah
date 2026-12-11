package lat.pam.jejakibadah

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import lat.pam.jejakibadah.data.local.entity.IbadahTypeEntity
import lat.pam.jejakibadah.domain.StreakCalculator
import lat.pam.jejakibadah.ui.theme.*
import java.time.LocalDate
import java.time.YearMonth

// Status harian pada Heatmap
enum class DayHeatmapStatus {
    TEPAT_WAKTU,
    TERLAMBAT,
    FREEZE,
    JEDA,
    BELUM
}

/** Nama bulan panjang (indeks 0..11). */
private val NAMA_BULAN = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember"
)

/** Nama bulan singkat untuk caption & hint (Jan, Feb, ... Des). */
private val NAMA_BULAN_SINGKAT =
    listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

/**
 * Pemetaan pill filter -> kode jenis ibadah yang ikut dihitung
 * (streak, rekor, heatmap, persentase, freeze, koreksi).
 */
private fun kodesFilter(filter: String, jenis: List<IbadahTypeEntity>): List<String> = when (filter) {
    "Semua Salat" -> jenis.filter { it.kategori == "SALAT" }.map { it.kode }
    "Subuh" -> listOf("SALAT_SUBUH")
    "Dzikir Pagi" -> listOf("DZIKIR_PAGI")
    "Tilawah" -> listOf("TILAWAH")
    "Puasa" -> emptyList() // belum ada jenis ibadah PUASA di database
    else -> jenis.map { it.kode }
}

/** Status log Room -> enum heatmap. Status tak dikenal dianggap BELUM. */
private fun statusHeatmapDari(status: String): DayHeatmapStatus = when (status) {
    "TEPAT_WAKTU" -> DayHeatmapStatus.TEPAT_WAKTU
    "TERLAMBAT" -> DayHeatmapStatus.TERLAMBAT
    "FREEZE" -> DayHeatmapStatus.FREEZE
    "JEDA" -> DayHeatmapStatus.JEDA
    else -> DayHeatmapStatus.BELUM
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JejakScreen(
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onOpenSettings: () -> Unit = {},
    onNavigateTab: (Int) -> Unit = {},
) {
    val isDark = isDarkTheme

    // --- Data NYATA dari Room (Fase 7 — Orang 2) ---
    val context = LocalContext.current
    val repository = remember {
        (context.applicationContext as JejakIbadahApplication).ibadahRepository
    }
    val scope = rememberCoroutineScope()
    val hariIni = remember { LocalDate.now() }
    val hariIniIso = remember { hariIni.toString() }
    val tahunKini = hariIni.year
    val bulanKini = hariIni.monthValue

    // Filter jenis ibadah
    val worshipFilters = listOf("Semua Salat", "Subuh", "Dzikir Pagi", "Tilawah", "Puasa")
    var selectedFilter by remember { mutableStateOf("Semua Salat") }

    val jenisAktif by repository.jenisIbadahAktif.collectAsState(initial = emptyList())
    val semuaLogs by repository.allLogs.collectAsState(initial = emptyList())
    val logsHariIni by repository.logsByTanggal(hariIniIso).collectAsState(initial = emptyList())
    val freezesBulanIni by repository.freezesBulan(tahunKini, bulanKini)
        .collectAsState(initial = emptyList())

    // Navigasi bulan pada heatmap (default: bulan berjalan)
    var bulanTampil by remember { mutableStateOf(YearMonth.from(hariIni)) }
    val logsBulanTampil by remember(bulanTampil) {
        repository.logsByBulan(bulanTampil.toString())
    }.collectAsState(initial = emptyList())

    // Jenis ibadah yang ikut dihitung sesuai pill filter yang dipilih
    val kodesTerpilih = remember(selectedFilter, jenisAktif) { kodesFilter(selectedFilter, jenisAktif) }
    val idsTerpilih = remember(kodesTerpilih, jenisAktif) {
        jenisAktif.filter { it.kode in kodesTerpilih }.map { it.id }.toSet()
    }

    // Streak & rekor dari seluruh riwayat (melintasi batas bulan), digabung per hari
    // supaya filter multi-jenis (mis. "Semua Salat") tidak menghitung hari dua kali.
    val logsTerpilih = remember(semuaLogs, idsTerpilih) {
        StreakCalculator.gabungPerHari(semuaLogs.filter { it.typeId in idsTerpilih })
    }
    val currentStreak = remember(logsTerpilih) {
        StreakCalculator.streakAktif(logsTerpilih, hariIniIso)
    }
    val longestStreak = remember(logsTerpilih) {
        StreakCalculator.rekorTerpanjang(logsTerpilih)
    }
    val streakSejak = if (currentStreak > 0) {
        val tanggal = hariIni.minusDays((currentStreak - 1).toLong())
        "Konsisten sejak ${tanggal.dayOfMonth} ${NAMA_BULAN_SINGKAT[tanggal.monthValue - 1]}"
    } else {
        "Belum ada streak — mulai kapanpun"
    }

    // Kuota freeze bulan ini: paling sedikit tersisa di antara jenis ibadah terpilih
    val freezeQuota = remember(freezesBulanIni, idsTerpilih) {
        if (idsTerpilih.isEmpty()) 2
        else idsTerpilih.minOf { id ->
            val f = freezesBulanIni.firstOrNull { it.typeId == id }
            (f?.kuotaTotal ?: 2) - (f?.kuotaTerpakai ?: 0)
        }.coerceAtLeast(0)
    }

    // Status tombol Jeda/Freeze hari ini — diturunkan dari log, bukan state yang diingat
    val logsHariIniTerpilih = remember(logsHariIni, idsTerpilih) {
        logsHariIni.filter { it.typeId in idsTerpilih }
    }
    val isFreezeTodayActive = logsHariIniTerpilih.any { it.status == "FREEZE" }
    val isJedaTodayActive = logsHariIniTerpilih.any { it.status == "JEDA" }
    val statusPerKodeHariIni = remember(logsHariIniTerpilih, jenisAktif) {
        val idKeKode = jenisAktif.associate { it.id to it.kode }
        logsHariIniTerpilih
            .mapNotNull { log -> idKeKode[log.typeId]?.let { it to log.status } }
            .toMap()
    }

    // Heatmap bulan yang sedang ditampilkan + persentase pemenuhan (bukan literal "92%")
    val logsBulanTerpilih = remember(logsBulanTampil, idsTerpilih) {
        StreakCalculator.gabungPerHari(logsBulanTampil.filter { it.typeId in idsTerpilih })
    }
    val statusesPerHari = remember(logsBulanTerpilih) {
        logsBulanTerpilih.mapNotNull { log ->
            val hari = runCatching { LocalDate.parse(log.tanggal) }.getOrNull()?.dayOfMonth
                ?: return@mapNotNull null
            hari to statusHeatmapDari(log.status)
        }.toMap()
    }
    val hariDalamBulan =
        if (bulanTampil == YearMonth.from(hariIni)) hariIni.dayOfMonth else bulanTampil.lengthOfMonth()
    val persentaseBulan = remember(logsBulanTerpilih, hariDalamBulan) {
        StreakCalculator.persentasePemenuhan(logsBulanTerpilih, hariDalamBulan)
    }

    // Jendela koreksi H-1 s.d. H-3 (tanggal "yyyy-MM-dd" yang masih boleh diedit)
    val tanggalKoreksi = remember(hariIniIso) { StreakCalculator.jendelaKoreksi(hariIniIso).toSet() }

    // BottomSheet koreksi tanggal (H-1 s.d. H-3) & konfirmasi Freeze
    var editingDay by remember { mutableStateOf<Int?>(null) }
    var showFreezeSheet by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header Judul & Tombol Pengaturan
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = "Jejak Konsistensi",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Pantau kebiasaan ibadah dengan tenang",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        onClick = onOpenSettings,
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
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // 2. Filter Jenis Ibadah (Horizontal Pills)
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(worshipFilters) { filter ->
                        val isSelected = selectedFilter == filter
                        Surface(
                            onClick = { selectedFilter = filter },
                            shape = CircleShape,
                            color = if (isSelected) BrandBlue else MaterialTheme.colorScheme.surface,
                            border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = filter,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // 3. Streak Summary Row (Streak Aktif & Rekor Terpanjang)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Card 1: Streak Aktif
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Streak Aktif",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(if (isDark) AmberBgDark else AmberBgLight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = "Streak Aktif",
                                        tint = if (isDark) AmberDark else AmberLight,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "$currentStreak",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) BrandCyan else BrandBlue
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Hari",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            Text(
                                text = streakSejak,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    // Card 2: Rekor Terpanjang
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Rekor Terpanjang",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(BrandBlue.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Rekor Terpanjang",
                                        tint = if (isDark) BrandCyan else BrandBlue,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "$longestStreak",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Hari",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            Text(
                                text = "Sepanjang riwayat ibadah",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }

            // 4. Gentle Action Bar (Perlindungan Ketenangan - Non-judgmental)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isDark) Color(0xFF101B2E) else Color(0xFFEFF6FF),
                    border = BorderStroke(
                        1.dp,
                        if (isDark) DarkBorder else Color(0xFFDBEAFE)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PERLINDUNGAN KETENANGAN",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "Tanpa Beban Bersalah",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) BrandCyan else BrandBlue,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Tombol Jeda Hari Ini (Ikon Vektor Pause)
                            Surface(
                                onClick = {
                                    val jadiAktif = !isJedaTodayActive
                                    scope.launch {
                                        if (jadiAktif) {
                                            kodesTerpilih.forEach { kode ->
                                                when (statusPerKodeHariIni[kode]) {
                                                    // Sudah tercatat aktif/jeda — jangan ditimpa.
                                                    "TEPAT_WAKTU", "TERLAMBAT", "JEDA" -> Unit
                                                    "FREEZE" -> {
                                                        // Jeda menggantikan freeze hari ini — kuota dikembalikan.
                                                        val type = jenisAktif.firstOrNull { it.kode == kode }
                                                        if (type != null) {
                                                            repository.batalkanStreakFreeze(type.id, tahunKini, bulanKini)
                                                        }
                                                        repository.catatIbadah(hariIniIso, kode, "JEDA")
                                                    }
                                                    else -> repository.catatIbadah(hariIniIso, kode, "JEDA")
                                                }
                                            }
                                        } else {
                                            // Matikan Jeda: kembalikan hanya yang berstatus JEDA.
                                            kodesTerpilih.forEach { kode ->
                                                if (statusPerKodeHariIni[kode] == "JEDA") {
                                                    repository.catatIbadah(hariIniIso, kode, "BELUM")
                                                }
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isJedaTodayActive) BrandBlue else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Pause,
                                            contentDescription = "Jeda",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isJedaTodayActive) "Jeda Aktif" else "Jeda Hari Ini",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Istirahat tenang",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Tombol Streak Freeze (Ikon Vektor AcUnit)
                            Surface(
                                onClick = {
                                    if (isFreezeTodayActive) {
                                        scope.launch {
                                            kodesTerpilih.forEach { kode ->
                                                val type = jenisAktif.firstOrNull { it.kode == kode }
                                                if (type != null) {
                                                    repository.batalkanStreakFreeze(type.id, tahunKini, bulanKini)
                                                }
                                            }
                                        }
                                    } else if (freezeQuota > 0) {
                                        showFreezeSheet = true
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isFreezeTodayActive) BrandCyan else BrandCyan.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BrandCyan.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AcUnit,
                                            contentDescription = "Streak Freeze",
                                            tint = if (isDark) BrandCyan else BrandBlue,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Freeze ($freezeQuota/2)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) BrandCyan else BrandBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isFreezeTodayActive) "Terpasang hari ini" else "Pelindung aktif",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Calendar Heatmap Card (bulan yang sedang ditampilkan)
            item {
                CalendarHeatmapCard(
                    statuses = statusesPerHari,
                    tahun = bulanTampil.year,
                    bulan = bulanTampil.monthValue,
                    persentase = persentaseBulan,
                    tanggalKoreksi = tanggalKoreksi,
                    isDark = isDark,
                    bolehMaju = bulanTampil < YearMonth.from(hariIni),
                    onBulanSebelumnya = { bulanTampil = bulanTampil.minusMonths(1) },
                    onBulanBerikutnya = {
                        if (bulanTampil < YearMonth.from(hariIni)) bulanTampil = bulanTampil.plusMonths(1)
                    },
                    onDayClick = { day ->
                        // BR-06: koreksi hanya untuk tanggal dalam jendela H-1 s.d. H-3
                        if (bulanTampil.atDay(day).toString() in tanggalKoreksi) {
                            editingDay = day
                        }
                    }
                )
            }
        }

        // 6. Floating Pill Navbar
        AppBottomNavbar(
            selectedIndex = 1,
            isDark = isDark,
            onSelectTab = onNavigateTab,
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // BottomSheet Konfirmasi Pakai Streak Freeze
        if (showFreezeSheet) {
            ModalBottomSheet(
                onDismissRequest = { showFreezeSheet = false },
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
                                .background(BrandCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AcUnit,
                                contentDescription = null,
                                tint = if (isDark) BrandCyan else BrandBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Gunakan Streak Freeze?",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Sisa kuota bulan ini: $freezeQuota/2",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "Streak aktif kamu akan tetap terlindungi hari ini tanpa mengurangi hitungan beruntun. Sisa kuota bulan ini akan menjadi ${(freezeQuota - 1).coerceAtLeast(0)}/2.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showFreezeSheet = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("Batal", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    kodesTerpilih.forEach { kode ->
                                        val type = jenisAktif.firstOrNull { it.kode == kode }
                                        if (type != null) {
                                            repository.pakaiStreakFreeze(type.id, tahunKini, bulanKini)
                                        }
                                    }
                                }
                                showFreezeSheet = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("Aktifkan Freeze", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // BottomSheet Koreksi Data Mundur (H-1 s.d. H-3)
        editingDay?.let { day ->
            val isoKoreksi = bulanTampil.atDay(day).toString()
            ModalBottomSheet(
                onDismissRequest = { editingDay = null },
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
                    Text(
                        text = "Koreksi Tanggal $day ${NAMA_BULAN[bulanTampil.monthValue - 1]} ${bulanTampil.year}",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Pilih status pencatatan ibadah untuk tanggal ini. Nilai streak akan dihitung ulang otomatis dari log.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            scope.launch {
                                kodesTerpilih.forEach {
                                    repository.catatIbadahDenganKoreksi(isoKoreksi, it, "TEPAT_WAKTU")
                                }
                                editingDay = null
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tepat Waktu", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    kodesTerpilih.forEach {
                                        repository.catatIbadahDenganKoreksi(isoKoreksi, it, "TERLAMBAT")
                                    }
                                    editingDay = null
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Terlambat", fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    kodesTerpilih.forEach {
                                        repository.catatIbadahDenganKoreksi(isoKoreksi, it, "JEDA")
                                    }
                                    editingDay = null
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Jeda", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarHeatmapCard(
    statuses: Map<Int, DayHeatmapStatus>,
    tahun: Int,
    bulan: Int,
    persentase: Int,
    tanggalKoreksi: Set<String>,
    isDark: Boolean,
    bolehMaju: Boolean,
    onBulanSebelumnya: () -> Unit,
    onBulanBerikutnya: () -> Unit,
    onDayClick: (Int) -> Unit
) {
    val daysOfWeek = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Ahd")
    val yearMonth = YearMonth.of(tahun, bulan)
    // Grid dimulai Senin (Sen = slot 0) — sesuai label daysOfWeek.
    val leadingEmptySlots = yearMonth.atDay(1).dayOfWeek.value - 1
    val jumlahHari = yearMonth.lengthOfMonth()
    val totalCells = leadingEmptySlots + jumlahHari
    val rowsCount = (totalCells + 6) / 7
    val namaBulan = NAMA_BULAN[bulan - 1]
    // Tanggal koreksi H-1..H-3 yang jatuh di bulan tampil (masih boleh diedit).
    val hariKoreksiTampil = tanggalKoreksi
        .filter { it.startsWith("%04d-%02d".format(tahun, bulan)) }
        .mapNotNull { it.substringAfterLast('-').toIntOrNull() }
        .sorted()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "$namaBulan $tahun",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Bulan Sebelumnya",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable { onBulanSebelumnya() }
                            .padding(4.dp)
                            .size(18.dp)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Bulan Berikutnya",
                        tint = if (bolehMaju) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier
                            .clickable(enabled = bolehMaju) { onBulanBerikutnya() }
                            .padding(4.dp)
                            .size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) EmeraldBgDark.copy(alpha = 0.7f) else EmeraldBgLight)
                        .border(
                            1.dp,
                            if (isDark) EmeraldDark.copy(alpha = 0.4f) else EmeraldLight.copy(alpha = 0.3f),
                            CircleShape
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$persentase% Terpenuhi",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) EmeraldDark else EmeraldLight,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                daysOfWeek.forEach { dayName ->
                    Text(
                        text = dayName,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until rowsCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNumber = cellIndex - leadingEmptySlots + 1

                            if (dayNumber in 1..jumlahHari) {
                                val status = statuses[dayNumber] ?: DayHeatmapStatus.BELUM
                                val iso = "%04d-%02d-%02d".format(tahun, bulan, dayNumber)
                                HeatmapDayCell(
                                    day = dayNumber,
                                    status = status,
                                    isDark = isDark,
                                    isEditable = iso in tanggalKoreksi,
                                    onClick = { onDayClick(dayNumber) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f).height(34.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendItem(color = BrandBlue, label = "Tepat Waktu")
                LegendItem(color = Color(0xFF7CC4FA), label = "Terlambat")
                LegendItem(color = BrandCyan, label = "Freeze", isDashed = true)
                LegendItem(
                    color = if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9),
                    label = "Belum"
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (hariKoreksiTampil.isNotEmpty()) {
                val rentang = if (hariKoreksiTampil.size > 1) {
                    "${hariKoreksiTampil.first()}–${hariKoreksiTampil.last()}"
                } else {
                    "${hariKoreksiTampil.first()}"
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Ketuk tanggal H-1 s.d. H-3 ($rentang ${namaBulan.take(3)}) untuk koreksi data.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapDayCell(
    day: Int,
    status: DayHeatmapStatus,
    isDark: Boolean,
    isEditable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when (status) {
        DayHeatmapStatus.TEPAT_WAKTU -> BrandBlue
        DayHeatmapStatus.TERLAMBAT -> Color(0xFF7CC4FA)
        DayHeatmapStatus.FREEZE, DayHeatmapStatus.JEDA ->
            if (isDark) Color(0xFF0C4A6E).copy(alpha = 0.4f) else Color(0xFFF0F9FF)
        DayHeatmapStatus.BELUM ->
            if (isDark) Color(0xFF1E293B).copy(alpha = 0.55f) else Color(0xFFF1F5F9)
    }

    val textColor = when (status) {
        DayHeatmapStatus.TEPAT_WAKTU -> Color.White
        DayHeatmapStatus.TERLAMBAT -> Color(0xFF0F172A)
        DayHeatmapStatus.FREEZE, DayHeatmapStatus.JEDA -> if (isDark) BrandCyan else BrandBlue
        DayHeatmapStatus.BELUM ->
            if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8)
    }

    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .then(
                if (isEditable) Modifier.clickable { onClick() } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (status == DayHeatmapStatus.FREEZE || status == DayHeatmapStatus.JEDA) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = BrandCyan,
                    style = Stroke(
                        width = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    ),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$day",
                fontSize = if (status == DayHeatmapStatus.FREEZE || status == DayHeatmapStatus.JEDA) 9.sp else 11.sp,
                fontWeight = if (status == DayHeatmapStatus.BELUM) FontWeight.Normal else FontWeight.Bold,
                color = textColor,
                lineHeight = 10.sp
            )
            if (status == DayHeatmapStatus.FREEZE) {
                Icon(
                    imageVector = Icons.Rounded.AcUnit,
                    contentDescription = "Freeze",
                    tint = if (isDark) BrandCyan else BrandBlue,
                    modifier = Modifier.size(9.dp)
                )
            } else if (status == DayHeatmapStatus.JEDA) {
                Icon(
                    imageVector = Icons.Rounded.Pause,
                    contentDescription = "Jeda",
                    tint = if (isDark) BrandCyan else BrandBlue,
                    modifier = Modifier.size(9.dp)
                )
            }
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    isDashed: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (isDashed) color.copy(alpha = 0.2f) else color)
                .then(
                    if (isDashed) Modifier.border(1.dp, color, RoundedCornerShape(3.dp)) else Modifier
                )
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}
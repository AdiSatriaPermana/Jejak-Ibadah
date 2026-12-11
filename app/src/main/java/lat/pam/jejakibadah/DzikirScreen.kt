package lat.pam.jejakibadah

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.time.LocalDate
import kotlinx.coroutines.launch
import lat.pam.jejakibadah.data.local.AppDatabase
import lat.pam.jejakibadah.data.local.entity.DzikirEntity
import lat.pam.jejakibadah.data.local.entity.TasbihHistoryEntity
import lat.pam.jejakibadah.data.seed.DzikirSeeder
import lat.pam.jejakibadah.ui.theme.*

@Composable
fun DzikirScreen(
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onNavigateTab: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val dao = remember { AppDatabase.getDatabase(context).jejakIbadahDao() }

    // Seed bacaan dari assets/dzikir_data.json ke Room jika tabel masih kosong
    LaunchedEffect(Unit) {
        DzikirSeeder.seeder(dao, context)
    }

    // Mode Segmented Switcher: 0 = Bacaan Dzikir, 1 = Tasbih Digital
    var selectedMode by remember { mutableIntStateOf(0) }

    // Kategori Sub-tabs & pemetaan ke kunci database
    val categories = listOf(
        "Pagi" to "PAGI",
        "Petang" to "PETANG",
        "Setelah Salat" to "SETELAH_SALAT",
        "Doa Harian" to "DOA_HARIAN"
    )
    var selectedCategoryLabel by remember { mutableStateOf("Pagi") }
    val selectedCategoryKey = categories.firstOrNull { it.first == selectedCategoryLabel }?.second ?: "PAGI"

    // Ambil daftar bacaan dari Room secara reaktif
    val dzikirList by dao.getDzikirByKategori(selectedCategoryKey).collectAsState(initial = emptyList())

    // Skala Ukuran Huruf (Aa button)
    var isLargeText by remember { mutableStateOf(false) }
    val bodyFontSize = if (isLargeText) 15.sp else 13.sp

    // State Tasbih Digital + Sinkronisasi ke Room (TasbihHistoryEntity)
    var tasbihKey by remember { mutableStateOf("tasbih_default") }
    var tasbihTitle by remember { mutableStateOf("Subhanallah wa bihamdihi") }
    var tasbihCount by remember { mutableIntStateOf(0) }
    var tasbihTarget by remember { mutableIntStateOf(33) } // 33, 99, atau 0 (∞)
    var hapticEnabled by remember { mutableStateOf(true) }
    var savedMessage by remember { mutableStateOf(false) }

    val savedTasbih by dao.getTasbih(tasbihKey).collectAsState(initial = null)
    LaunchedEffect(savedTasbih) {
        savedTasbih?.let { entity ->
            tasbihCount = entity.jumlah
            tasbihTarget = entity.target
        }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Mobile Header Bar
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
                            text = "Dzikir & Tasbih",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Lafalkan dengan penuh ketenteraman hati",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { isLargeText = !isLargeText },
                            shape = CircleShape,
                            color = if (isLargeText) BrandBlue else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Aa",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLargeText) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Surface(
                            onClick = { hapticEnabled = !hapticEnabled },
                            shape = CircleShape,
                            color = if (hapticEnabled) BrandBlue.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (hapticEnabled) BrandBlue.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (hapticEnabled) Icons.Rounded.GraphicEq else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = "Getar Haptic",
                                    tint = if (hapticEnabled) (if (isDarkTheme) BrandCyan else BrandBlue) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Segmented Mode Pill Switcher (Bacaan Dzikir vs Tasbih Digital)
            item {
                Surface(
                    shape = CircleShape,
                    color = if (isDarkTheme) DarkCard else Color(0xFFEEF2F6),
                    border = if (isDarkTheme) BorderStroke(1.dp, DarkBorder) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                    ) {
                        val modes = listOf("Bacaan Dzikir", "Tasbih Digital")
                        modes.forEachIndexed { index, title ->
                            val active = selectedMode == index
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            active && isDarkTheme -> BrandBlue
                                            active -> Color.White
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { selectedMode = index }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        active && isDarkTheme -> Color.White
                                        active -> BrandBlue
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // 3. Mode 0: Daftar Bacaan Dzikir dari Room
            if (selectedMode == 0) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(categories) { (label, _) ->
                            val isSelected = selectedCategoryLabel == label
                            Surface(
                                onClick = { selectedCategoryLabel = label },
                                shape = CircleShape,
                                color = if (isSelected) BrandBlue else MaterialTheme.colorScheme.surface,
                                border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                items(dzikirList, key = { it.id }) { item ->
                    DzikirEntityCard(
                        item = item,
                        bodyFontSize = bodyFontSize,
                        isDark = isDarkTheme,
                        onPracticeTasbih = {
                            tasbihKey = "dzikir_${item.id}"
                            tasbihTitle = item.judul
                            tasbihTarget = if (item.jumlahBaca > 1) item.jumlahBaca else 33
                            tasbihCount = 0
                            savedMessage = false
                            selectedMode = 1
                        },
                        onShare = {
                            val shareText = buildString {
                                append("${item.judul} (Dibaca ${item.jumlahBaca}x)\n\n")
                                if (item.arab.isNotBlank()) append("${item.arab}\n\n")
                                append("${item.latin}\n\n")
                                append("Artinya: ${item.terjemahan}\n")
                                if (item.sumber.isNotBlank()) append("(${item.sumber})\n")
                                append("\n— Jejak Ibadah")
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "Bagikan Dzikir"))
                        },
                        onToggleBookmark = {
                            scope.launch {
                                dao.updateFavoritDzikir(item.id, !item.favorit)
                            }
                        }
                    )
                }
            } else {
                // 4. Mode 1: Tasbih Digital (Tersimpan ke Room)
                item {
                    DigitalTasbihCard(
                        title = tasbihTitle,
                        count = tasbihCount,
                        target = tasbihTarget,
                        isDark = isDarkTheme,
                        hapticEnabled = hapticEnabled,
                        savedMessage = savedMessage,
                        onIncrement = {
                            if (hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            savedMessage = false
                            tasbihCount = if (tasbihTarget > 0 && tasbihCount >= tasbihTarget) {
                                if (hapticEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                1
                            } else {
                                tasbihCount + 1
                            }
                        },
                        onReset = {
                            tasbihCount = 0
                            savedMessage = false
                            scope.launch {
                                dao.upsertTasbih(
                                    TasbihHistoryEntity(
                                        id = savedTasbih?.id ?: 0,
                                        dzikirKey = tasbihKey,
                                        jumlah = 0,
                                        target = tasbihTarget
                                    )
                                )
                            }
                        },
                        onSelectTarget = { newTarget ->
                            tasbihTarget = newTarget
                            if (newTarget > 0 && tasbihCount > newTarget) {
                                tasbihCount = 0
                            }
                        },
                        onToggleHaptic = { hapticEnabled = !hapticEnabled },
                        onSaveLog = {scope.launch {
                            dao.upsertTasbih(
                                TasbihHistoryEntity(
                                    id = savedTasbih?.id ?: 0,
                                    dzikirKey = tasbihKey,
                                    jumlah = tasbihCount,
                                    target = tasbihTarget
                                )
                            )
                            savedMessage = true
                            if (hapticEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                        }
                    )
                }
            }
        }

        // 5. Floating Pill Navbar Konsisten (Index 2 = Dzikir aktif)
        AppBottomNavbar(
            selectedIndex = 2,
            isDark = isDarkTheme,
            onSelectTab = onNavigateTab,
            hazeState = hazeState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun DzikirEntityCard(
    item: DzikirEntity,
    bodyFontSize: TextUnit,
    isDark: Boolean,
    onPracticeTasbih: () -> Unit,
    onShare: () -> Unit,
    onToggleBookmark: () -> Unit
) {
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isDark) BrandCyan else BrandBlue)
                    )
                    Text(
                        text = item.judul,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) BrandBlue.copy(alpha = 0.22f) else Color(0xFFF0F9FF))
                        .border(
                            1.dp,
                            if (isDark) BrandCyan.copy(alpha = 0.35f) else Color(0xFFBAE6FD),
                            CircleShape
                        )
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Dibaca ${item.jumlahBaca}x",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) BrandCyan else BrandBlue,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (item.arab.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = item.arab,
                    fontSize = (bodyFontSize.value + 7).sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = (bodyFontSize.value + 16).sp,
                    textAlign = TextAlign.End,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = item.latin,
                fontSize = bodyFontSize,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Medium,
                lineHeight = (bodyFontSize.value + 7).sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.terjemahan,
                fontSize = (bodyFontSize.value - 1).sp,
                lineHeight = (bodyFontSize.value + 5).sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.sumber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallCircleAction(
                        icon = Icons.Rounded.PlayArrow,
                        contentDesc = "Hitung di Tasbih",
                        isDark = isDark,
                        onClick = onPracticeTasbih
                    )
                    SmallCircleAction(
                        icon = Icons.Rounded.Share,
                        contentDesc = "Bagikan",
                        isDark = isDark,
                        onClick = onShare
                    )
                    SmallCircleAction(
                        icon = if (item.favorit) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDesc = "Simpan",
                        isDark = isDark,
                        tint = if (item.favorit) BrandBlue else null,
                        onClick = onToggleBookmark
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallCircleAction(
    icon: ImageVector,
    contentDesc: String,
    isDark: Boolean,
    tint: Color? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isDark) DarkSubCard else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.size(30.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun DigitalTasbihCard(
    title: String,
    count: Int,
    target: Int,
    isDark: Boolean,
    hapticEnabled: Boolean,
    savedMessage: Boolean,
    onIncrement: () -> Unit,
    onReset: () -> Unit,
    onSelectTarget: (Int) -> Unit,
    onToggleHaptic: () -> Unit,
    onSaveLog: () -> Unit
) {
    val rawProgress = when {
        target <= 0 -> (count % 100) / 100f
        else -> (count.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        label = "tasbihProgress"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val circleScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        label = "tasbihScale"
    )

    val ringActiveColor = if (isDark) BrandCyan else BrandBlue
    val ringTrackColor = if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, ringActiveColor, CircleShape)
                    )
                    Text(
                        text = "Tasbih Digital",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDark) DarkCanvas else Color(0xFFF1F5F9))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val targets = listOf(Pair(33, "33"), Pair(99, "99"), Pair(0, "∞"))
                    targets.forEach { (value, label) ->
                        val active = target == value
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) BrandBlue else Color.Transparent)
                                .clickable { onSelectTarget(value) }
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(188.dp)
                        .scale(circleScale)
                        .clip(CircleShape)
                        .background(if (isDark) DarkSubCard.copy(alpha = 0.65f) else Color(0xFFF8FAFC))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onIncrement
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    ) {
                        val strokeWidth = 10.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(
                            (size.width - diameter) / 2f,
                            (size.height - diameter) / 2f
                        )
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = ringTrackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        drawArc(
                            color = ringActiveColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$count",
                            fontSize = 44.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 46.sp
                        )
                        Text(
                            text = if (target > 0) "/ $target" else "/ ∞",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Ketuk lingkaran di atas untuk menghitung",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (savedMessage) {
                                if (isDark) EmeraldBgDark else EmeraldBgLight
                            } else if (isDark) {
                                BrandBlue.copy(alpha = 0.2f)
                            } else {
                                Color(0xFFF0F9FF)
                            }
                        )
                        .border(
                            1.dp,
                            if (savedMessage) {
                                if (isDark) EmeraldDark.copy(alpha = 0.4f) else EmeraldLight.copy(alpha = 0.35f)
                            } else if (isDark) {
                                BrandCyan.copy(alpha = 0.3f)
                            } else {
                                Color(0xFFBAE6FD)
                            },
                            CircleShape
                        )
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (savedMessage) Icons.Rounded.CheckCircle else if (hapticEnabled) Icons.Rounded.GraphicEq else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = if (savedMessage) {
                            if (isDark) EmeraldDark else EmeraldLight
                        } else if (isDark) {
                            BrandCyan
                        } else {
                            BrandBlue
                        },
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (savedMessage) "Tersimpan ke catatan dzikir hari ini"
                        else if (hapticEnabled) "Getar haptic aktif"
                        else "Mode senyap (tanpa getar)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (savedMessage) {
                            if (isDark) EmeraldDark else EmeraldLight
                        } else if (isDark) {
                            BrandCyan
                        } else {
                            BrandBlue
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onReset() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Reset",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onToggleHaptic() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (hapticEnabled) Icons.Rounded.GraphicEq else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = if (hapticEnabled) (if (isDark) BrandCyan else BrandBlue) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (hapticEnabled) "Haptic" else "Senyap",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hapticEnabled) (if (isDark) BrandCyan else BrandBlue) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSaveLog() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Simpan",
                        tint = if (isDark) EmeraldDark else EmeraldLight,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Simpan",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) EmeraldDark else EmeraldLight
                    )
                }
            }
        }
    }
}
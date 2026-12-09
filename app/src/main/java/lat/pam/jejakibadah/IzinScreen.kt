package lat.pam.jejakibadah

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import lat.pam.jejakibadah.ui.theme.BrandBlue
import lat.pam.jejakibadah.ui.theme.BrandCyan
import lat.pam.jejakibadah.ui.theme.EmeraldDark
import lat.pam.jejakibadah.ui.theme.EmeraldLight

/**
 * Layar izin (intro sekali jalan, langkah ke-3).
 * Meminta izin Lokasi & Notifikasi di sini — bukan lagi saat aplikasi pertama dibuka.
 *
 * @param onIzinSelesai dipanggil SEKALI setelah dialog izin ditutup (atau saat Lewati),
 *   untuk menjalankan efek samping lama: ambil lokasi terakhir + jadwalkan azan harian.
 * @param onSelesai dipanggil SEKALI untuk lanjut ke Login (atau Beranda jika sudah masuk).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IzinScreen(
    isDarkTheme: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onToggleTheme: () -> Unit = {},
    onKembali: () -> Unit = {},
    onIzinSelesai: () -> Unit = {},
    onSelesai: () -> Unit = {}
) {
    val context = LocalContext.current
    val screenBg = MaterialTheme.colorScheme.background
    val cardBg = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outline
    val primaryText = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant
    val accentBlue = if (isDarkTheme) BrandCyan else BrandBlue
    val iconBg = if (isDarkTheme) Color(0xFF0C2340) else Color(0xFFEFF6FF)
    val successColor = if (isDarkTheme) EmeraldDark else EmeraldLight

    var lokasiDiberikan by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var notifikasiDiberikan by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    // Efek samping (lokasi + jadwal azan) & navigasi hanya dijalankan masing-masing sekali
    var efekSudahJalan by remember { mutableStateOf(false) }
    var sudahSelesai by remember { mutableStateOf(false) }

    val jalankanEfekSamping = {
        if (!efekSudahJalan) {
            efekSudahJalan = true
            onIzinSelesai()
        }
    }
    val selesai = {
        if (!sudahSelesai) {
            sudahSelesai = true
            onSelesai()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { hasil ->
        lokasiDiberikan = hasil[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            hasil[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        notifikasiDiberikan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasil[Manifest.permission.POST_NOTIFICATIONS] == true
        } else {
            true
        }
        jalankanEfekSamping()
    }

    val semuaDiberikan = lokasiDiberikan && notifikasiDiberikan

    // Jika semua izin sudah diberikan, langsung lanjut tanpa menunggu tombol
    LaunchedEffect(semuaDiberikan) {
        if (semuaDiberikan) {
            jalankanEfekSamping()
            selesai()
        }
    }

    fun mintaIzin() {
        val permissionsToRequest = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(permissionsToRequest)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = screenBg,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onKembali,
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali",
                                tint = primaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(cardBg)
                            .border(1.dp, borderColor, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "IZIN APLIKASI",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = secondaryText,
                            maxLines = 1
                        )
                    }

                    Surface(
                        onClick = onToggleTheme,
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Ganti Tema",
                                tint = accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Text(
                    text = "Izinkan Akses",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
                Text(
                    text = "Beberapa izin diperlukan agar fitur berjalan optimal. Data Anda tetap aman di perangkat ini.",
                    fontSize = 12.sp,
                    color = secondaryText,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier
                        .padding(top = 6.dp, bottom = 4.dp)
                        .widthIn(max = 340.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                HorizontalDivider(color = borderColor)

                Spacer(modifier = Modifier.height(8.dp))

                // Kartu Lokasi
                KartuIzin(
                    ikon = Icons.Rounded.LocationOn,
                    judul = "Lokasi",
                    deskripsi = "Untuk jadwal salat sesuai koordinat Anda dan penunjuk arah kiblat.",
                    diberikan = lokasiDiberikan,
                    labelDiberikan = "Diberikan",
                    labelBelum = "Belum diizinkan",
                    iconBg = iconBg,
                    accentBlue = accentBlue,
                    successColor = successColor,
                    cardBg = cardBg,
                    borderColor = borderColor,
                    primaryText = primaryText,
                    secondaryText = secondaryText
                )

                // Kartu Notifikasi
                KartuIzin(
                    ikon = Icons.Rounded.Notifications,
                    judul = "Notifikasi",
                    deskripsi = "Untuk pengingat azan dan jadwal salat tepat waktu.",
                    diberikan = notifikasiDiberikan,
                    labelDiberikan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Diberikan" else "Aktif secara bawaan",
                    labelBelum = "Belum diizinkan",
                    iconBg = iconBg,
                    accentBlue = accentBlue,
                    successColor = successColor,
                    cardBg = cardBg,
                    borderColor = borderColor,
                    primaryText = primaryText,
                    secondaryText = secondaryText
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Tombol Utama: Izinkan
                Button(
                    onClick = { mintaIzin() },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Izinkan",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Lewati (tetap lanjut ke login)
                TextButton(onClick = {
                    jalankanEfekSamping()
                    selesai()
                }) {
                    Text(
                        text = "Lewati",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryText
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Anda dapat mengubah izin kapan saja melalui Pengaturan Android.",
                    fontSize = 11.sp,
                    color = secondaryText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/** Kartu satu izin: ikon, judul, deskripsi, dan status diberikan/belum. */
@Composable
private fun KartuIzin(
    ikon: ImageVector,
    judul: String,
    deskripsi: String,
    diberikan: Boolean,
    labelDiberikan: String,
    labelBelum: String,
    iconBg: Color,
    accentBlue: Color,
    successColor: Color,
    cardBg: Color,
    borderColor: Color,
    primaryText: Color,
    secondaryText: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ikon,
                    contentDescription = null,
                    tint = accentBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = judul,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
                Text(
                    text = deskripsi,
                    fontSize = 11.5.sp,
                    color = secondaryText,
                    lineHeight = 16.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (diberikan) successColor else secondaryText,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (diberikan) labelDiberikan else labelBelum,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (diberikan) successColor else secondaryText
                    )
                }
            }
        }
    }
}

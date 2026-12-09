package lat.pam.jejakibadah.ui.components.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lat.pam.jejakibadah.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerSection(
    selectedCity: String,
    gpsAuto: Boolean,
    calculationMethod: String,
    ihtiyatiMinutes: Int,
    azanMode: String,
    onCityChange: (String) -> Unit,
    onGpsAutoChange: (Boolean) -> Unit,
    onMethodChange: (String) -> Unit,
    onIhtiyatiChange: (Int) -> Unit,
    onAzanModeChange: (String) -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val activeAccent = if (isDark) BrandCyan else BrandBlue
    val iconContainerBg = if (isDark) Color(0xFF0C2340) else Color(0xFFEFF6FF)
    val iconContainerBorder = if (isDark) BrandCyan.copy(alpha = 0.28f) else Color(0xFFDBEAFE)
    var showAntiDelaySheet by remember { mutableStateOf(false) }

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
                val nextGps = !gpsAuto
                onGpsAutoChange(nextGps)
                onCityChange(if (nextGps) "Bandung, Jawa Barat" else "Jakarta Pusat, DKI")
            }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        SettingsNavigationRow(
            icon = Icons.Rounded.Settings,
            title = "Metode Perhitungan",
            subtitle = null,
            badgeText = calculationMethod,
            isPillBadge = false,
            isDark = isDark,
            iconBg = iconContainerBg,
            iconBorder = iconContainerBorder,
            onClick = {
                val nextMethod = when (calculationMethod) {
                    "Kemenag RI" -> "MWL (Rabithah)"
                    "MWL (Rabithah)" -> "Umm al-Qura"
                    else -> "Kemenag RI"
                }
                onMethodChange(nextMethod)
            }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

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
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(8.dp)
                    )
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
                        .clickable { if (ihtiyatiMinutes > 0) onIhtiyatiChange(ihtiyatiMinutes - 1) }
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
                        .clickable { if (ihtiyatiMinutes < 5) onIhtiyatiChange(ihtiyatiMinutes + 1) }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        SettingsNavigationRow(
            icon = Icons.Rounded.Notifications,
            title = "Suara & Mode Azan",
            subtitle = "Subuh, Zuhur, Asar, Magrib, Isya",
            badgeText = azanMode,
            isPillBadge = false,
            isDark = isDark,
            iconBg = iconContainerBg,
            iconBorder = iconContainerBorder,
            onClick = {
                val nextMode = when (azanMode) {
                    "Azan Penuh" -> "Takbir Singkat"
                    "Takbir Singkat" -> "Getar Saja"
                    else -> "Azan Penuh"
                }
                onAzanModeChange(nextMode)
            }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isDark) Color(0xFF281C0E).copy(alpha = 0.45f) else Color(0xFFFFFBEB)
                )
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
}
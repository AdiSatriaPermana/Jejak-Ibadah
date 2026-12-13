package app.project.kel7.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.project.kel7.util.HariBesar
import app.project.kel7.util.HariBesarIslam
import app.project.kel7.util.HijriDateInfo
import app.project.kel7.util.JenisHariBesar
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Data tampilan untuk dialog keterangan satu hari.
 * Dipakai bersama oleh kalender Hijriah (KiblatScreen) dan card Beranda (HomeScreen).
 */
data class KeteranganHari(
    /** Judul utama, mis. "Puasa Arafah" */
    val judul: String,
    /** Label kecil di atas judul, mis. "Hari Besar Islam" / "Puasa Sunnah" — null untuk tanggal biasa */
    val label: String?,
    /** Tanggal Hijriah, mis. "9 Zulhijah 1448 H" */
    val tanggalHijri: String,
    /** Tanggal Masehi, mis. "Sabtu, 15 Agustus 2026" */
    val tanggalMasehi: String,
    /** Deskripsi panjang */
    val keterangan: String,
    /** True bila ini hari puasa (untuk aksen warna label) */
    val isPuasa: Boolean = false
)

/**
 * Membangun [KeteranganHari] dari hasil hari besar / puasa sunnah pada suatu tanggal.
 * Keduanya null → tanggal biasa.
 */
fun buatKeteranganHari(
    event: HariBesar?,
    puasaSunnah: String?,
    hijri: HijriDateInfo,
    masehi: LocalDate,
    localeId: Locale = Locale.forLanguageTag("id-ID")
): KeteranganHari {
    val tanggalHijri = hijri.formattedFull
    val tanggalMasehi = masehi.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", localeId))

    return when {
        event != null -> KeteranganHari(
            judul = event.nama,
            label = if (event.jenis == JenisHariBesar.PUASA) "Puasa Sunnah" else "Hari Besar Islam",
            tanggalHijri = tanggalHijri,
            tanggalMasehi = tanggalMasehi,
            keterangan = event.keterangan,
            isPuasa = event.jenis == JenisHariBesar.PUASA
        )

        puasaSunnah != null -> KeteranganHari(
            judul = "Puasa $puasaSunnah",
            label = "Puasa Sunnah",
            tanggalHijri = tanggalHijri,
            tanggalMasehi = tanggalMasehi,
            keterangan = HariBesarIslam.keteranganPuasaSunnah(puasaSunnah),
            isPuasa = true
        )

        else -> KeteranganHari(
            judul = "Tanggal Biasa",
            label = null,
            tanggalHijri = tanggalHijri,
            tanggalMasehi = tanggalMasehi,
            keterangan = "Tidak ada hari besar Islam atau puasa sunnah yang jatuh pada tanggal ini."
        )
    }
}

/**
 * Dialog keterangan satu hari (hari besar / puasa sunnah / tanggal biasa).
 * Dipakai saat cell kalender diklik dan saat card Beranda diketuk.
 */
@Composable
fun KeteranganHariDialog(
    info: KeteranganHari,
    onDismiss: () -> Unit
) {
    val accent = if (info.isPuasa) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.secondary

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                info.label?.let {
                    Text(
                        text = it.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = accent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = info.judul,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = info.tanggalHijri,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                Text(
                    text = info.tanggalMasehi,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = info.keterangan,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Tutup",
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
        },
        modifier = Modifier.padding(8.dp)
    )
}

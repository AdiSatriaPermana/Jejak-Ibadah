package lat.pam.jejakibadah.util

import android.content.Context
import lat.pam.jejakibadah.data.local.entity.IbadahLogEntity
import java.io.File

/**
 * KERANGKA — Ekspor riwayat ibadah ke berkas .csv (PDF modul 6).
 *
 * Pemilik tugas: Orang 2 (feat/backend-streak-persistensi).
 * Saat ini tombol 'Ekspor Riwayat Ibadah' di SettingsScreen.kt (L721-723)
 * HANYA menampilkan toast palsu — belum ada berkas yang ditulis.
 */
object CsvExporter {

    /**
     * Menulis seluruh [logs] ke FileProvider cache, lalu membagikannya
     * (share intent) agar pengguna dapat membuka/mengirim CSV-nya.
     *
     * Header yang diharapkan: tanggal,jenis_ibadah,status,jumlah,waktu_catat
     */
    fun eksporRiwayatCsv(context: Context, logs: List<IbadahLogEntity>): File {
        TODO("Orang 2: tulis CSV ke context.cacheDir, bagikan via FileProvider (tambahkan <provider> di AndroidManifest)")
    }

    /** Konversi satu baris log menjadi baris CSV (escaping tanda koma & kutip). */
    fun barisCsv(log: IbadahLogEntity): String {
        TODO("Orang 2: format aman CSV")
    }
}

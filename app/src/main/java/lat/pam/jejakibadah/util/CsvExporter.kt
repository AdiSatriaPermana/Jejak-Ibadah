package lat.pam.jejakibadah.util

import android.content.Context
import lat.pam.jejakibadah.data.local.entity.IbadahLogEntity
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Ekspor riwayat ibadah ke berkas .csv (PDF modul 6) — Orang 2, Fase 8.
 *
 * Berkas ditulis ke folder `cacheDir/ekspor/` yang dicakup `<cache-path>`
 * pada `res/xml/file_paths.xml`, sehingga FileProvider dapat membagikannya
 * lewat share intent (pemanggil: SettingsScreen.kt — tombol 'Ekspor Riwayat Ibadah').
 *
 * Header: tanggal,jenis_ibadah,status,jumlah,waktu_catat
 */
object CsvExporter {

    private val FORMAT_WAKTU = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    /**
     * Menulis seluruh [logs] (diurutkan per tanggal) ke berkas CSV baru
     * di dalam cache aplikasi, lalu mengembalikannya untuk dibagikan.
     *
     * @param namaPerTypeId pemetaan `typeId` -> nama jenis ibadah tampilan
     *                      (mis. "Salat Subuh"); bila kosong dipakai `typeId`.
     */
    fun eksporRiwayatCsv(
        context: Context,
        logs: List<IbadahLogEntity>,
        namaPerTypeId: Map<Int, String> = emptyMap(),
    ): File {
        val folder = File(context.cacheDir, "ekspor").apply { mkdirs() }
        val berkas = File(folder, "riwayat_ibadah_${System.currentTimeMillis()}.csv")

        val isi = buildString {
            appendLine("tanggal,jenis_ibadah,status,jumlah,waktu_catat")
            logs.sortedWith(compareBy({ it.tanggal }, { it.typeId })).forEach { log ->
                appendLine(barisCsv(log, namaPerTypeId[log.typeId] ?: log.typeId.toString()))
            }
        }
        berkas.writeText(isi, Charsets.UTF_8)
        return berkas
    }

    /**
     * Konversi satu baris log menjadi baris CSV (escaping tanda koma & kutip).
     * @param namaJenis nama tampilan jenis ibadah untuk kolom `jenis_ibadah`.
     */
    fun barisCsv(log: IbadahLogEntity, namaJenis: String = log.typeId.toString()): String =
        listOf(
            log.tanggal,
            namaJenis,
            log.status,
            log.jumlah?.toString().orEmpty(),
            if (log.waktuCatat > 0) {
                FORMAT_WAKTU.format(
                    Instant.ofEpochMilli(log.waktuCatat).atZone(ZoneId.systemDefault())
                )
            } else ""
        ).joinToString(",") { escape(it) }

    /** Bungkus nilai berisi koma/kutip/baris-baru dengan kutip, gandakan kutip internal. */
    private fun escape(nilai: String): String =
        if (nilai.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + nilai.replace("\"", "\"\"") + "\""
        } else {
            nilai
        }
}

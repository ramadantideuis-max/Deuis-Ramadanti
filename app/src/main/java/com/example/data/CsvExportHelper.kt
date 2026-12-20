package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object CsvExportHelper {

    fun exportAndShareAttendanceCsv(
        context: Context,
        monthKey: String,
        employeeName: String,
        employeeId: String,
        records: List<AttendanceRecord>,
    ): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "rekap_hadirku_${monthKey}.csv"
        val file = File(exportDir, fileName)

        val csv = buildString {
            // UTF-8 BOM for clean Excel import
            append('\uFEFF')
            appendLine("Nama,ID Karyawan,Tanggal,Hari,Check-In,Check-Out,Durasi (Menit),Mode Kerja,Status,Lokasi Masuk,Lokasi Keluar,Catatan")
            records.sortedBy { it.dateKey }.forEach { rec ->
                appendLine(
                    listOf(
                        escapeCsv(employeeName),
                        escapeCsv(employeeId),
                        escapeCsv(rec.dateKey),
                        escapeCsv(AttendanceDateUtils.formatDayOfWeek(rec.dateKey)),
                        escapeCsv(rec.checkInTime),
                        escapeCsv(rec.checkOutTime.orEmpty()),
                        (rec.durationMinutes ?: 0L).toString(),
                        escapeCsv(rec.modeEnum.label),
                        escapeCsv(rec.statusEnum.label),
                        escapeCsv(rec.locationLabel.orEmpty()),
                        escapeCsv(rec.checkOutLocationLabel.orEmpty()),
                        escapeCsv(rec.note.orEmpty()),
                    ).joinToString(",")
                )
            }
        }
        file.writeText(csv, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_SUBJECT,
                "Rekap Absensi HadirKu - ${AttendanceDateUtils.formatMonthLabel(monthKey)}",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Bagikan Rekap CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}

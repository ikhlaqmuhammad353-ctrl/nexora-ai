package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.domain.model.AnalyticsDataPoint
import com.example.domain.model.AnalyticsSummary
import java.io.File
import java.io.FileOutputStream

object AnalyticsAndExportHelper {

    fun parseCsv(rawCsv: String): AnalyticsSummary? {
        val lines = rawCsv.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size < 2) return null
        val headers = lines.first().split(",").map { it.trim() }
        if (headers.size < 2) return null

        val rows = lines.drop(1).map { line -> line.split(",").map { it.trim() } }
        var numericColIdx = -1
        for (col in 1 until headers.size) {
            val validCount = rows.count { row -> row.getOrNull(col)?.toDoubleOrNull() != null }
            if (validCount > 0) {
                numericColIdx = col
                break
            }
        }
        if (numericColIdx == -1) return null

        val points = rows.mapNotNull { row ->
            val label = row.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val value = row.getOrNull(numericColIdx)?.toDoubleOrNull() ?: return@mapNotNull null
            AnalyticsDataPoint(label = label, value = value)
        }
        if (points.isEmpty()) return null

        val values = points.map { it.value }
        return AnalyticsSummary(
            columnNames = headers,
            rowCount = rows.size,
            metricColumn = headers[numericColIdx],
            min = values.minOrNull() ?: 0.0,
            max = values.maxOrNull() ?: 0.0,
            average = values.average(),
            sum = values.sum(),
            points = points
        )
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareTextContent(context: Context, subject: String, content: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Export via"))
    }

    fun exportTextAsFile(
        context: Context,
        fileNamePrefix: String,
        extension: String,
        mimeType: String,
        content: String
    ) {
        try {
            val cacheDir = File(context.cacheDir, "nexora_exports").apply { mkdirs() }
            val safeName = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "nexora_export" }
            val file = File(cacheDir, "${safeName}_${System.currentTimeMillis()}.$extension")
            file.writeText(content)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share ${file.name}"))
        } catch (e: Exception) {
            Toast.makeText(context, "File export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    fun saveAndShareBitmap(context: Context, bitmap: Bitmap, title: String) {
        try {
            val cacheDir = File(context.cacheDir, "nexora_exports").apply { mkdirs() }
            val safeName = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(30).ifBlank { "nexora_image" }
            val file = File(cacheDir, "${safeName}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title.take(60))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Save or Share Artwork"))
        } catch (e: Exception) {
            Toast.makeText(context, "Save failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareLocalFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        try {
            if (!file.exists()) {
                Toast.makeText(context, "Exported file not found.", Toast.LENGTH_SHORT).show()
                return
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
        } catch (e: Exception) {
            Toast.makeText(context, "Share failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }
}

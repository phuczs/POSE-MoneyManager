package com.example.moneymanager.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.moneymanager.domain.model.Transaction
import com.example.moneymanager.domain.repository.ExportRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class AndroidExportRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : ExportRepository {

    companion object {
        private const val TAG = "AndroidExportRepo"
    }

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    private val numberFormat = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 2
    }

    /**
     * Always write to app-private cache/exports directory first so FileProvider can share it
     * reliably on all Android versions without triggering Scoped Storage EACCES errors.
     */
    private fun getExportDirectory(): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }
        return exportDir
    }

    /**
     * Copies the generated export file into the public Downloads directory using MediaStore
     * on Android 10+ (API 29+) so it is immediately visible in the system Files / Downloads app.
     */
    private fun copyToPublicDownloads(sourceFile: File, displayName: String, mimeType: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            } else {
                @Suppress("DEPRECATION")
                val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (publicDownloads.exists() || publicDownloads.mkdirs()) {
                    val destFile = File(publicDownloads, displayName)
                    sourceFile.copyTo(destFile, overwrite = true)
                }
            }
        } catch (e: Exception) {
            // Non-fatal: the cached file is still valid and shareable via FileProvider
            Log.w(TAG, "Could not copy export to public Downloads: ${e.message}")
        }
    }

    override suspend fun exportToCsv(
        transactions: List<Transaction>,
        fileName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val exportDir = getExportDirectory()
            val finalName = if (fileName.endsWith(".csv", ignoreCase = true)) fileName else "$fileName.csv"
            val file = File(exportDir, finalName)

            val sb = java.lang.StringBuilder()
            // UTF-8 BOM for Excel compatibility
            sb.append('\uFEFF')
            // Header
            sb.append("ID,Date,Type,Category,Amount,Description\n")

            for (tx in transactions) {
                val dateStr = dateFormat.format(Date(tx.date))
                val safeDesc = "\"" + tx.description.replace("\"", "\"\"").replace("\n", " ") + "\""
                val safeCat = "\"" + tx.category.replace("\"", "\"\"").replace("\n", " ") + "\""
                val plainAmount = java.math.BigDecimal.valueOf(tx.amount).stripTrailingZeros().toPlainString()
                sb.append("${tx.id},$dateStr,${tx.type},$safeCat,$plainAmount,$safeDesc\n")
            }

            file.writeText(sb.toString(), Charsets.UTF_8)
            copyToPublicDownloads(file, finalName, "text/csv")
            Result.success(file)
        } catch (e: Exception) {
            Log.e(TAG, "CSV export failed", e)
            Result.failure(e)
        }
    }

    override suspend fun exportToPdf(
        transactions: List<Transaction>,
        title: String,
        fileName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        try {
            val exportDir = getExportDirectory()
            val finalName = if (fileName.endsWith(".pdf", ignoreCase = true)) fileName else "$fileName.pdf"
            val file = File(exportDir, finalName)

            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 portrait: 595 x 842 pt
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#1B5E20")
                textSize = 20f
                isFakeBoldText = true
            }

            val headerPaint = Paint().apply {
                color = Color.parseColor("#333333")
                textSize = 11f
                isFakeBoldText = true
            }

            val textPaint = Paint().apply {
                color = Color.parseColor("#444444")
                textSize = 10f
            }

            val linePaint = Paint().apply {
                color = Color.parseColor("#CCCCCC")
                strokeWidth = 1f
            }

            var y = 50f

            // Title
            canvas.drawText(title, 40f, y, titlePaint)
            y += 24f

            // Generated date
            canvas.drawText("Generated on: ${dateFormat.format(Date())}", 40f, y, textPaint)
            y += 30f

            // Summary box
            val totalIncome = transactions.filter { it.type.equals("income", ignoreCase = true) }.sumOf { it.amount }
            val totalExpense = transactions.filter { it.type.equals("expense", ignoreCase = true) }.sumOf { it.amount }
            val netBalance = totalIncome - totalExpense

            val summaryPaint = Paint().apply {
                color = Color.parseColor("#F5F5F5")
            }
            canvas.drawRect(40f, y, 555f, y + 50f, summaryPaint)

            canvas.drawText("Income: ${numberFormat.format(totalIncome)}", 50f, y + 28f, headerPaint)
            canvas.drawText("Expense: ${numberFormat.format(totalExpense)}", 220f, y + 28f, headerPaint)
            canvas.drawText("Net: ${numberFormat.format(netBalance)}", 400f, y + 28f, headerPaint)
            y += 70f

            // Table Header
            canvas.drawText("Date", 40f, y, headerPaint)
            canvas.drawText("Category", 125f, y, headerPaint)
            canvas.drawText("Description", 240f, y, headerPaint)
            canvas.drawText("Type", 415f, y, headerPaint)
            canvas.drawText("Amount", 480f, y, headerPaint)
            y += 10f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 20f

            var pageNumber = 1

            for (tx in transactions) {
                if (y > 780f) {
                    pdfDocument.finishPage(page)
                    pageNumber++
                    val newPageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                    page = pdfDocument.startPage(newPageInfo)
                    canvas = page.canvas
                    y = 50f

                    // Table Header on new page
                    canvas.drawText("Date", 40f, y, headerPaint)
                    canvas.drawText("Category", 125f, y, headerPaint)
                    canvas.drawText("Description", 240f, y, headerPaint)
                    canvas.drawText("Type", 415f, y, headerPaint)
                    canvas.drawText("Amount", 480f, y, headerPaint)
                    y += 10f
                    canvas.drawLine(40f, y, 555f, y, linePaint)
                    y += 20f
                }

                val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(tx.date))
                val cleanDesc = tx.description.replace("\n", " ")
                val cleanCat = tx.category.replace("\n", " ")
                val truncatedDesc = if (cleanDesc.length > 24) cleanDesc.take(22) + ".." else cleanDesc
                val truncatedCat = if (cleanCat.length > 15) cleanCat.take(13) + ".." else cleanCat
                val typeLabel = tx.type.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                }

                canvas.drawText(dateStr, 40f, y, textPaint)
                canvas.drawText(truncatedCat, 125f, y, textPaint)
                canvas.drawText(truncatedDesc, 240f, y, textPaint)
                canvas.drawText(typeLabel, 415f, y, textPaint)

                val amountPaint = Paint(textPaint).apply {
                    color = if (tx.type.equals("income", ignoreCase = true)) Color.parseColor("#2E7D32") else Color.parseColor("#C62828")
                }
                canvas.drawText(numberFormat.format(tx.amount), 480f, y, amountPaint)

                y += 22f
            }

            pdfDocument.finishPage(page)

            FileOutputStream(file).use { out ->
                pdfDocument.writeTo(out)
            }

            copyToPublicDownloads(file, finalName, "application/pdf")
            Result.success(file)
        } catch (e: Exception) {
            Log.e(TAG, "PDF export failed", e)
            Result.failure(e)
        } finally {
            pdfDocument.close()
        }
    }
}

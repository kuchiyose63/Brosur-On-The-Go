package com.mastiwul.brosursales.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Base64
import com.mastiwul.brosursales.R
import com.mastiwul.brosursales.excel.ExcelBrochureManager
import com.mastiwul.brosursales.model.ProductItem
import com.mastiwul.brosursales.model.SalesProfile
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DualPdfExportResult(
    val frontFileName: String,
    val backFileName: String,
    val frontDisplayPath: String,
    val backDisplayPath: String
)

data class ExportHistoryEntry(
    val timestamp: String,
    val salesName: String,
    val fileType: String,
    val frontName: String,
    val frontPath: String,
    val backName: String,
    val backPath: String
)

class BrochureExporter(
    private val context: Context,
    private val excelManager: ExcelBrochureManager = ExcelBrochureManager(context)
) {

    private val historyFile = File(context.filesDir, "export_history_v1.json")
    private val pdfCropper = PdfWhiteMarginCropper(context)

    fun getDownloadsDir(): File {
        return File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "BrosurOnTheGo"
        )
    }

    fun renderPdfPairBytes(products: List<ProductItem>, profile: SalesProfile): Pair<ByteArray, ByteArray> {
        val endpointUrl = context.getString(R.string.gdrive_renderer_url).trim()
        val token = context.getString(R.string.gdrive_renderer_token).trim()

        require(endpointUrl.startsWith("https://") && !endpointUrl.contains("GANTI_DENGAN")) {
            "URL Google Drive / Apps Script belum diisi di strings.xml"
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val safeName = profile.salesName.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val tempXlsx = File(context.cacheDir, "render_temp_${stamp}.xlsx")
        val rawAssetName = excelManager.findRawExcelAssetName()

        excelManager.exportUpdatedExcelFromRaw(rawAssetName, tempXlsx, profile, products)
        val base64Xlsx = Base64.encodeToString(tempXlsx.readBytes(), Base64.NO_WRAP)
        tempXlsx.delete()

        val payload = JSONObject().apply {
            put("token", token)
            put("xlsxBase64", base64Xlsx)
            put("salesName", safeName)
            put("salesPhone", profile.salesPhone)
            put("filePrefix", "BROSUR_BEPS")
            put("frontPaperSize", "A4")
            put("backPaperSize", "A3")
        }.toString()

        val responseJson = postJson(endpointUrl, payload)
        val json = JSONObject(responseJson)
        if (!json.optBoolean("ok", false)) {
            throw IllegalStateException(json.optString("error", "Gagal render di Google Drive"))
        }

        val rawFrontBytes = Base64.decode(json.getString("frontPdfBase64"), Base64.DEFAULT)
        val rawBackBytes = Base64.decode(json.getString("backPdfBase64"), Base64.DEFAULT)

        val frontBytes = pdfCropper.cropWhiteMargins(rawFrontBytes, marginPts = 10f)
        val backBytes = pdfCropper.cropWhiteMargins(rawBackBytes, marginPts = 10f)
        return frontBytes to backBytes
    }

    fun renderPdfBytesToBitmaps(pdfBytes: ByteArray, maxWidthPx: Int = 1080): List<Bitmap> {
        val tempPdf = File(context.cacheDir, "preview_${System.nanoTime()}.pdf")
        tempPdf.writeBytes(pdfBytes)
        val outBitmaps = mutableListOf<Bitmap>()
        try {
            ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = (maxWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1.0f, 4.0f)
                            val w = (page.width * scale).toInt().coerceAtLeast(1)
                            val h = (page.height * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                                eraseColor(Color.WHITE)
                            }
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            outBitmaps.add(bmp)
                        }
                    }
                }
            }
        } finally {
            tempPdf.delete()
        }
        return outBitmaps
    }

    fun savePreviewJpgPair(
        frontPdfBytes: ByteArray,
        backPdfBytes: ByteArray,
        profile: SalesProfile
    ): Pair<String, String> {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val safeName = profile.salesName.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val frontName = "1_DEPAN_MODEL1_${safeName}_${stamp}.jpg"
        val backName = "2_BELAKANG_DATA_${safeName}_${stamp}.jpg"

        val frontBmp = renderPdfBytesToBitmaps(frontPdfBytes, maxWidthPx = 2200).firstOrNull()
            ?: throw IllegalStateException("Gagal merender gambar halaman depan")
        val backBmp = renderPdfBytesToBitmaps(backPdfBytes, maxWidthPx = 2400).firstOrNull()
            ?: throw IllegalStateException("Gagal merender gambar halaman belakang")

        try {
            val frontDisplay = saveSingleFileToDownloads(frontName, "image/jpeg", bitmapToJpgBytes(frontBmp))
            val backDisplay = saveSingleFileToDownloads(backName, "image/jpeg", bitmapToJpgBytes(backBmp))

            appendHistory(
                ExportHistoryEntry(
                    timestamp = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date()),
                    salesName = profile.salesName,
                    fileType = "JPG",
                    frontName = frontName,
                    frontPath = frontDisplay,
                    backName = backName,
                    backPath = backDisplay
                )
            )
        } finally {
            if (!frontBmp.isRecycled) frontBmp.recycle()
            if (!backBmp.isRecycled) backBmp.recycle()
        }

        return frontName to backName
    }

    private fun bitmapToJpgBytes(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, baos)
        return baos.toByteArray()
    }

    fun exportSeparatePdfViaDrive(products: List<ProductItem>, profile: SalesProfile): DualPdfExportResult {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val safeName = profile.salesName.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val frontName = "1_DEPAN_MODEL1_${safeName}_${stamp}.pdf"
        val backName = "2_BELAKANG_DATA_${safeName}_${stamp}.pdf"

        val (frontBytes, backBytes) = renderPdfPairBytes(products, profile)

        val frontDisplay = saveSingleFileToDownloads(frontName, "application/pdf", frontBytes)
        val backDisplay = saveSingleFileToDownloads(backName, "application/pdf", backBytes)

        appendHistory(
            ExportHistoryEntry(
                timestamp = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date()),
                salesName = profile.salesName,
                fileType = "PDF",
                frontName = frontName,
                frontPath = frontDisplay,
                backName = backName,
                backPath = backDisplay
            )
        )

        return DualPdfExportResult(
            frontFileName = frontName,
            backFileName = backName,
            frontDisplayPath = frontDisplay,
            backDisplayPath = backDisplay
        )
    }

    private fun saveSingleFileToDownloads(
        displayName: String,
        mimeType: String,
        bytes: ByteArray
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/BrosurOnTheGo")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat file di Download/BrosurOnTheGo")

            resolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } else {
            val dir = getDownloadsDir().apply { if (!exists()) mkdirs() }
            File(dir, displayName).writeBytes(bytes)
        }
        return "Download/BrosurOnTheGo/$displayName"
    }

    fun loadHistory(): List<ExportHistoryEntry> {
        if (!historyFile.exists() || historyFile.length() == 0L) return emptyList()
        return try {
            val arr = JSONArray(historyFile.readText())
            val out = ArrayList<ExportHistoryEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    ExportHistoryEntry(
                        timestamp = o.optString("timestamp", ""),
                        salesName = o.optString("salesName", ""),
                        fileType = o.optString("fileType", "PDF"),
                        frontName = o.optString("frontName", ""),
                        frontPath = o.optString("frontPath", ""),
                        backName = o.optString("backName", ""),
                        backPath = o.optString("backPath", "")
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun appendHistory(entry: ExportHistoryEntry) {
        try {
            val current = loadHistory().toMutableList()
            current.add(0, entry)
            val trimmed = current.take(30)
            val arr = JSONArray()
            for (item in trimmed) {
                arr.put(
                    JSONObject().apply {
                        put("timestamp", item.timestamp)
                        put("salesName", item.salesName)
                        put("fileType", item.fileType)
                        put("frontName", item.frontName)
                        put("frontPath", item.frontPath)
                        put("backName", item.backName)
                        put("backPath", item.backPath)
                    }
                )
            }
            historyFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun postJson(targetUrl: String, jsonBody: String): String {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(targetUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 30000
                readTimeout = 60000
                doOutput = true
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }
}

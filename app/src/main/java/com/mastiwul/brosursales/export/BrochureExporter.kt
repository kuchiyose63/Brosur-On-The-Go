package com.mastiwul.brosursales.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.mastiwul.brosursales.model.ProductItem
import com.mastiwul.brosursales.model.SalesProfile
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BrochureExporter(private val context: Context) {

    private val idrFormat = NumberFormat.getNumberInstance(Locale("id", "ID"))
    private val dateFormatter = SimpleDateFormat("dd-MMM-yyyy", Locale("id", "ID"))

    // Resolusi A4 Landscape 300 DPI untuk cetak HD 1 lembar penuh (3508 x 2480 px)
    private val a4LandscapeWidthPx = 3508
    private val a4LandscapeHeightPx = 2480

    // Ukuran halaman A4 Landscape dalam PDF points (11.69 x 8.27 inch @ 72 dpi)
    private val a4PdfWidthPt = 842
    private val a4PdfHeightPt = 595

    /**
     * Menghasilkan file JPG HD (A4 300 DPI, 1 lembar penuh) dengan data harga/keterangan
     * terkunci per kode, identitas sales, dan watermark kroscek Brosur On The Go.
     */
    fun exportToJpgA4Hd(
        profile: SalesProfile,
        products: List<ProductItem>,
        outputFile: File
    ): File {
        val bitmap = Bitmap.createBitmap(
            a4LandscapeWidthPx,
            a4LandscapeHeightPx,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        drawOnePageBrochure(canvas, a4LandscapeWidthPx.toFloat(), a4LandscapeHeightPx.toFloat(), profile, products, scaleFactor = 3.5f)

        FileOutputStream(outputFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 98, out)
            out.flush()
        }
        bitmap.recycle()
        return outputFile
    }

    /**
     * Menghasilkan file PDF ukuran A4 (1 halaman penuh) siap cetak.
     */
    fun exportToPdfA4(
        profile: SalesProfile,
        products: List<ProductItem>,
        outputFile: File
    ): File {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(a4PdfWidthPt, a4PdfHeightPt, 1).create()
        val page = pdfDocument.startPage(pageInfo)

        drawOnePageBrochure(
            canvas = page.canvas,
            width = a4PdfWidthPt.toFloat(),
            height = a4PdfHeightPt.toFloat(),
            profile = profile,
            products = products,
            scaleFactor = 0.84f
        )

        pdfDocument.finishPage(page)
        FileOutputStream(outputFile).use { out ->
            pdfDocument.writeTo(out)
            out.flush()
        }
        pdfDocument.close()
        return outputFile
    }

    /**
     * Menggambar seluruh brosur menjadi 1 lembar penuh (kiri: ringkasan & pulsa/saldo/CS/sales;
     * kanan: daftar paket data & harga terbaru per kode) + watermark kroscek halus.
     */
    private fun drawOnePageBrochure(
        canvas: Canvas,
        width: Float,
        height: Float,
        profile: SalesProfile,
        products: List<ProductItem>,
        scaleFactor: Float
    ) {
        val bgPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        val margin = 24f * scaleFactor
        val contentWidth = width - (margin * 2)
        val contentHeight = height - (margin * 2)
        val gap = 16f * scaleFactor
        val leftWidth = contentWidth * 0.42f
        val rightWidth = contentWidth - leftWidth - gap

        // Header Utama Brosur
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A5F")
            style = Paint.Style.FILL
        }
        val headerHeight = 34f * scaleFactor
        canvas.drawRect(margin, margin, width - margin, margin + headerHeight, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f * scaleFactor
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "BEPS RELOAD — BROSUR HARGA PROMO (1 LEMBAR A4)",
            margin + (10f * scaleFactor),
            margin + (22f * scaleFactor),
            titlePaint
        )

        val salesContactPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE047")
            textSize = 10.5f * scaleFactor
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "Sales: ${profile.salesName} | Telp/WA: ${profile.salesPhone}",
            width - margin - (10f * scaleFactor),
            margin + (22f * scaleFactor),
            salesContactPaint
        )

        val bodyTop = margin + headerHeight + (10f * scaleFactor)
        val footerHeight = 16f * scaleFactor
        val bodyBottom = height - margin - footerHeight

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f * scaleFactor
        }
        val catHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.FILL
        }
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 7.4f * scaleFactor
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val descPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 7.2f * scaleFactor
        }
        val pricePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A5F")
            textSize = 7.6f * scaleFactor
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val catTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A5F")
            textSize = 8f * scaleFactor
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Panel Kiri: Produk MODEL1 (Pulsa, E-Wallet, Tagihan, Telp)
        val leftItems = products.filter { it.sheetTarget == "MODEL1" }
        canvas.drawRect(margin, bodyTop, margin + leftWidth, bodyBottom, borderPaint)
        drawProductColumns(
            canvas = canvas,
            left = margin + (4f * scaleFactor),
            top = bodyTop + (4f * scaleFactor),
            colWidth = leftWidth - (8f * scaleFactor),
            maxHeight = bodyBottom - bodyTop - (8f * scaleFactor),
            items = leftItems,
            showDesc = false,
            scaleFactor = scaleFactor,
            catHeaderPaint = catHeaderPaint,
            catTextPaint = catTextPaint,
            codePaint = codePaint,
            descPaint = descPaint,
            pricePaint = pricePaint
        )

        // Panel Kanan: Produk DATA(ini yg update) (Paket Data & Keterangan)
        val rightLeft = margin + leftWidth + gap
        val rightItems = products.filter { it.sheetTarget != "MODEL1" }
        canvas.drawRect(rightLeft, bodyTop, rightLeft + rightWidth, bodyBottom, borderPaint)
        drawProductColumns(
            canvas = canvas,
            left = rightLeft + (4f * scaleFactor),
            top = bodyTop + (4f * scaleFactor),
            colWidth = rightWidth - (8f * scaleFactor),
            maxHeight = bodyBottom - bodyTop - (8f * scaleFactor),
            items = rightItems,
            showDesc = true,
            scaleFactor = scaleFactor,
            catHeaderPaint = catHeaderPaint,
            catTextPaint = catTextPaint,
            codePaint = codePaint,
            descPaint = descPaint,
            pricePaint = pricePaint
        )

        // Watermark kroscek halus di bagian bawah (tidak mengganggu tampilan brosur)
        if (profile.showWatermark) {
            val wmText = profile.buildWatermarkText(dateFormatter.format(Date()))
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(135, 100, 116, 139) // Abu-abu halus semi-transparan
                textSize = 7.2f * scaleFactor
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(wmText, width - margin, height - (6f * scaleFactor), wmPaint)
        }
    }

    private fun drawProductColumns(
        canvas: Canvas,
        left: Float,
        top: Float,
        colWidth: Float,
        maxHeight: Float,
        items: List<ProductItem>,
        showDesc: Boolean,
        scaleFactor: Float,
        catHeaderPaint: Paint,
        catTextPaint: Paint,
        codePaint: Paint,
        descPaint: Paint,
        pricePaint: Paint
    ) {
        val rowH = 10.5f * scaleFactor
        val subColGap = 8f * scaleFactor
        val subColW = (colWidth - subColGap) / 2f

        var currSubCol = 0
        var y = top

        val grouped = items.groupBy { it.operator }
        for ((operator, groupItems) in grouped) {
            if (y + rowH * 2 > top + maxHeight) {
                if (currSubCol == 0) {
                    currSubCol = 1
                    y = top
                } else {
                    break
                }
            }

            val xStart = left + currSubCol * (subColW + subColGap)
            canvas.drawRect(xStart, y, xStart + subColW, y + rowH, catHeaderPaint)
            canvas.drawText(
                operator.take(28),
                xStart + (4f * scaleFactor),
                y + (7.5f * scaleFactor),
                catTextPaint
            )
            y += rowH

            for (item in groupItems) {
                if (y + rowH > top + maxHeight) {
                    if (currSubCol == 0) {
                        currSubCol = 1
                        y = top
                        val nextX = left + currSubCol * (subColW + subColGap)
                        canvas.drawRect(nextX, y, nextX + subColW, y + rowH, catHeaderPaint)
                        canvas.drawText(
                            "${operator.take(22)} (lanj.)",
                            nextX + (4f * scaleFactor),
                            y + (7.5f * scaleFactor),
                            catTextPaint
                        )
                        y += rowH
                    } else {
                        return
                    }
                }

                val curX = left + currSubCol * (subColW + subColGap)
                val baselineY = y + (7.5f * scaleFactor)

                // Kode produk terkunci
                canvas.drawText(item.code, curX + (3f * scaleFactor), baselineY, codePaint)

                // Keterangan singkat (jika diaktifkan untuk panel paket data)
                if (showDesc && item.description.isNotBlank()) {
                    val maxDescChars = 24
                    val shortDesc = if (item.description.length > maxDescChars) {
                        item.description.take(maxDescChars) + "…"
                    } else {
                        item.description
                    }
                    canvas.drawText(shortDesc, curX + (48f * scaleFactor), baselineY, descPaint)
                }

                // Harga jual aktif
                val priceText = idrFormat.format(item.price)
                canvas.drawText(priceText, curX + subColW - (3f * scaleFactor), baselineY, pricePaint)

                y += rowH
            }
        }
    }
}

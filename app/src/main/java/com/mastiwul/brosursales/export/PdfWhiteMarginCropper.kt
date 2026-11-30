package com.mastiwul.brosursales.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.File

class PdfWhiteMarginCropper(private val context: Context) {

    fun cropWhiteMargins(rawPdfBytes: ByteArray, marginPts: Float = 12f): ByteArray {
        val tempIn = File(context.cacheDir, "raw_crop_${System.nanoTime()}.pdf")
        tempIn.writeBytes(rawPdfBytes)

        val outDoc = PdfDocument()
        try {
            ParcelFileDescriptor.open(tempIn, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val pageW = page.width
                            val pageH = page.height

                            val probeScale = 1.5f
                            val bmpW = (pageW * probeScale).toInt().coerceAtLeast(1)
                            val bmpH = (pageH * probeScale).toInt().coerceAtLeast(1)
                            val probeBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
                                eraseColor(Color.WHITE)
                            }
                            page.render(probeBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val bounds = findContentBounds(probeBmp)
                            probeBmp.recycle()

                            if (bounds != null) {
                                val leftPt = (bounds.left / probeScale - marginPts).coerceAtLeast(0f)
                                val topPt = (bounds.top / probeScale - marginPts).coerceAtLeast(0f)
                                val rightPt = (bounds.right / probeScale + marginPts).coerceAtMost(pageW.toFloat())
                                val bottomPt = (bounds.bottom / probeScale + marginPts).coerceAtMost(pageH.toFloat())

                                val newW = (rightPt - leftPt).toInt().coerceAtLeast(100)
                                val newH = (bottomPt - topPt).toInt().coerceAtLeast(100)

                                val hiScale = 3.0f
                                val hiBmp = Bitmap.createBitmap(
                                    (newW * hiScale).toInt(),
                                    (newH * hiScale).toInt(),
                                    Bitmap.Config.ARGB_8888
                                ).apply {
                                    eraseColor(Color.WHITE)
                                }
                                val matrix = Matrix().apply {
                                    postTranslate(-leftPt, -topPt)
                                    postScale(hiScale, hiScale)
                                }
                                page.render(hiBmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                val pageInfo = PdfDocument.PageInfo.Builder(newW, newH, i + 1).create()
                                val outPage = outDoc.startPage(pageInfo)
                                outPage.canvas.drawBitmap(hiBmp, null, Rect(0, 0, newW, newH), null)
                                outDoc.finishPage(outPage)
                                hiBmp.recycle()
                            } else {
                                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create()
                                val outPage = outDoc.startPage(pageInfo)
                                outDoc.finishPage(outPage)
                            }
                        }
                    }
                }
            }

            val baos = ByteArrayOutputStream()
            outDoc.writeTo(baos)
            return baos.toByteArray()
        } finally {
            outDoc.close()
            tempIn.delete()
        }
    }

    private fun findContentBounds(bmp: Bitmap): Rect? {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val c = pixels[rowOffset + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                if (r < 248 || g < 248 || b < 248) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        return if (maxX >= minX && maxY >= minY) Rect(minX, minY, maxX, maxY) else null
    }
}

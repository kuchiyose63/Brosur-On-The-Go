package com.mastiwul.brosursales.excel

import android.content.Context
import android.net.Uri
import com.mastiwul.brosursales.model.ProductItem
import com.mastiwul.brosursales.model.SalesProfile
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class ExcelBrochureManager(private val context: Context) {

    private val formatter = DataFormatter()
    private val productCodeRegex = Regex("^[A-Z]{1,6}[0-9]{1,5}[A-Z0-9]{0,4}$")
    private val cacheFile = File(context.filesDir, "products_cache_v3.json")
    private val profilePrefs = context.getSharedPreferences("brosur_sales_profile", Context.MODE_PRIVATE)

    companion object {
        const val WA_CENTER_DASH = "0857-1719-2021"
        const val WA_CENTER_PLAIN = "085717192021"
        const val WA_CENTER_SPACED = "085 7171 92021"
        const val CS_NUMBER_DASH = "0858-1314-1516"
        const val CS_NUMBER_PLAIN = "085813141516"
        const val APP_SOURCE_TAG = "[APP]"

        private const val LOCK_WA_DASH = "__LOCK_WA_DASH__"
        private const val LOCK_WA_PLAIN = "__LOCK_WA_PLAIN__"
        private const val LOCK_WA_SPACED = "__LOCK_WA_SPACED__"
        private const val LOCK_CS_DASH = "__LOCK_CS_DASH__"
        private const val LOCK_CS_PLAIN = "__LOCK_CS_PLAIN__"
    }

    fun loadSalesProfile(): SalesProfile {
        return SalesProfile(
            salesName = profilePrefs.getString("salesName", "RAMLI") ?: "RAMLI",
            salesPhone = profilePrefs.getString("salesPhone", "0889-9422-5695") ?: "0889-9422-5695",
            globalMarkup = profilePrefs.getLong("globalMarkup", 0L),
            showWatermark = profilePrefs.getBoolean("showWatermark", true)
        )
    }

    fun saveSalesProfile(profile: SalesProfile) {
        profilePrefs.edit()
            .putString("salesName", profile.salesName)
            .putString("salesPhone", profile.salesPhone)
            .putLong("globalMarkup", profile.globalMarkup)
            .putBoolean("showWatermark", profile.showWatermark)
            .apply()
    }

    fun findRawExcelAssetName(): String {
        val assetsList = context.assets.list("")?.toList().orEmpty()
        return assetsList.firstOrNull { it.endsWith(".xlsx", ignoreCase = true) }
            ?: "PAS_BROSUR_ NEW PROMO - copy app-1.xlsx"
    }

    fun ensureLocalMasterFile(assetFileName: String): File {
        val localFile = File(context.filesDir, assetFileName)
        if (!localFile.exists() || localFile.length() == 0L) {
            context.assets.open(assetFileName).use { input ->
                FileOutputStream(localFile).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            }
        }
        return localFile
    }

    fun loadProductsFast(assetFileName: String = findRawExcelAssetName()): List<ProductItem> {
        val cached = readFromCache()
        if (cached.isNotEmpty()) return cached

        val masterFile = ensureLocalMasterFile(assetFileName)
        val parsed = loadLockedProductsFromRawFile(masterFile)
        saveProductsCache(parsed)
        return parsed
    }

    fun resetFromRawAsset(assetFileName: String = findRawExcelAssetName()): List<ProductItem> {
        if (cacheFile.exists()) cacheFile.delete()
        val localFile = File(context.filesDir, assetFileName)
        if (localFile.exists()) localFile.delete()
        return loadProductsFast(assetFileName)
    }

    fun saveProductsCache(products: List<ProductItem>) {
        try {
            val arr = JSONArray()
            for (item in products) {
                val obj = JSONObject().apply {
                    put("code", item.code)
                    put("sheetTarget", item.sheetTarget)
                    put("category", item.category)
                    put("operator", item.operator)
                    put("defaultPrice", item.defaultPrice)
                    put("price", item.price)
                    put("description", item.description)
                    put("isDescriptionEditable", item.isDescriptionEditable)
                }
                arr.put(obj)
            }
            cacheFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun readFromCache(): List<ProductItem> {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return emptyList()
        return try {
            val arr = JSONArray(cacheFile.readText())
            val list = ArrayList<ProductItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ProductItem(
                        code = obj.getString("code"),
                        sheetTarget = obj.getString("sheetTarget"),
                        category = obj.getString("category"),
                        operator = obj.getString("operator"),
                        defaultPrice = obj.getLong("defaultPrice"),
                        price = obj.getLong("price"),
                        description = obj.optString("description", ""),
                        isDescriptionEditable = obj.optBoolean("isDescriptionEditable", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadLockedProductsFromRawFile(excelFile: File): List<ProductItem> {
        val result = mutableListOf<ProductItem>()
        val seenCodes = mutableSetOf<String>()

        FileInputStream(excelFile).use { fis ->
            val workbook = XSSFWorkbook(fis)
            for (sIndex in 0 until workbook.numberOfSheets) {
                val sheet = workbook.getSheetAt(sIndex)
                val sheetName = sheet.sheetName.trim()
                val isDataSheet = !sheetName.equals("MODEL1", ignoreCase = true)

                for (rIndex in 0..sheet.lastRowNum) {
                    val row = sheet.getRow(rIndex) ?: continue
                    for (cIndex in 0 until row.lastCellNum) {
                        val cell = row.getCell(cIndex) ?: continue
                        val rawCode = getCellString(cell).trim().uppercase()
                        if (!productCodeRegex.matches(rawCode)) continue
                        if (seenCodes.contains(rawCode)) continue

                        val detectedPrice = findPriceNearCell(row, cIndex) ?: continue
                        val detectedDesc = findDescriptionNearCell(row, cIndex)
                        val (operatorGroup, subHeading) = classifyProduct(rawCode, isDataSheet)

                        seenCodes.add(rawCode)
                        result.add(
                            ProductItem(
                                code = rawCode,
                                sheetTarget = if (isDataSheet) "DATA(ini yg update)" else "MODEL1",
                                category = subHeading,
                                operator = operatorGroup,
                                defaultPrice = detectedPrice,
                                price = detectedPrice,
                                description = detectedDesc,
                                isDescriptionEditable = isDataSheet
                            )
                        )
                    }
                }
            }
            workbook.close()
        }

        return result
    }

    private fun classifyProduct(code: String, isDataSheet: Boolean): Pair<String, String> {
        if (!isDataSheet) {
            return when {
                code.startsWith("SP") && !code.startsWith("SOP") -> "PULSA PROMO" to "PULSA PROMO - TSEL"
                code.startsWith("IPR") -> "PULSA PROMO" to "PULSA PROMO - ISAT"
                code.startsWith("XPR") -> "PULSA PROMO" to "PULSA PROMO - XL"
                code.startsWith("TPR") -> "PULSA PROMO" to "PULSA PROMO - TRI"
                code.startsWith("XPLN") -> "PULSA PROMO" to "PULSA PROMO - PLN"
                code.startsWith("GRD") -> "SALDO GRAB DRIVER" to "SALDO GRAB DRIVER"
                code.startsWith("MAXC") -> "SALDO MAXIM CUSTOMER" to "SALDO MAXIM CUSTOMER"
                code.startsWith("MAXD") -> "SALDO MAXIM DRIVER" to "SALDO MAXIM DRIVER"
                code.startsWith("TPN") -> "PAKET TELP TELKOMSEL" to "PAKET TELP TELKOMSEL"
                code.startsWith("GD") -> "SALDO GOJEK DRIVER" to "SALDO GOJEK DRIVER"
                code.startsWith("GJ") -> "SALDO GOPAY CUSTOMER" to "SALDO GOPAY CUSTOMER"
                code.startsWith("GB") -> "SALDO OVO" to "SALDO OVO"
                code.startsWith("PLN") -> "PULSA REGULER PLN" to "TOKEN PLN"
                code.startsWith("IT") -> "PAKET TELP INDOSAT" to "PAKET TELP INDOSAT"
                code.startsWith("SOP") -> "SALDO SHOPEEPAY" to "SALDO SHOPEEPAY"
                code.startsWith("DANA") -> "SALDO DANA" to "SALDO DANA"
                code.startsWith("FR") -> "PULSA REGULER SMARTFREN" to "PULSA REGULER SMARTFREN"
                code.startsWith("XT") -> "PAKET TELP XL" to "PAKET TELP XL"
                code.startsWith("T") -> "PULSA REGULER TSEL PROMO" to "PULSA REGULER TSEL PROMO"
                code.startsWith("S") -> "PULSA REGULER TSEL" to "PULSA REGULER TSEL"
                code.startsWith("X") -> "PULSA REGULER XL/AXIS" to "PULSA REGULER XL / AXIS"
                code.startsWith("I") -> "PULSA REGULER INDOSAT" to "PULSA REGULER INDOSAT"
                else -> "PULSA & PPOB" to "BEPS RELOAD LAINNYA"
            }
        } else {
            return when {
                code.startsWith("ID") -> "INDOSAT OOREDOO" to "INDOSAT FREEDOM UNLIMITED"
                code.startsWith("IH") -> "INDOSAT OOREDOO" to "INDOSAT FREEDOM HARIAN AREA JABO"
                code.startsWith("IFN") -> "INDOSAT OOREDOO" to "INDOSAT FREEDOM INTERNET"
                code.startsWith("IG") -> "INDOSAT OOREDOO" to "INDOSAT DATA 5G *NEW!!"

                code.startsWith("XCV") || code.startsWith("XC") -> "XL DATA" to "XL BULANAN (XTRA COMBO)"
                code.startsWith("XF") && (code.endsWith("H") || code.contains("G1H") || code.contains("G2H") || code.contains("G3H") || code.contains("G5H") || code.contains("G10H") || code.contains("G14H")) ->
                    "XL DATA" to "XL FLEX MINI"
                code.startsWith("XF") -> "XL DATA" to "XL FLEX MAX"

                code.startsWith("AM") -> "AXIS DATA" to "AXIS DATA AIGO MINI"
                code.startsWith("AB") -> "AXIS DATA" to "AXIS DATA BULANAN *NEW!!"

                code.startsWith("VFT") -> "TELKOMSEL" to "PAKET DATA JABO TELKOMSEL"
                code.startsWith("SDJ") -> "TELKOMSEL" to "TELKOMSEL BULANAN JABO"
                code.startsWith("TM") -> "TELKOMSEL" to "TELKOMSEL MINGGUAN JABO"
                code.startsWith("THJ") -> "TELKOMSEL" to "TELKOMSEL HARIAN JABO"
                code.startsWith("TFN") -> "TELKOMSEL" to "TELKOMSEL FLASH NASIONAL"
                code.startsWith("BY") -> "TELKOMSEL" to "PAKET DATA BY.U *NEW!!"

                code.startsWith("TA") -> "TRI DATA" to "TRI BULANAN (AON)"
                code.startsWith("VH") -> "TRI DATA" to "TRI DATA HARIAN *NEW!!"
                code.startsWith("TY") -> "TRI DATA" to "TRI BULANAN (HAPPY)"
                code.startsWith("TG") -> "TRI DATA" to "TRI HAPPY 5G *NEW!!"

                code.startsWith("SVM") || code.startsWith("SH") -> "SMARTFREN" to "SMART DATA HARIAN"
                code.startsWith("SVN") -> "SMARTFREN" to "SMART DATA NONSTOP"
                code.startsWith("SVU") -> "SMARTFREN" to "SMART DATA UNLIMITED"
                else -> "PAKET DATA" to "PAKET DATA LAINNYA"
            }
        }
    }

    fun importPricesByCode(uri: Uri, currentProducts: List<ProductItem>): List<ProductItem> {
        val importedPrices = mutableMapOf<String, Long>()
        val importedDescs = mutableMapOf<String, String>()

        context.contentResolver.openInputStream(uri)?.use { input ->
            val workbook = XSSFWorkbook(input)
            for (sIndex in 0 until workbook.numberOfSheets) {
                val sheet = workbook.getSheetAt(sIndex)
                for (rIndex in 0..sheet.lastRowNum) {
                    val row = sheet.getRow(rIndex) ?: continue
                    for (cIndex in 0 until row.lastCellNum) {
                        val cell = row.getCell(cIndex) ?: continue
                        val code = getCellString(cell).trim().uppercase()
                        if (!productCodeRegex.matches(code)) continue

                        val price = findPriceNearCell(row, cIndex)
                        if (price != null && price > 0L) {
                            importedPrices[code] = price
                        }
                        val desc = findDescriptionNearCell(row, cIndex)
                        if (desc.isNotBlank()) {
                            importedDescs[code] = desc
                        }
                    }
                }
            }
            workbook.close()
        }

        val updated = currentProducts.map { item ->
            val newPrice = importedPrices[item.code] ?: item.price
            val newDesc = if (item.isDescriptionEditable) {
                importedDescs[item.code] ?: item.description
            } else {
                item.description
            }
            item.copy(price = newPrice, description = newDesc)
        }
        saveProductsCache(updated)
        return updated
    }

    fun exportUpdatedExcelFromRaw(
        rawAssetName: String,
        outputFile: File,
        profile: SalesProfile,
        products: List<ProductItem>
    ): File {
        val productMap = products.associateBy { it.code.uppercase() }

        context.assets.open(rawAssetName).use { input ->
            val workbook = XSSFWorkbook(input)

            for (sIndex in 0 until workbook.numberOfSheets) {
                val sheet = workbook.getSheetAt(sIndex)
                sheet.fitToPage = true
                sheet.printSetup.fitWidth = 1
                sheet.printSetup.fitHeight = 0

                if (profile.showWatermark) {
                    sheet.footer.right = APP_SOURCE_TAG
                }

                for (rIndex in 0..sheet.lastRowNum) {
                    val row = sheet.getRow(rIndex) ?: continue
                    for (cIndex in 0 until row.lastCellNum) {
                        val cell = row.getCell(cIndex) ?: continue
                        val text = getCellString(cell).trim()
                        val upper = text.uppercase()

                        if (text.isNotEmpty()) {
                            var updatedText = text
                                .replace(WA_CENTER_DASH, LOCK_WA_DASH)
                                .replace(WA_CENTER_PLAIN, LOCK_WA_PLAIN)
                                .replace(WA_CENTER_SPACED, LOCK_WA_SPACED)
                                .replace(CS_NUMBER_DASH, LOCK_CS_DASH)
                                .replace(CS_NUMBER_PLAIN, LOCK_CS_PLAIN)

                            if (upper.contains("RAMLI") || upper.contains("YONO")) {
                                updatedText = updatedText
                                    .replace("RAMLI", profile.salesName, ignoreCase = true)
                                    .replace("YONO", profile.salesName, ignoreCase = true)
                            }

                            val salesPhones = listOf("0889-9422-5695", "0838-0643-3501")
                            for (oldPhone in salesPhones) {
                                if (updatedText.contains(oldPhone)) {
                                    updatedText = updatedText.replace(oldPhone, profile.salesPhone)
                                }
                            }

                            updatedText = updatedText
                                .replace(LOCK_WA_DASH, WA_CENTER_DASH)
                                .replace(LOCK_WA_PLAIN, WA_CENTER_DASH)
                                .replace(LOCK_WA_SPACED, WA_CENTER_DASH)
                                .replace(LOCK_CS_DASH, CS_NUMBER_DASH)
                                .replace(LOCK_CS_PLAIN, CS_NUMBER_DASH)

                            if (updatedText != text) {
                                cell.setCellValue(updatedText)
                            }
                        }

                        val matchedProduct = productMap[upper] ?: continue
                        updatePriceCellNearCode(row, cIndex, matchedProduct.price)
                        if (matchedProduct.isDescriptionEditable && matchedProduct.description.isNotBlank()) {
                            updateDescCellNearCode(row, cIndex, matchedProduct.description)
                        }
                    }
                }
            }

            FileOutputStream(outputFile).use { out ->
                workbook.write(out)
                out.flush()
            }
            workbook.close()
        }

        return outputFile
    }

    private fun getCellString(cell: Cell): String {
        return try {
            when (cell.cellType) {
                CellType.FORMULA -> {
                    when (cell.cachedFormulaResultType) {
                        CellType.NUMERIC -> cell.numericCellValue.toLong().toString()
                        CellType.STRING -> cell.stringCellValue
                        else -> formatter.formatCellValue(cell)
                    }
                }
                else -> formatter.formatCellValue(cell)
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun findPriceNearCell(row: Row, codeColIndex: Int): Long? {
        for (offset in 1..4) {
            val targetCol = codeColIndex + offset
            if (targetCol >= row.lastCellNum) break
            val cell = row.getCell(targetCol) ?: continue
            val parsed = parseRupiahValue(cell)
            if (parsed != null && parsed >= 500L) return parsed
        }
        return null
    }

    private fun findDescriptionNearCell(row: Row, codeColIndex: Int): String {
        for (offset in 1..3) {
            val targetCol = codeColIndex + offset
            if (targetCol >= row.lastCellNum) break
            val cell = row.getCell(targetCol) ?: continue
            val text = getCellString(cell).trim()
            val numeric = parseRupiahValue(cell)
            if (text.isNotEmpty() && numeric == null && text.length >= 2) return text
        }
        return ""
    }

    private fun updatePriceCellNearCode(row: Row, codeColIndex: Int, newPrice: Long) {
        for (offset in 1..4) {
            val targetCol = codeColIndex + offset
            if (targetCol >= row.lastCellNum) break
            val cell = row.getCell(targetCol) ?: continue
            val existing = parseRupiahValue(cell)
            if (existing != null && existing >= 500L) {
                cell.setCellValue(newPrice.toDouble())
                return
            }
        }
    }

    private fun updateDescCellNearCode(row: Row, codeColIndex: Int, newDesc: String) {
        for (offset in 1..3) {
            val targetCol = codeColIndex + offset
            if (targetCol >= row.lastCellNum) break
            val cell = row.getCell(targetCol) ?: continue
            val text = getCellString(cell).trim()
            val numeric = parseRupiahValue(cell)
            if (text.isNotEmpty() && numeric == null) {
                cell.setCellValue(newDesc)
                return
            }
        }
    }

    private fun parseRupiahValue(cell: Cell): Long? {
        return try {
            when (cell.cellType) {
                CellType.NUMERIC -> cell.numericCellValue.toLong()
                CellType.FORMULA -> {
                    if (cell.cachedFormulaResultType == CellType.NUMERIC) {
                        cell.numericCellValue.toLong()
                    } else {
                        cleanDigitsToLong(getCellString(cell))
                    }
                }
                else -> cleanDigitsToLong(getCellString(cell))
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun cleanDigitsToLong(raw: String): Long? {
        val cleaned = raw.replace("Rp", "", ignoreCase = true)
            .replace(".", "")
            .replace(",", "")
            .trim()
        return if (cleaned.isNotEmpty() && cleaned.all { it.isDigit() }) {
            cleaned.toLongOrNull()
        } else {
            null
        }
    }
}

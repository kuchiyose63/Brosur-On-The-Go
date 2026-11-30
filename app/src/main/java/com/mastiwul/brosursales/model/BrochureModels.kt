package com.mastiwul.brosursales.model

data class ProductItem(
    val code: String,
    val sheetTarget: String,
    val category: String,
    val operator: String,
    val defaultPrice: Long,
    val price: Long,
    val description: String,
    val isDescriptionEditable: Boolean
)

data class SalesProfile(
    val salesName: String = "RAMLI",
    val salesPhone: String = "0889-9422-5695",
    val globalMarkup: Long = 0L,
    val showWatermark: Boolean = true
) {
    fun buildWatermarkText(dateStr: String): String {
        return "Brosur On The Go • Kroscek $salesName ($salesPhone) • $dateStr"
    }
}

package com.mastiwul.brosursales.model

data class ProductItem(
    val code: String,                    // Kunci unik (LOCKED): misal "ID1", "SP5", "GD20"
    val sheetTarget: String,             // "MODEL1" atau "DATA(ini yg update)"
    val category: String,                // Kategori / sub-bagian produk
    val operator: String,                // Nama operator / layanan
    val defaultPrice: Long,              // Harga acuan master awal
    val price: Long,                     // Harga jual aktif sales (bisa diedit)
    val description: String,             // Keterangan produk
    val isDescriptionEditable: Boolean   // true untuk paket data pada sheet DATA(ini yg update)
) {
    val priceDifference: Long
        get() = price - defaultPrice
}

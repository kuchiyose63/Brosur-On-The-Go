package com.mastiwul.brosursales.ui

import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.mastiwul.brosursales.databinding.ActivitySalesEditBinding
import com.mastiwul.brosursales.excel.ExcelBrochureManager
import com.mastiwul.brosursales.model.ProductItem
import com.mastiwul.brosursales.model.SalesProfile
import java.io.File

class SalesEditActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySalesEditBinding
    private lateinit var excelManager: ExcelBrochureManager
    private lateinit var adapter: ProductPriceAdapter

    private var allProducts: List<ProductItem> = emptyList()
    private var currentProfile = SalesProfile()

    private val importExcelLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri ?: return@registerForActivityResult
            try {
                allProducts = excelManager.importPricesByCode(uri, allProducts)
                applyFilter(binding.etSearchCode.text.toString())
                Toast.makeText(this, "Harga berhasil diimpor & dikunci by Kode!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Gagal impor Excel: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySalesEditBinding.inflate(layoutInflater)
        setContentView(binding.root)

        excelManager = ExcelBrochureManager(this)
        val localMaster = excelManager.ensureLocalMasterFile(
            assetFileName = "PAS_BROSUR_ NEW PROMO - copy app-1.xlsx"
        )
        allProducts = excelManager.loadLockedProductsFromRawFile(localMaster)

        binding.etSalesName.setText(currentProfile.salesName)
        binding.etSalesPhone.setText(currentProfile.salesPhone)
        binding.switchWatermark.isChecked = currentProfile.showWatermark

        adapter = ProductPriceAdapter(
            items = allProducts.toMutableList(),
            onPriceChanged = { code, newPrice ->
                allProducts = allProducts.map {
                    if (it.code == code) it.copy(price = newPrice) else it
                }
            },
            onDescChanged = { code, newDesc ->
                allProducts = allProducts.map {
                    if (it.code == code && it.isDescriptionEditable) it.copy(description = newDesc) else it
                }
            }
        )

        binding.rvProducts.layoutManager = LinearLayoutManager(this)
        binding.rvProducts.adapter = adapter

        binding.etSearchCode.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilter(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnImportExcel.setOnClickListener {
            importExcelLauncher.launch("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        }

        binding.btnSaveAll.setOnClickListener {
            currentProfile = currentProfile.copy(
                salesName = binding.etSalesName.text.toString().trim().ifEmpty { "RAMLI" },
                salesPhone = binding.etSalesPhone.text.toString().trim().ifEmpty { "0889-9422-5695" },
                showWatermark = binding.switchWatermark.isChecked
            )
            val outFile = File(filesDir, "brosur_sales_updated.xlsx")
            excelManager.exportUpdatedExcelFromRaw(
                rawAssetName = "PAS_BROSUR_ NEW PROMO - copy app-1.xlsx",
                outputFile = outFile,
                profile = currentProfile,
                products = allProducts
            )
            Toast.makeText(
                this,
                "Tersimpan untuk ${currentProfile.salesName} (${allProducts.size} kode terkunci)",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun applyFilter(query: String) {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            allProducts
        } else {
            allProducts.filter {
                it.code.lowercase().contains(q) ||
                    it.operator.lowercase().contains(q) ||
                    it.description.lowercase().contains(q)
            }
        }
        adapter.updateData(filtered)
    }
}

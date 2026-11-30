package com.mastiwul.brosursales.ui

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mastiwul.brosursales.databinding.ItemProductPriceBinding
import com.mastiwul.brosursales.model.ProductItem
import java.text.NumberFormat
import java.util.Locale

class ProductPriceAdapter(
    private var items: MutableList<ProductItem>,
    private val onPriceChanged: (code: String, newPrice: Long) -> Unit,
    private val onDescChanged: (code: String, newDesc: String) -> Unit
) : RecyclerView.Adapter<ProductPriceAdapter.ProductViewHolder>() {

    private val idrFormat = NumberFormat.getNumberInstance(Locale("id", "ID"))

    inner class ProductViewHolder(val binding: ItemProductPriceBinding) :
        RecyclerView.ViewHolder(binding.root) {
        var priceWatcher: TextWatcher? = null
        var descWatcher: TextWatcher? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val binding = ItemProductPriceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val item = items[position]
        val b = holder.binding

        // Lepas watcher lama sebelum recycle agar tidak memicu callback saat bind ulang
        holder.priceWatcher?.let { b.etPrice.removeTextChangedListener(it) }
        holder.descWatcher?.let { b.etDescription.removeTextChangedListener(it) }

        // Identitas & Kode terkunci (tidak bisa diedit)
        b.tvCodeLocked.text = "KODE: ${item.code}  •  ${item.sheetTarget}"
        b.tvCategory.text = "${item.operator} — ${item.category}"
        b.tvDefaultPrice.text = "Awal: Rp ${idrFormat.format(item.defaultPrice)}"

        // Harga (bisa diedit oleh sales)
        b.etPrice.setText(item.price.toString())

        // Keterangan (hanya aktif diedit untuk produk tertentu, misal paket data)
        b.etDescription.setText(item.description)
        b.etDescription.isEnabled = item.isDescriptionEditable
        b.etDescription.alpha = if (item.isDescriptionEditable) 1.0f else 0.65f

        val pWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val clean = s?.toString()?.replace("[^0-9]".toRegex(), "").orEmpty()
                val parsed = clean.toLongOrNull() ?: 0L
                if (parsed > 0L) {
                    items[holder.bindingAdapterPosition.takeIf { it >= 0 } ?: position] =
                        item.copy(price = parsed)
                    onPriceChanged(item.code, parsed)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        }

        val dWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!item.isDescriptionEditable) return
                val newDesc = s?.toString().orEmpty()
                items[holder.bindingAdapterPosition.takeIf { it >= 0 } ?: position] =
                    item.copy(description = newDesc)
                onDescChanged(item.code, newDesc)
            }
            override fun afterTextChanged(s: Editable?) {}
        }

        holder.priceWatcher = pWatcher
        holder.descWatcher = dWatcher
        b.etPrice.addTextChangedListener(pWatcher)
        b.etDescription.addTextChangedListener(dWatcher)
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<ProductItem>) {
        items = newItems.toMutableList()
        notifyDataSetChanged()
    }
}

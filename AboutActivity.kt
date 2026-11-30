package com.mastiwul.brosursales.about

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mastiwul.brosursales.BuildConfig
import com.mastiwul.brosursales.databinding.ActivityAboutBinding

data class ChangelogItem(
    val version: String,
    val date: String,
    val changes: List<String>
)

class AboutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvAppName.text = "BEPS Brosur Sales Generator"
        binding.tvAppVersion.text = "Versi ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
        binding.tvOwnerName.text = "Owner & Developer: MasTiwul"
        binding.tvAppDesc.text =
            "Aplikasi internal sales untuk mengelola harga produk terkunci berdasarkan kode, " +
            "identitas sales, serta ekspor otomatis brosur 1 lembar A4 HD (PDF & JPG)."

        val changelogs = listOf(
            ChangelogItem(
                version = "v1.0.0",
                date = "30 Nov 2026",
                changes = listOf(
                    "Rilis awal sistem manajemen brosur sales berbasis kode produk terkunci (237 SKU).",
                    "Penambahan sistem keamanan Login (default: MasTiwul).",
                    "Dukungan edit manual harga & keterangan paket data, serta identitas sales (Nama & No. Telp).",
                    "Dukungan Import/Export file Excel (.xlsx) dan generate brosur 1 lembar A4 HD (PDF & JPG) dengan watermark verifikasi."
                )
            )
        )

        binding.tvChangelogList.text = buildChangelogText(changelogs)
        binding.btnBack.setOnClickListener { finish() }
    }

    private fun buildChangelogText(items: List<ChangelogItem>): String {
        return items.joinToString("\n\n") { item ->
            val details = item.changes.joinToString("\n") { "• $it" }
            "📌 ${item.version} (${item.date})\n$details"
        }
    }
}

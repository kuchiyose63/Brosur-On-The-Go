package com.mastiwul.brosursales.about

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mastiwul.brosursales.BuildConfig
import com.mastiwul.brosursales.databinding.ActivityAboutBinding

class AboutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvAppTitle.text = "Brosur On The Go"
        binding.tvOwnerInfo.text = "Developer / Owner: MasTiwul"
        binding.tvVersionInfo.text = "Versi: ${BuildConfig.VERSION_NAME} (Code: ${BuildConfig.VERSION_CODE})"
        binding.tvChangelog.text = """
            • Auto-version build via GitHub Actions
            • Baca file Excel mentah langsung dari assets/ terkunci per Kode Produk
            • Edit harga, keterangan paket & identitas sales
            • Ekspor brosur 1 lembar A4 HD (JPG 300 DPI & PDF) dengan watermark kroscek
        """.trimIndent()
    }
}

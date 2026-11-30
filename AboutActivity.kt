package com.mastiwul.brosursales.about

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mastiwul.brosursales.BuildConfig
import com.mastiwul.brosursales.databinding.ActivityAboutBinding

data class ChangelogItem(
    val version: String,
    val date: String,
    val title: String,
    val changes: List<String>
)

class AboutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupAppInfo()
        setupChangelog()

        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun setupAppInfo() {
        binding.tvAppName.text = "Brosur On The Go"
        binding.tvAppVersion.text = "Versi ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
        binding.tvOwnerName.text = "Owner & Developer: MasTiwul"
        binding.tvAppDesc.text =
            "Aplikasi mobile untuk sales mengelola dan memperbarui harga produk terkunci berdasarkan kode, " +
            "mengatur identitas sales (Nama & No. Telp), serta mengekspor brosur 1 lembar A4 HD " +
            "(PDF & JPG) kapan dan di mana saja lengkap dengan watermark kroscek aplikasi."
    }

    private fun setupChangelog() {
        val changelogs = listOf(
            ChangelogItem(
                version = "v1.0.1",
                date = "30 Nov 2026",
                title = "Update Nama Aplikasi & Standar Keamanan",
                changes = listOf(
                    "Mengubah nama resmi aplikasi menjadi Brosur On The Go.",
                    "Menyelaraskan teks watermark kroscek pada hasil brosur dengan identitas Brosur On The Go.",
                    "Melengkapi halaman Tentang Aplikasi, identitas owner MasTiwul, dan riwayat Changelog."
                )
            ),
            ChangelogItem(
                version = "v1.0.0",
                date = "30 Nov 2026",
                title = "Rilis Awal Brosur Sales Generator",
                changes = listOf(
                    "Sistem keamanan Login (username default: MasTiwul, password default: 101101).",
                    "Pemetaan 237 SKU produk terkunci berdasarkan kode unik (seperti ID1, SP5, GD20) agar harga tidak tertukar.",
                    "Dukungan edit manual harga & keterangan paket data, serta edit Nama dan No. Telp Sales.",
                    "Dukungan Import/Export file Excel (.xlsx) dan ekspor 1 lembar A4 HD (PDF & JPG)."
                )
            )
        )

        binding.tvChangelogList.text = buildChangelogText(changelogs)
    }

    private fun buildChangelogText(items: List<ChangelogItem>): String {
        return items.joinToString("\n\n") { item ->
            val points = item.changes.joinToString("\n") { "• $it" }
            "📌 ${item.version} (${item.date}) — ${item.title}\n$points"
        }
    }
}

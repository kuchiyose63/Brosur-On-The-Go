package com.mastiwul.brosursales

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.mastiwul.brosursales.about.AboutActivity
import com.mastiwul.brosursales.auth.LoginActivity
import com.mastiwul.brosursales.auth.SessionManager
import com.mastiwul.brosursales.databinding.ActivityMainBinding
import com.mastiwul.brosursales.excel.ExcelBrochureManager
import com.mastiwul.brosursales.export.BrochureExporter
import com.mastiwul.brosursales.model.ProductItem
import com.mastiwul.brosursales.model.SalesProfile
import com.mastiwul.brosursales.ui.SalesEditActivity
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var session: SessionManager
    private lateinit var excelManager: ExcelBrochureManager
    private lateinit var brochureExporter: BrochureExporter

    private var products: List<ProductItem> = emptyList()
    private var profile = SalesProfile()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)

        if (!session.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        excelManager = ExcelBrochureManager(this)
        brochureExporter = BrochureExporter(this)

        refreshData()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        refreshData()
    }

    private fun refreshData() {
        try {
            val localFile = excelManager.ensureLocalMasterFile(
                assetFileName = "PAS_BROSUR_ NEW PROMO - copy app-1.xlsx"
            )
            products = excelManager.loadLockedProductsFromRawFile(localFile)
            binding.tvStatusSummary.text =
                "Login: ${session.getUsername()} • Sales: ${profile.salesName} • ${products.size} Kode Terkunci"
        } catch (e: Exception) {
            binding.tvStatusSummary.text = "Info: File aset belum terbaca (${e.message})"
        }
    }

    private fun setupListeners() {
        // Buka halaman edit harga, keterangan & identitas sales
        binding.btnEditBrochure.setOnClickListener {
            startActivity(Intent(this, SalesEditActivity::class.java))
        }

        // Ekspor JPG HD 1 Lembar A4
        binding.btnExportJpg.setOnClickListener {
            try {
                val outFile = File(getExternalFilesDir(null) ?: filesDir, "Brosur_On_The_Go_A4_HD.jpg")
                brochureExporter.exportToJpgA4Hd(profile, products, outFile)
                Toast.makeText(this, "JPG 1 Lembar A4 tersimpan: ${outFile.name}", Toast.LENGTH_LONG).show()
                shareFile(outFile, "image/jpeg")
            } catch (e: Exception) {
                Toast.makeText(this, "Gagal ekspor JPG: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }

        // Ekspor PDF 1 Lembar A4
        binding.btnExportPdf.setOnClickListener {
            try {
                val outFile = File(getExternalFilesDir(null) ?: filesDir, "Brosur_On_The_Go_1_Lembar.pdf")
                brochureExporter.exportToPdfA4(profile, products, outFile)
                Toast.makeText(this, "PDF 1 Lembar A4 tersimpan: ${outFile.name}", Toast.LENGTH_LONG).show()
                shareFile(outFile, "application/pdf")
            } catch (e: Exception) {
                Toast.makeText(this, "Gagal ekspor PDF: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }

        // Ganti password akun (default 101101)
        binding.btnChangePassword.setOnClickListener {
            showChangePasswordDialog()
        }

        // Halaman Tentang Aplikasi, Owner MasTiwul & Changelog
        binding.btnAboutApp.setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }

        // Logout
        binding.btnLogout.setOnClickListener {
            session.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun showChangePasswordDialog() {
        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etOld = android.widget.EditText(this).apply {
            hint = "Password lama"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etNew = android.widget.EditText(this).apply {
            hint = "Password baru (min. 4 karakter)"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        container.addView(etOld)
        container.addView(etNew)

        AlertDialog.Builder(this)
            .setTitle("Ganti Password (${session.getUsername()})")
            .setView(container)
            .setPositiveButton("Simpan") { _, _ ->
                val ok = session.changePassword(etOld.text.toString(), etNew.text.toString())
                Toast.makeText(
                    this,
                    if (ok) "Password berhasil diperbarui!" else "Password lama salah atau baru kurang dari 4 karakter.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun shareFile(file: File, mimeType: String) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                this,
                "${applicationContext.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Bagikan Brosur On The Go"))
        } catch (_: Exception) {
            // File tetap tersimpan lokal meski chooser tidak dibuka
        }
    }
}

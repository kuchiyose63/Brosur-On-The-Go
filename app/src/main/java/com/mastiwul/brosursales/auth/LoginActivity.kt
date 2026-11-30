package com.mastiwul.brosursales.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mastiwul.brosursales.MainActivity
import com.mastiwul.brosursales.about.AboutActivity
import com.mastiwul.brosursales.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var session: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)

        if (session.isLoggedIn()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLogin.setOnClickListener {
            val u = binding.etUsername.text.toString()
            val p = binding.etPassword.text.toString()
            if (session.login(u, p)) {
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            } else {
                Toast.makeText(this, "Username atau password salah!", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnAboutFromLogin.setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }
    }
}

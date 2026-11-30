package com.mastiwul.brosursales.auth

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("mastiwul_app_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD_HASH = "password_hash"

        const val DEFAULT_USERNAME = "MasTiwul"
        const val DEFAULT_PASSWORD = "101101"
    }

    init {
        // Inisialisasi kredensial default saat pertama kali aplikasi dijalankan
        if (!prefs.contains(KEY_USERNAME)) {
            prefs.edit()
                .putString(KEY_USERNAME, DEFAULT_USERNAME)
                .putString(KEY_PASSWORD_HASH, sha256(DEFAULT_PASSWORD))
                .apply()
        }
    }

    fun login(inputUser: String, inputPass: String): Boolean {
        val savedUser = prefs.getString(KEY_USERNAME, DEFAULT_USERNAME) ?: DEFAULT_USERNAME
        val savedHash = prefs.getString(KEY_PASSWORD_HASH, sha256(DEFAULT_PASSWORD))
        val isValid = inputUser.trim().equals(savedUser, ignoreCase = false) &&
                sha256(inputPass) == savedHash

        if (isValid) {
            prefs.edit().putBoolean(KEY_IS_LOGGED_IN, true).apply()
        }
        return isValid
    }

    fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_IS_LOGGED_IN, false)

    fun getUsername(): String = prefs.getString(KEY_USERNAME, DEFAULT_USERNAME) ?: DEFAULT_USERNAME

    fun changePassword(oldPass: String, newPass: String): Boolean {
        val savedHash = prefs.getString(KEY_PASSWORD_HASH, sha256(DEFAULT_PASSWORD))
        if (sha256(oldPass) != savedHash || newPass.length < 4) return false

        prefs.edit().putString(KEY_PASSWORD_HASH, sha256(newPass)).apply()
        return true
    }

    fun logout() {
        prefs.edit().putBoolean(KEY_IS_LOGGED_IN, false).apply()
    }

    private fun sha256(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

package com.mastiwul.brosursales.auth

import android.content.Context

class SessionManager(context: Context) {
    private val prefs = context.getSharedPreferences("brosur_on_the_go_session", Context.MODE_PRIVATE)

    fun getUsername(): String = prefs.getString("username", "MasTiwul") ?: "MasTiwul"

    fun getPassword(): String = prefs.getString("password", "101101") ?: "101101"

    fun isLoggedIn(): Boolean = prefs.getBoolean("is_logged_in", false)

    fun login(userInput: String, passInput: String): Boolean {
        val valid = userInput.trim() == getUsername() && passInput == getPassword()
        if (valid) {
            prefs.edit().putBoolean("is_logged_in", true).apply()
        }
        return valid
    }

    fun changePassword(oldPass: String, newPass: String): Boolean {
        if (oldPass != getPassword() || newPass.length < 4) return false
        prefs.edit().putString("password", newPass).apply()
        return true
    }

    fun logout() {
        prefs.edit().putBoolean("is_logged_in", false).apply()
    }
}

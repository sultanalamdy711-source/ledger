package com.sultan.ledger

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

// 4-digit PIN stored as a salted SHA-256 hash (never the PIN itself).
class AppLock(context: Context) {
    private val prefs = context.getSharedPreferences("lock", Context.MODE_PRIVATE)

    fun isEnabled(): Boolean = prefs.getString("hash", null) != null

    fun biometricEnabled(): Boolean = prefs.getBoolean("bio", false)

    fun setBiometric(on: Boolean) {
        prefs.edit().putBoolean("bio", on).apply()
    }

    fun setPin(pin: String) {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val saltHex = toHex(salt)
        prefs.edit()
            .putString("salt", saltHex)
            .putString("hash", hash(saltHex, pin))
            .putInt("fails", 0)
            .putLong("until", 0L)
            .apply()
    }

    fun disable() {
        prefs.edit().clear().apply()
    }

    // Seconds left of the temporary lockout after too many wrong attempts (0 = none)
    fun lockoutSeconds(): Int {
        val left = (prefs.getLong("until", 0L) - System.currentTimeMillis()) / 1000
        return if (left > 0) left.toInt() + 1 else 0
    }

    fun verify(pin: String): Boolean {
        if (lockoutSeconds() > 0) return false
        val expected = prefs.getString("hash", null) ?: return true
        val salt = prefs.getString("salt", "") ?: ""
        if (hash(salt, pin) == expected) {
            prefs.edit().putInt("fails", 0).apply()
            return true
        }
        val fails = prefs.getInt("fails", 0) + 1
        val editor = prefs.edit()
        if (fails >= 5) {
            editor.putInt("fails", 0).putLong("until", System.currentTimeMillis() + 30_000L)
        } else {
            editor.putInt("fails", fails)
        }
        editor.apply()
        return false
    }

    private fun hash(salt: String, pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return toHex(md.digest((salt + pin).toByteArray(Charsets.UTF_8)))
    }

    private fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder()
        for (b in bytes) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }
}

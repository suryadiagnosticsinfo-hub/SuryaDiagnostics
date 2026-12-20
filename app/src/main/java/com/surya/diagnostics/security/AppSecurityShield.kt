package com.surya.diagnostics.security

import android.content.Context
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import android.util.Base64
import java.util.Locale

object AppSecurityShield {

    private const val AES_SECRET_KEY = "SuryaLIS#2026$9133091322#Key256"

    fun sha256Hash(text: String): String {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(text.trim().toByteArray(Charsets.UTF_8))
            hashBytes.joinToString("") { "%02x".format(it) }
        }.getOrDefault(text)
    }

    fun encryptAes256(plainText: String): String {
        return runCatching {
            val key = SecretKeySpec(AES_SECRET_KEY.toByteArray(Charsets.UTF_8).copyOf(16), "AES")
            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val encryptedBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
        }.getOrDefault(plainText)
    }

    fun decryptAes256(encryptedText: String): String {
        return runCatching {
            val key = SecretKeySpec(AES_SECRET_KEY.toByteArray(Charsets.UTF_8).copyOf(16), "AES")
            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, key)
            val decodedBytes = Base64.decode(encryptedText, Base64.NO_WRAP)
            String(cipher.doFinal(decodedBytes), Charsets.UTF_8)
        }.getOrDefault(encryptedText)
    }

    fun isDeviceTampered(context: Context): Boolean {
        val buildTags = android.os.Build.TAGS
        return buildTags != null && buildTags.contains("test-keys")
    }
}

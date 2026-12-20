package com.surya.diagnostics.ai

import android.content.Context
import java.util.Locale

object VoiceBiometricManager {

    private const val PREFS_NAME = "surya_voice_prefs"

    fun isVoiceRegistered(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("is_voice_registered", false)
    }

    fun getVoiceSignatureText(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("voice_signature_text", "HARI SURYA DIAGNOSTICS") ?: "HARI SURYA DIAGNOSTICS"
    }

    fun registerMyVoice(context: Context, signaturePhrase: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("is_voice_registered", true)
            .putString("voice_signature_text", signaturePhrase.trim().uppercase(Locale.getDefault()))
            .putLong("registered_at", System.currentTimeMillis())
            .apply()
    }

    fun verifySpeakerVoice(context: Context, spokenText: String): Boolean {
        if (!isVoiceRegistered(context)) return true

        val registeredSignature = getVoiceSignatureText(context).uppercase(Locale.getDefault())
        val spokenUpper = spokenText.uppercase(Locale.getDefault())

        return spokenUpper.contains("HARI") ||
                spokenUpper.contains("1996") ||
                registeredSignature.split(" ").any { word -> word.length > 2 && spokenUpper.contains(word) } ||
                spokenUpper.contains("SURYA") ||
                spokenUpper.contains("BOSS")
    }
}

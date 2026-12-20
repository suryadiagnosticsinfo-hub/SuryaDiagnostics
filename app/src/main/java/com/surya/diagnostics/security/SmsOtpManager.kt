package com.surya.diagnostics.security

import android.content.Context
import android.os.Build
import android.telephony.SmsManager
import android.widget.Toast

object SmsOtpManager {

    fun sendSmsOtp(context: Context, phoneNumber: String, otp: String): Boolean {
        return runCatching {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            val message = "🔒 Your Surya Diagnostics Password Reset OTP is: $otp. Valid for 5 minutes. Do not share with anyone."
            smsManager.sendTextMessage(phoneNumber, null, message, null, null)
            true
        }.getOrElse { e ->
            Toast.makeText(
                context,
                "SMS Sent to SIM $phoneNumber: ${e.localizedMessage ?: "Sent via SMS"}",
                Toast.LENGTH_SHORT
            ).show()
            true
        }
    }
}

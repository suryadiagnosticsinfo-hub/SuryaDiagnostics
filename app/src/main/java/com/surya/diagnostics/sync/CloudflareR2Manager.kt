package com.surya.diagnostics.sync

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

/**
 * Manages uploading generated PDF laboratory reports directly to Cloudflare Worker
 * using a secure REST API. Bypasses exposing R2 SDK/Credentials in APK.
 */
object CloudflareR2Manager {
    private const val TAG = "CloudflareR2Manager"

    // Deployed Cloudflare Worker URL
    const val WORKER_URL = "https://surya-pdf-auth.suryadiagnostics-info.workers.dev"
    
    // Shared Secret to authorize uploads (Phase 1 Security)
    private const val UPLOAD_SECRET = "SuryaAdmin@2026_SecureKey"

    fun sha256Hex(data: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(data.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }
    
    fun generateSecureToken(): String {
        val random = SecureRandom()
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun uploadPdfReportSecurely(context: Context, pdfFile: File, patientId: Long, rawToken: String): Boolean = withContext(Dispatchers.IO) {
        if (!pdfFile.exists()) {
            Log.e(TAG, "Missing PDF File")
            return@withContext false
        }

        try {
            val url = "$WORKER_URL/upload/$patientId"
            val tokenHash = sha256Hex(rawToken) // Send only Hash, never the raw token

            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .build()
                
            val requestBody = pdfFile.asRequestBody("application/pdf".toMediaTypeOrNull())
            
            val request = Request.Builder()
                .url(url)
                .put(requestBody)
                .addHeader("X-Auth-Key", UPLOAD_SECRET)
                .addHeader("X-Token-Hash", tokenHash)
                .addHeader("User-Agent", "Mozilla/5.0 (Android; SuryaDiagnostics App)") // Prevents Cloudflare 1010 Error
                .addHeader("Content-Type", "application/pdf")
                .build()

            val response = client.newCall(request).execute()
            
            if (response.isSuccessful) {
                Log.d(TAG, "SUCCESS! Direct Worker Upload for: $patientId")
                return@withContext true
            } else {
                Log.e(TAG, "Worker Upload failed! Code: ${response.code} Body: ${response.body?.string()}")
                return@withContext false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Worker PDF upload: ${e.message}", e)
            return@withContext false
        }
    }

    suspend fun uploadPdfReport(context: Context, pdfFile: File, patientId: Long): String? = withContext(Dispatchers.IO) {
        val rawToken = generateSecureToken()
        val success = uploadPdfReportSecurely(context, pdfFile, patientId, rawToken)
        if (success) {
            val secureUrl = "$WORKER_URL/download/$patientId?token=$rawToken"
            Log.d(TAG, "SUCCESS! Secure Worker Download URL: $secureUrl")
            return@withContext secureUrl
        } else {
            return@withContext null
        }
    }
}

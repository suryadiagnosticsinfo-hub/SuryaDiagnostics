package com.surya.diagnostics.sync

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

object AutoSyncManager {

    private var isCallbackRegistered = false

    @SuppressLint("MissingPermission")
    fun startMonitoring(context: Context) {
        if (isCallbackRegistered) return
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        connectivityManager.registerNetworkCallback(
            request,
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    super.onAvailable(network)
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            context.applicationContext,
                            "🌐 Net ON: Auto-Syncing database to Google Drive (${getTargetEmail(context)})...",
                            Toast.LENGTH_LONG
                        ).show()
                    }

                    CoroutineScope(Dispatchers.IO).launch {
                        runCatching {
                            val backupFile = BackupRestoreManager.exportBackup(context)
                            val publicDocDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS)
                            val suryaLisDir = File(publicDocDir, "SURYA LIS")
                            val latestPdf = suryaLisDir.listFiles { _, name -> name.endsWith(".pdf") }?.maxByOrNull { it.lastModified() }

                            BackupRestoreManager.shareBackupToGoogleDrive(context, backupFile, latestPdf)
                        }
                    }
                }
            }
        )
        isCallbackRegistered = true
    }

    fun getTargetEmail(context: Context): String {
        val prefs = context.getSharedPreferences("surya_sync_prefs", Context.MODE_PRIVATE)
        return prefs.getString("target_email", "suryadiagnostics.info@gmail.com") ?: "suryadiagnostics.info@gmail.com"
    }

    fun setTargetEmail(context: Context, email: String) {
        val prefs = context.getSharedPreferences("surya_sync_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("target_email", email.trim()).apply()
    }

    fun sendAllReportsViaEmailOrDrive(context: Context) {
        val reportDir = File(
            context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS),
            "reports"
        )
        val pdfFiles = reportDir.listFiles { _, name -> name.endsWith(".pdf") } ?: emptyArray()

        if (pdfFiles.isEmpty()) {
            Toast.makeText(context, "No PDF reports generated yet to sync.", Toast.LENGTH_SHORT).show()
            return
        }

        val targetEmail = getTargetEmail(context)
        val uris = ArrayList<Uri>()
        pdfFiles.forEach { file ->
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            uris.add(uri)
        }

        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(targetEmail))
            putExtra(Intent.EXTRA_SUBJECT, "SURYA DIAGNOSTICS - Auto PDF Reports & Drive Backup")
            putExtra(
                Intent.EXTRA_TEXT,
                "Auto-Sync Report Backup from Surya Diagnostics LIS.\nTotal Reports: ${pdfFiles.size}\nTarget: $targetEmail / Google Drive."
            )
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(intent, "Auto Backup PDFs to Google Drive / Email")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}

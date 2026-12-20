package com.surya.diagnostics.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.surya.diagnostics.data.AppDatabase
import com.surya.diagnostics.data.LabTestEntity
import com.surya.diagnostics.data.PatientEntity
import com.surya.diagnostics.data.TestParameterEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

object BackupRestoreManager {

    suspend fun exportBackup(context: Context): File = withContext(Dispatchers.IO) {
        val db = AppDatabase.getDatabase(context.applicationContext)
        val patients = db.patientDao().observeAll().first()
        val labTests = db.labTestDao().observeAll().first()
        val parameters = db.testParameterDao().observeAll().first()
        createBackupFile(context, patients, labTests, parameters, "surya_backup.json")
    }

    suspend fun exportArchive(context: Context, timestamp: Long): File? = withContext(Dispatchers.IO) {
        val db = AppDatabase.getDatabase(context.applicationContext)
        val oldPatients = db.patientDao().getPatientsOlderThanSync(timestamp)
        if (oldPatients.isEmpty()) return@withContext null
        
        val oldPatientIds = oldPatients.map { it.id }.toSet()
        val allLabTests = db.labTestDao().observeAll().first()
        val oldLabTests = allLabTests.filter { oldPatientIds.contains(it.patientId) }
        
        val oldTestIds = oldLabTests.map { it.id }.toSet()
        val allParameters = db.testParameterDao().observeAll().first()
        val oldParameters = allParameters.filter { oldTestIds.contains(it.testId) }

        createBackupFile(context, oldPatients, oldLabTests, oldParameters, "surya_archive_${System.currentTimeMillis()}.json")
    }

    private fun createBackupFile(
        context: Context,
        patients: List<com.surya.diagnostics.data.PatientEntity>,
        labTests: List<com.surya.diagnostics.data.LabTestEntity>,
        parameters: List<com.surya.diagnostics.data.TestParameterEntity>,
        fileName: String
    ): File {

        val rootJson = JSONObject().apply {
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())

            val patientsArray = JSONArray()
            patients.forEach { p ->
                patientsArray.put(JSONObject().apply {
                    put("id", p.id)
                    put("umrNo", p.umrNo)
                    put("name", p.name)
                    put("age", p.age)
                    put("gender", p.gender)
                    put("mobile", p.mobile)
                    put("referringDoctor", p.referringDoctor)
                    put("registeredAt", p.registeredAt)
                })
            }
            put("patients", patientsArray)

            val testsArray = JSONArray()
            labTests.forEach { t ->
                testsArray.put(JSONObject().apply {
                    put("id", t.id)
                    put("patientId", t.patientId)
                    put("testName", t.testName)
                    put("createdAt", t.createdAt)
                })
            }
            put("labTests", testsArray)

            val paramsArray = JSONArray()
            parameters.forEach { param ->
                paramsArray.put(JSONObject().apply {
                    put("id", param.id)
                    put("testId", param.testId)
                    put("parameterName", param.parameterName)
                    put("resultValue", param.resultValue)
                    put("unit", param.unit)
                    put("referenceRange", param.referenceRange)
                    put("methodology", param.methodology)
                    put("createdAt", param.createdAt)
                })
            }
            put("testParameters", paramsArray)
        }

        val backupDir = File(
            context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS),
            "backups"
        ).apply { mkdirs() }

        val backupFile = File(backupDir, fileName)
        FileOutputStream(backupFile).use { out ->
            out.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
        }

        return backupFile
    }

    fun shareBackupToGoogleDrive(context: Context, backupFile: File, pdfFile: File? = null) {
        val backupUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            backupFile
        )
        val targetEmail = AutoSyncManager.getTargetEmail(context)

        val uris = ArrayList<Uri>().apply {
            add(backupUri)
            if (pdfFile != null && pdfFile.exists()) {
                val pdfUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    pdfFile
                )
                add(pdfUri)
            }
        }

        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(targetEmail))
            putExtra(Intent.EXTRA_SUBJECT, "Surya Diagnostics Report PDF & Database Backup - Google Drive")
            putExtra(
                Intent.EXTRA_TEXT,
                "Surya Diagnostics Patient PDF Report & Complete Database Backup File.\nUpload and save these files to Google Drive (${targetEmail})."
            )
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(intent, "Save PDF Report & Backup to Google Drive / Email")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    suspend fun restoreBackupFromInputStream(context: Context, inputStream: InputStream): Int = withContext(Dispatchers.IO) {
        val jsonText = inputStream.bufferedReader().use { it.readText() }
        val rootJson = JSONObject(jsonText)

        val db = AppDatabase.getDatabase(context.applicationContext)
        val patientDao = db.patientDao()
        val labTestDao = db.labTestDao()
        val testParameterDao = db.testParameterDao()

        val patientsArray = rootJson.optJSONArray("patients") ?: JSONArray()
        var restoredCount = 0

        for (i in 0 until patientsArray.length()) {
            val pObj = patientsArray.getJSONObject(i)
            val patient = PatientEntity(
                id = pObj.getLong("id"),
                umrNo = pObj.optString("umrNo", ""),
                name = pObj.getString("name"),
                age = pObj.optString("age", "30"),
                gender = pObj.getString("gender"),
                mobile = pObj.optString("mobile", ""),
                referringDoctor = pObj.optString("referringDoctor", ""),
                registeredAt = pObj.optLong("registeredAt", System.currentTimeMillis())
            )
            patientDao.insert(patient)
            restoredCount++
        }

        val testsArray = rootJson.optJSONArray("labTests") ?: JSONArray()
        for (i in 0 until testsArray.length()) {
            val tObj = testsArray.getJSONObject(i)
            val test = LabTestEntity(
                id = tObj.getLong("id"),
                patientId = tObj.getLong("patientId"),
                testName = tObj.getString("testName"),
                createdAt = tObj.optLong("createdAt", System.currentTimeMillis())
            )
            labTestDao.insert(test)
        }

        val paramsArray = rootJson.optJSONArray("testParameters") ?: JSONArray()
        for (i in 0 until paramsArray.length()) {
            val paramObj = paramsArray.getJSONObject(i)
            val parameter = TestParameterEntity(
                id = paramObj.getLong("id"),
                testId = paramObj.getLong("testId"),
                parameterName = paramObj.getString("parameterName"),
                resultValue = paramObj.optString("resultValue", ""),
                unit = paramObj.optString("unit", ""),
                referenceRange = paramObj.optString("referenceRange", ""),
                methodology = paramObj.optString("methodology", ""),
                createdAt = paramObj.optLong("createdAt", System.currentTimeMillis())
            )
            testParameterDao.insert(parameter)
        }

        val maxPatientId = patientsArray.let { arr ->
            var maxId = 63830000L
            for (i in 0 until arr.length()) {
                val id = arr.getJSONObject(i).optLong("id", 0L)
                if (id > maxId) maxId = id
            }
            maxId
        }

        db.openHelper.writableDatabase.execSQL(
            "UPDATE sqlite_sequence SET seq = $maxPatientId WHERE name = 'patients'"
        )

        restoredCount
    }
}

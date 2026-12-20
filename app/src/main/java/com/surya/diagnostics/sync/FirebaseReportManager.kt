package com.surya.diagnostics.sync

import android.annotation.SuppressLint
import android.content.Context
import android.widget.Toast
import com.google.firebase.firestore.FirebaseFirestore
import com.surya.diagnostics.data.LabTestEntity
import com.surya.diagnostics.data.PatientEntity
import com.surya.diagnostics.data.TestParameterEntity
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

object FirebaseReportManager {

    const val PRIMARY_WEB_URL = "https://suryadiagnostics-b490e.web.app"
    const val SECONDARY_WEB_URL = "https://suryadiagnostics-b490e.firebaseapp.com"

    fun getFirebaseReportWebUrl(patientId: Long, registeredAt: Long = System.currentTimeMillis()): String {
        val patientToken = java.util.UUID.nameUUIDFromBytes("${patientId}_${registeredAt}".toByteArray()).toString().take(12)
        return "$PRIMARY_WEB_URL/report.html?id=$patientId&token=$patientToken"
    }

    fun syncReportToFirestore(
        context: Context,
        patient: PatientEntity,
        tests: List<LabTestEntity>,
        parameters: List<TestParameterEntity>
    ) {
        runCatching {
            val db = FirebaseFirestore.getInstance()
            val reportDoc = db.collection("reports").document("${patient.id}")

            val testsData = tests.map { test ->
                val testParams = parameters.filter { it.testId == test.id }
                mapOf(
                    "testName" to test.testName,
                    "isApproved" to test.isApproved,
                    "parameters" to testParams.map { p ->
                        mapOf(
                            "parameterName" to p.parameterName,
                            "resultValue" to p.resultValue,
                            "unit" to p.unit,
                            "referenceRange" to p.referenceRange
                        )
                    }
                )
            }

            val qrPrefs = context.getSharedPreferences("surya_qr_prefs", Context.MODE_PRIVATE)
            val savedUrl = qrPrefs.getString("qr_url_${patient.id}", null)
            val token = java.util.UUID.nameUUIDFromBytes("${patient.id}_${patient.registeredAt}".toByteArray()).toString().take(12)
            val pdfUrl = savedUrl ?: "${CloudflareR2Manager.WORKER_URL}/download/${patient.id}?token=$token"

            val payload = mapOf(
                "patientId" to patient.id,
                "umrNo" to patient.umrNo.ifBlank { patient.id.toString() },
                "name" to patient.name.uppercase(Locale.getDefault()),
                "age" to patient.age,
                "gender" to patient.gender,
                "mobile" to patient.mobile,
                "referringDoctor" to patient.referringDoctor.uppercase(Locale.getDefault()),
                "registeredAt" to patient.registeredAt,
                "updatedAt" to System.currentTimeMillis(),
                "status" to "APPROVED_AND_VERIFIED",
                "tests" to testsData,
                "pdfDownloadUrl" to pdfUrl,
                "securityToken" to token
            )

            reportDoc.set(payload)
                .addOnSuccessListener {
                    Toast.makeText(context, "☁️ Live Report synced to Firebase Firestore!", Toast.LENGTH_SHORT).show()
                }
        }.onFailure {
            // Offline fallback - Firestore sync queued locally
        }
    }

    fun syncInventoryItemToFirestore(item: com.surya.diagnostics.data.InventoryEntity) {
        runCatching {
            val db = FirebaseFirestore.getInstance()
            val docRef = db.collection("inventory").document("${item.id}")
            val payload = mapOf(
                "id" to "${item.id}",
                "itemName" to item.itemName,
                "category" to item.category,
                "stockCount" to item.stockCount,
                "unit" to item.unit,
                "lastUpdated" to System.currentTimeMillis()
            )
            docRef.set(payload)
        }
    }
    
    fun updatePdfUrlInFirestore(patientId: Long, pdfUrl: String) {
        val db = FirebaseFirestore.getInstance()
        db.collection("reports").document("$patientId")
            .update("pdfDownloadUrl", pdfUrl)
    }

    fun deleteFirestoreReport(patientId: Long) {
        runCatching {
            val db = FirebaseFirestore.getInstance()
            db.collection("reports").document("$patientId").delete()
        }
    }

    fun deleteFirestoreReportsOlderThan(cutoffTimestamp: Long) {
        runCatching {
            val db = FirebaseFirestore.getInstance()
            db.collection("reports")
                .whereLessThan("registeredAt", cutoffTimestamp)
                .get()
                .addOnSuccessListener { snapshot ->
                    val batch = db.batch()
                    for (doc in snapshot.documents) {
                        batch.delete(doc.reference)
                    }
                    batch.commit()
                }
        }
    }

    fun startRealTimeSync(context: Context, db: com.surya.diagnostics.data.AppDatabase) {
        val firestore = FirebaseFirestore.getInstance()
        val patientDao = db.patientDao()
        val labTestDao = db.labTestDao()
        val testParameterDao = db.testParameterDao()

        // Listen for Web Admin OTP Requests
        firestore.collection("system_config").document("admin_otp").addSnapshotListener { snapshot, err ->
            if (err != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
            
            val status = snapshot.getString("status") ?: ""
            val otpCode = snapshot.getString("otp") ?: ""
            val timestamp = snapshot.getLong("timestamp") ?: 0L

            val FIVE_MINS = 5 * 60 * 1000
            if (status == "PENDING" && (System.currentTimeMillis() - timestamp < FIVE_MINS) && otpCode.isNotBlank()) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                    Toast.makeText(context, "🔐 Web Admin Login OTP: $otpCode", Toast.LENGTH_LONG).show()
                }
                showOtpNotification(context, otpCode)
            }
        }

        // Listen for New Home Sample Collection Bookings
        firestore.collection("home_sample_requests")
            .whereEqualTo("status", "PENDING")
            .addSnapshotListener { snapshot, err ->
                if (err != null || snapshot == null || snapshot.isEmpty) return@addSnapshotListener
                
                val currentTime = System.currentTimeMillis()
                for (docChange in snapshot.documentChanges) {
                    if (docChange.type == com.google.firebase.firestore.DocumentChange.Type.ADDED) {
                        val doc = docChange.document
                        val createdAt = doc.getLong("createdAt") ?: 0L
                        // Only notify if booking was created within the last 5 minutes (prevents spam on startup)
                        if (currentTime - createdAt < 5 * 60 * 1000) {
                            val bookingId = doc.getString("bookingId") ?: "New Booking"
                            val patientName = doc.getString("name") ?: "Unknown"
                            val tests = doc.getString("tests") ?: ""
                            
                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                                Toast.makeText(context, "🏠 New Home Collection: $bookingId ($patientName)", Toast.LENGTH_LONG).show()
                            }
                            showBookingNotification(context, bookingId, patientName, tests)
                        }
                    }
                }
            }

        firestore.collection("reports").addSnapshotListener { snapshot, e ->
            if (e != null || snapshot == null) return@addSnapshotListener

            if (snapshot.isEmpty) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    runCatching {
                        patientDao.deleteAll()
                        labTestDao.deleteAll()
                        testParameterDao.deleteAll()
                    }
                }
                return@addSnapshotListener
            }

            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                for (doc in snapshot.documents) {
                    runCatching {
                        val patientId = doc.getLong("patientId") ?: return@launch
                        val umrNo = doc.getString("umrNo") ?: patientId.toString()
                        val pName = doc.getString("name") ?: ""
                        val pAge = doc.getString("age") ?: "30"
                        val pGender = doc.getString("gender") ?: ""
                        val pMobile = doc.getString("mobile") ?: ""
                        val pDoctor = doc.getString("referringDoctor") ?: ""
                        val pRegAt = doc.getLong("registeredAt") ?: System.currentTimeMillis()

                        // Sync Patient
                        var needsPdfGen = false

                        // Sync Patient (Insert if new, Update if changed on Web)
                        var patient = kotlinx.coroutines.runBlocking { patientDao.getPatientByIdSync(patientId) }
                        if (patient == null) {
                            patient = PatientEntity(patientId, pName, umrNo, pAge, pGender, pMobile, pDoctor, pRegAt)
                            kotlinx.coroutines.runBlocking { patientDao.insert(patient) }
                        } else {
                            if (pName.isNotBlank() && (patient.name != pName || patient.age != pAge || patient.gender != pGender || patient.mobile != pMobile || patient.referringDoctor != pDoctor || patient.umrNo != umrNo)) {
                                val updatedPatient = patient.copy(
                                    name = pName,
                                    age = pAge,
                                    gender = pGender,
                                    mobile = pMobile,
                                    referringDoctor = pDoctor,
                                    umrNo = umrNo
                                )
                                kotlinx.coroutines.runBlocking { patientDao.update(updatedPatient) }
                                patient = updatedPatient
                                needsPdfGen = true
                            }
                        }

                        // Sync Tests
                        val testsList = (doc.get("tests") as? List<*>)?.mapNotNull { it as? Map<String, Any> } ?: emptyList()
                        val currentTests = kotlinx.coroutines.runBlocking { labTestDao.getTestsForPatientSync(patientId) }

                        testsList.forEach { testMap ->
                            val tName = testMap["testName"] as? String ?: ""
                            val isApproved = testMap["isApproved"] as? Boolean ?: true
                            
                            val testEntity = currentTests.firstOrNull { it.testName == tName }
                            val currentTestId = if (testEntity == null) {
                                kotlinx.coroutines.runBlocking { labTestDao.insert(LabTestEntity(0, patientId, tName, isApproved, pRegAt, pRegAt)) }
                            } else {
                                if (testEntity.isApproved != isApproved && isApproved) needsPdfGen = true
                                kotlinx.coroutines.runBlocking { labTestDao.update(testEntity.copy(isApproved = isApproved)) }
                                testEntity.id
                            }

                            // Sync Parameters
                            val paramsList = (testMap["parameters"] as? List<*>)?.mapNotNull { it as? Map<String, Any> } ?: emptyList()
                            val currentParams = kotlinx.coroutines.runBlocking { testParameterDao.getParametersForTestSync(currentTestId) }

                            paramsList.forEach { pMap ->
                                val pNameParam = pMap["parameterName"] as? String ?: ""
                                val pResult = pMap["resultValue"] as? String ?: ""
                                val pUnit = pMap["unit"] as? String ?: ""
                                val pRef = pMap["referenceRange"] as? String ?: ""

                                val existingP = currentParams.firstOrNull { it.parameterName == pNameParam }
                                if (existingP == null) {
                                    kotlinx.coroutines.runBlocking { testParameterDao.insert(TestParameterEntity(id = 0, testId = currentTestId, parameterName = pNameParam, resultValue = pResult, unit = pUnit, referenceRange = pRef, methodology = "", createdAt = pRegAt)) }
                                    if (pResult.isNotBlank() && pResult != "-") needsPdfGen = true
                                } else if (existingP.resultValue != pResult) {
                                    kotlinx.coroutines.runBlocking { testParameterDao.update(existingP.copy(resultValue = pResult)) }
                                    needsPdfGen = true
                                }
                            }
                        }

                        // Background PDF Generation on Web Approval -> Uploads ONLY to Cloudflare Worker
                        val isApprovedStatus = doc.getString("status") == "APPROVED_AND_VERIFIED"
                        val isMissingPdf = doc.getString("pdfDownloadUrl").isNullOrBlank()
                        val isWebTriggered = doc.getBoolean("webTriggeredPdfGen") ?: false
                        
                        if (isApprovedStatus && (needsPdfGen || isMissingPdf || isWebTriggered)) {
                            val updatedTests = kotlinx.coroutines.runBlocking { labTestDao.getTestsForPatientSync(patientId) }
                            val allParams = kotlinx.coroutines.runBlocking { testParameterDao.getAllParametersSync() } 
                            val patientParams = allParams.filter { param -> updatedTests.any { it.id == param.testId } }
                            
                            // Generate Native Android PDF
                            val approvedPdf = com.surya.diagnostics.createPatientReportPdf(context, patient, updatedTests, patientParams, withHeader = true, withWatermark = true)
                            
                            // Direct Secure Upload to Cloudflare Worker
                            val rawToken = CloudflareR2Manager.generateSecureToken()
                            val uploadSuccess = CloudflareR2Manager.uploadPdfReportSecurely(context, approvedPdf, patientId, rawToken)
                            if (uploadSuccess) {
                                val secureUrl = "${CloudflareR2Manager.WORKER_URL}/download/$patientId?token=$rawToken"
                                val firestoreRef = FirebaseFirestore.getInstance().collection("reports").document("$patientId")
                                firestoreRef.update(
                                    mapOf(
                                        "pdfDownloadUrl" to secureUrl,
                                        "webTriggeredPdfGen" to false // Reset trigger
                                    )
                                )
                                // Save for QR scanner locally
                                val qrPrefs = context.getSharedPreferences("surya_qr_prefs", Context.MODE_PRIVATE)
                                qrPrefs.edit().putString("qr_url_$patientId", secureUrl).apply()
                            }
                        }
                    }.onFailure { 
                        // Log silently
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission", "NotificationPermission")
    private fun showOtpNotification(context: Context, otpCode: String) {
        runCatching {
            val channelId = "surya_otp_channel"
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val channel = android.app.NotificationChannel(channelId, "Web Admin Login OTP", android.app.NotificationManager.IMPORTANCE_HIGH)
                notificationManager.createNotificationChannel(channel)
            }

            val builder = androidx.core.app.NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("🔐 Web Admin Login OTP")
                .setContentText("Your OTP for Web Portal login is: $otpCode")
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)

            notificationManager.notify(991122, builder.build())
        }
    }

    @SuppressLint("MissingPermission", "NotificationPermission")
    private fun showBookingNotification(context: Context, bookingId: String, patientName: String, tests: String) {
        runCatching {
            val channelId = "surya_booking_channel"
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val channel = android.app.NotificationChannel(channelId, "Home Sample Collection", android.app.NotificationManager.IMPORTANCE_HIGH)
                notificationManager.createNotificationChannel(channel)
            }

            val testsText = if (tests.isNotBlank()) "Tests: $tests" else "View details in app."
            
            val builder = androidx.core.app.NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_map)
                .setContentTitle("🏠 New Booking: $bookingId")
                .setContentText("$patientName requested home collection. $testsText")
                .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText("$patientName requested home collection.\n$testsText"))
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)

            notificationManager.notify(bookingId.hashCode(), builder.build())
        }
    }
}

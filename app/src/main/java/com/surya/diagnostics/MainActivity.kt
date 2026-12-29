package com.surya.diagnostics

import android.net.Uri
import androidx.core.net.toUri
import android.provider.MediaStore
import android.graphics.Bitmap
import android.content.ClipData
import android.content.Intent
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set

import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import android.Manifest
import android.content.pm.PackageManager
import android.annotation.SuppressLint
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.ui.draw.clip
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.time.Duration.Companion.seconds
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import androidx.core.content.FileProvider
import com.surya.diagnostics.security.AuthManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import com.surya.diagnostics.data.AppDatabase
import com.surya.diagnostics.data.LabTestEntity
import com.surya.diagnostics.data.PatientEntity
import com.surya.diagnostics.data.TestParameterEntity
import com.surya.diagnostics.security.BiometricAuthManager
import com.surya.diagnostics.sync.AutoSyncManager
import com.surya.diagnostics.sync.BackupRestoreManager
import com.surya.diagnostics.ui.theme.SuryaDiagnosticsTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.saveable.rememberSaveable

private val Navy = Color(0xFF123B67)
private val ScreenBackground = Color(0xFFF4F7FB)

private val departmentPriorityMap = mapOf(
    "DEPARTMENT OF HAEMATOLOGY" to 1,
    "DEPARTMENT OF BIOCHEMISTRY" to 2,
    "DEPARTMENT OF CLINICAL PATHOLOGY" to 3,
    "DEPARTMENT OF SEROLOGY" to 4,
    "DEPARTMENT OF IMMUNOLOGY" to 5,
    "DEPARTMENT OF MICROBIOLOGY" to 6,
    "DEPARTMENT OF HISTOPATHOLOGY" to 7,
    "DEPARTMENT OF CYTOLOGY" to 8,
    "DEPARTMENT OF BLOOD BANK" to 9,
    "DEPARTMENT OF MOLECULAR DIAGNOSTICS" to 10,
    "DEPARTMENT OF SPECIAL BIOCHEMISTRY" to 11,
    "DEPARTMENT OF TOXICOLOGY" to 12
)

/**
 * The main entry point of the Surya Diagnostics application.
 *
 * This activity handles the initialization of the application, enforces security 
 * measures (such as preventing screenshots via FLAG_SECURE), and sets up the 
 * primary Jetpack Compose UI for the Laboratory Information System (LIS).
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // SECURE APP: Prevents screenshots and hides app content in Recent Apps (Overview) screen
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        setContent {
            SuryaDiagnosticsTheme {
                LISDashboard()
            }
        }
    }
}

private enum class CurrentScreen {
    DASHBOARD,
    REGISTRATION,
    TEST_ENTRY
}

@Composable
fun LoginScreen(
    onLoginSuccess: (String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? FragmentActivity
    var userId by rememberSaveable { mutableStateOf(AuthManager.getUserId(context)) }
    var password by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }

    val configuredRole = try {
        val field = BuildConfig::class.java.getField("APP_ROLE")
        field.get(null) as? String ?: "UNIVERSAL"
    } catch (_: Throwable) {
        "UNIVERSAL"
    }

    var selectedRole by rememberSaveable { 
        mutableStateOf(if (configuredRole == "PHLEBOTOMIST") "PHLEBOTOMIST" else "ADMIN") 
    }

    LaunchedEffect(selectedRole) {
        userId = if (selectedRole == "PHLEBOTOMIST") {
            AuthManager.getPhlebotomistUserId(context)
        } else {
            AuthManager.getUserId(context)
        }
        password = ""
        errorMessage = null
    }

    LaunchedEffect(Unit) {
        AuthManager.syncCredentialsFromCloud(context) {
            userId = if (selectedRole == "PHLEBOTOMIST") {
                AuthManager.getPhlebotomistUserId(context)
            } else {
                AuthManager.getUserId(context)
            }
        }
        if (selectedRole == "ADMIN" && activity != null && BiometricAuthManager.isBiometricAvailable(context)) {
            BiometricAuthManager.authenticateWithFingerprint(
                activity = activity,
                onSuccess = { onLoginSuccess("ADMIN") },
                onError = { err -> errorMessage = err }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.surya_logo),
                    contentDescription = "Surya Diagnostics Logo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    contentScale = ContentScale.Fit
                )

                Text(
                    text = "SURYA DIAGNOSTICS",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Navy
                )

                Text(
                    text = "Laboratory Information System • Login",
                    fontSize = 13.sp,
                    color = Color.Gray
                )

                // Login Role Selection Chips
                if (configuredRole == "UNIVERSAL") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedRole == "ADMIN",
                            onClick = { selectedRole = "ADMIN" },
                            label = { Text("👨‍🔬 Lab Admin", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = selectedRole == "PHLEBOTOMIST",
                            onClick = { selectedRole = "PHLEBOTOMIST" },
                            label = { Text("🚴 Phlebotomist", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider()
                } else {
                    Text(
                        text = if (configuredRole == "ADMIN") "👨‍🔬 Lab Admin Access" else "🚴 Phlebotomist Field Access",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Navy
                    )
                    HorizontalDivider()
                }

                // Fingerprint login unlocks ONLY Lab Admin account
                if (selectedRole == "ADMIN" && activity != null && BiometricAuthManager.isBiometricAvailable(context)) {
                    Button(
                        onClick = {
                            BiometricAuthManager.authenticateWithFingerprint(
                                activity = activity,
                                onSuccess = { onLoginSuccess("ADMIN") },
                                onError = { err -> errorMessage = err }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Navy),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("👆 Login with Fingerprint", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Text("— OR ENTER CREDENTIALS —", fontSize = 11.sp, color = Color.Gray)
                }

                OutlinedTextField(
                    value = userId,
                    onValueChange = {
                        userId = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (selectedRole == "ADMIN") "Lab Admin User ID *" else "Phlebotomist User ID *") },
                    placeholder = { Text("Enter User ID / Mobile") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Password *") },
                    placeholder = { Text("Enter Password") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { passwordVisible = !passwordVisible }) {
                            Text(if (passwordVisible) "Hide" else "Show", fontSize = 12.sp)
                        }
                    }
                )

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        color = Color.Red,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                var isLoggingIn by remember { mutableStateOf(false) }

                Button(
                    onClick = {
                        val inputU = userId.trim()
                        val inputP = password.trim()

                        if (inputU.isBlank() || inputP.isBlank()) {
                            errorMessage = "Please enter both User ID and Password!"
                            return@Button
                        }

                        if (AuthManager.validateLoginForRole(context, inputU, inputP, selectedRole)) {
                            onLoginSuccess(selectedRole)
                            return@Button
                        }

                        // Live Firestore Query for newly added Phlebotomists
                        isLoggingIn = true
                        errorMessage = null

                        if (selectedRole == "PHLEBOTOMIST") {
                            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                .collection("phlebotomist_users")
                                .whereEqualTo("userId", inputU)
                                .get()
                                .addOnSuccessListener { snapshot ->
                                    val doc = snapshot.documents.firstOrNull()
                                    if (doc != null && doc.getString("password") == inputP) {
                                        val validUid = doc.getString("userId") ?: inputU
                                        val validName = doc.getString("name") ?: ""
                                        AuthManager.updatePhlebotomistCredentials(context, validUid, inputP)
                                        if (validName.isNotBlank()) AuthManager.setPhlebotomistName(context, validName)
                                        isLoggingIn = false
                                        onLoginSuccess("PHLEBOTOMIST")
                                    } else {
                                        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                            .collection("phlebotomist_users")
                                            .document(inputU)
                                            .get()
                                            .addOnSuccessListener { directDoc ->
                                                if (directDoc != null && directDoc.exists() && directDoc.getString("password") == inputP) {
                                                    val validUid = directDoc.getString("userId") ?: inputU
                                                    val validName = directDoc.getString("name") ?: ""
                                                    AuthManager.updatePhlebotomistCredentials(context, validUid, inputP)
                                                    if (validName.isNotBlank()) AuthManager.setPhlebotomistName(context, validName)
                                                    isLoggingIn = false
                                                    onLoginSuccess("PHLEBOTOMIST")
                                                } else {
                                                    isLoggingIn = false
                                                    errorMessage = "Invalid User ID or Password for Phlebotomist!"
                                                }
                                            }
                                            .addOnFailureListener {
                                                isLoggingIn = false
                                                errorMessage = "Invalid User ID or Password for Phlebotomist!"
                                            }
                                    }
                                }
                                .addOnFailureListener {
                                    isLoggingIn = false
                                    errorMessage = "Login failed: ${it.message}"
                                }
                        } else {
                            isLoggingIn = false
                            errorMessage = "Invalid credentials for $selectedRole! Please check User ID & Password."
                        }
                    },
                    enabled = !isLoggingIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isLoggingIn) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    } else {
                        Text(if (selectedRole == "ADMIN") "Login as Lab Admin" else "Login as Phlebotomist", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AppUpdateCheckerDialog(
    forceShow: Boolean = false,
    onDialogDismiss: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showUpdateDialog by remember { mutableStateOf(false) }
    var latestVersionName by remember { mutableStateOf("1.1") }
    var updateUrl by remember { mutableStateOf("") }
    var releaseNotes by remember { mutableStateOf("New features & performance improvements available!") }

    LaunchedEffect(Unit, forceShow) {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val currentVersionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }

            val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            db.collection("system_config").document("app_update_info").get()
                .addOnSuccessListener { doc ->
                    if (doc == null || !doc.exists()) {
                        // Seed default update info into Firestore so older apps detect update v1.1
                        db.collection("system_config").document("app_update_info").set(
                            mapOf(
                                "latestVersionCode" to 2,
                                "latestVersionName" to "1.1",
                                "releaseNotes" to "New features: Separate Admin & Phlebotomist APKs, 18-line PDF report layout, and Live Phlebotomist tracking!",
                                "updateUrl" to "https://suryadiagnostics-b490e.web.app/downloads/Surya_Admin_Mobile.apk",
                                "updatedAt" to System.currentTimeMillis()
                            )
                        )
                    } else {
                        val latestCode = (doc.get("latestVersionCode") as? Number)?.toInt() ?: 1
                        val vName = doc.getString("latestVersionName") ?: "1.1"
                        val url = doc.getString("updateUrl") ?: ""
                        val notes = doc.getString("releaseNotes") ?: "New features & performance improvements available!"

                        if (latestCode > currentVersionCode) {
                            latestVersionName = vName
                            val prefs = context.getSharedPreferences("surya_auth_prefs", android.content.Context.MODE_PRIVATE)
                            val loggedInRole = prefs.getString("user_role", "") ?: ""
                            val buildRole = try {
                                val field = BuildConfig::class.java.getField("APP_ROLE")
                                field.get(null) as? String ?: "UNIVERSAL"
                            } catch (_: Throwable) { "UNIVERSAL" }

                            val isPhlebApp = buildRole == "PHLEBOTOMIST" || loggedInRole == "PHLEBOTOMIST"

                            val defaultPhlebUrl = "https://github.com/suryadiagnosticsinfo-hub/SuryaDiagnostics/releases/download/v1.12/Surya_Phlebotomist_Mobile.apk"
                            val defaultAdminUrl = "https://github.com/suryadiagnosticsinfo-hub/SuryaDiagnostics/releases/download/v1.12/Surya_Admin_Mobile.apk"

                            updateUrl = if (isPhlebApp) {
                                val cloudPhlebUrl = doc.getString("phlebotomistUpdateUrl")
                                if (!cloudPhlebUrl.isNullOrBlank()) cloudPhlebUrl else defaultPhlebUrl
                            } else {
                                if (url.isNotBlank() && !url.contains("Phlebotomist", ignoreCase = true)) url else defaultAdminUrl
                            }
                            releaseNotes = notes
                            showUpdateDialog = true
                        }
                    }
                }
        } catch (_: Exception) {
            // Silently ignore update check error
        }
    }

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🚀 New Update Available!", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version $latestVersionName is now available.", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(releaseNotes, fontSize = 13.sp, color = Color.Gray)
                    Spacer(Modifier.height(4.dp))
                    Text("Tap 'UPDATE NOW' to download & install the new version without uninstalling your app.", fontSize = 12.sp, color = Color(0xFF2E7D32), fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val isDirectApk = updateUrl.endsWith(".apk", ignoreCase = true) || updateUrl.contains(".apk", ignoreCase = true)
                        if (isDirectApk) {
                            try {
                                val dm = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                                val fileName = if (updateUrl.contains("Phlebotomist", ignoreCase = true)) "Surya_Phlebotomist_Update.apk" else "Surya_Admin_Update.apk"
                                val request = android.app.DownloadManager.Request(updateUrl.toUri())
                                    .setTitle("Surya LIS App Update")
                                    .setDescription("Downloading latest version...")
                                    .addRequestHeader("User-Agent", "Mozilla/5.0 (Linux; Android 10; Mobile)")
                                    .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
                                    .setMimeType("application/vnd.android.package-archive")
                                dm.enqueue(request)
                                Toast.makeText(context, "📥 Download started! Check notification bar to install.", Toast.LENGTH_LONG).show()
                            } catch (_: Exception) {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, updateUrl.toUri())
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Opening update link...", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, updateUrl.toUri()).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "Opening download page...", Toast.LENGTH_SHORT).show()
                            }
                        }
                        showUpdateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) {
                    Text("📲 UPDATE NOW", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateDialog = false; onDialogDismiss() }) {
                    Text("Later", color = Color.Gray)
                }
            }
        )
    }
}

/**
 * The core layout and navigation orchestrator for the Surya Diagnostics application.
 *
 * It manages authentication state, database connections, background synchronization,
 * and bottom navigation across different screens such as the Dashboard, Registration, 
 * and Test Entry.
 */
@Composable
fun LISDashboard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("surya_auth_prefs", android.content.Context.MODE_PRIVATE) }
    var isLoggedIn by rememberSaveable {
        mutableStateOf(prefs.getBoolean("is_logged_in", false))
    }
    var userRole by rememberSaveable {
        mutableStateOf(prefs.getString("user_role", "ADMIN") ?: "ADMIN")
    }

    val permissionsToRequest = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.CAMERA)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val autoPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    LaunchedEffect(Unit) {
        autoPermissionLauncher.launch(permissionsToRequest)
    }

    var triggerUpdateCheck by remember { mutableStateOf(false) }

    AppUpdateCheckerDialog(
        forceShow = triggerUpdateCheck,
        onDialogDismiss = { triggerUpdateCheck = false }
    )

    if (!isLoggedIn) {
        LoginScreen(
            onLoginSuccess = { role ->
                prefs.edit { 
                    putBoolean("is_logged_in", true) 
                    putString("user_role", role)
                }
                userRole = role
                isLoggedIn = true
            }
        )
        return
    }

    if (userRole == "PHLEBOTOMIST") {
        PhlebotomistHomeScreen(
            onLogout = {
                prefs.edit { putBoolean("is_logged_in", false) }
                isLoggedIn = false
            }
        )
        return
    }

    val database = remember {
        AppDatabase.getDatabase(context.applicationContext)
    }
    
    LaunchedEffect(Unit) {
        AutoSyncManager.startMonitoring(context)
        com.surya.diagnostics.sync.FirebaseReportManager.startRealTimeSync(context, database)
        // Auto-cleanup reports older than 2 years (730 days) to free storage from Mobile & Firestore
        withContext(Dispatchers.IO) {
            val twoYearsInMillis = 2L * 365L * 24L * 60L * 60L * 1000L
            val cutoffTime = System.currentTimeMillis() - twoYearsInMillis
            database.patientDao().deletePatientsOlderThan(cutoffTime)
            com.surya.diagnostics.sync.FirebaseReportManager.deleteFirestoreReportsOlderThan(cutoffTime)
        }
    }

    val patientDao = remember { database.patientDao() }
    val labTestDao = remember { database.labTestDao() }
    val testParameterDao = remember { database.testParameterDao() }
    val inventoryDao = remember { database.inventoryDao() }

    val patients by patientDao.observeAll().collectAsState(initial = emptyList())
    val labTests by labTestDao.observeAll().collectAsState(initial = emptyList())
    val testParameters by testParameterDao.observeAll().collectAsState(initial = emptyList())
    val inventoryItems by inventoryDao.observeAllInventory().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableStateOf("Dashboard") }
    var isAiAssistantEnabled by rememberSaveable { mutableStateOf(true) }
    var currentScreen by rememberSaveable {
        mutableStateOf(CurrentScreen.DASHBOARD)
    }
    var savedPatientId by rememberSaveable {
        mutableStateOf<Long?>(null)
    }
    var testEntryPatientId by rememberSaveable {
        mutableStateOf<Long?>(null)
    }

    fun openRegistration() {
        savedPatientId = null
        currentScreen = CurrentScreen.REGISTRATION
    }

    fun openTestEntry(patientId: Long? = null) {
        testEntryPatientId = patientId
        currentScreen = CurrentScreen.TEST_ENTRY
    }

    BackHandler(enabled = currentScreen != CurrentScreen.DASHBOARD) {
        currentScreen = CurrentScreen.DASHBOARD
        selectedTab = "Dashboard"
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                listOf("Dashboard", "Phlebotomists", "Patients", "Reports", "Bookings").forEach { tab ->
                    NavigationBarItem(
                        selected = currentScreen == CurrentScreen.DASHBOARD &&
                                selectedTab == tab,
                        onClick = {
                            currentScreen = CurrentScreen.DASHBOARD
                            selectedTab = tab
                        },
                        icon = {},
                        label = {
                            Text(
                                text = tab,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }
    ) { padding ->

        when (currentScreen) {
            CurrentScreen.REGISTRATION -> PatientRegistrationForm(
                modifier = Modifier.padding(padding),
                savedPatientId = savedPatientId,
                patients = patients,
                onBack = {
                    currentScreen = CurrentScreen.DASHBOARD
                    selectedTab = "Dashboard"
                },
                onSave = { patient, testNames ->
                    scope.launch {
                        val newPatientId = withContext(Dispatchers.IO) {
                            val pId = patientDao.insert(patient)
                            testNames.forEach { testName ->
                                val newTestId = labTestDao.insert(
                                    LabTestEntity(
                                        patientId = pId,
                                        testName = testName,
                                        createdAt = System.currentTimeMillis()
                                    )
                                )
                                val templates = getPredefinedParametersForTest(testName)
                                templates.forEach { t ->
                                    val dynamicRange = com.surya.diagnostics.utils.ReferenceRangeHelper.getDynamicRange(t.name, patient.age, patient.gender)
                                    val finalRange = dynamicRange.ifBlank { t.range }
                                    
                                    testParameterDao.insert(
                                        TestParameterEntity(
                                            testId = newTestId,
                                            parameterName = t.name,
                                            resultValue = "",
                                            unit = t.unit,
                                            referenceRange = finalRange,
                                            methodology = "",
                                            createdAt = System.currentTimeMillis()
                                        )
                                    )
                                }
                            }
                            pId
                        }

                        savedPatientId = newPatientId
                        Toast.makeText(
                            context,
                            "Patient #${newPatientId} registered with ${testNames.size} ordered tests!",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            )

            CurrentScreen.TEST_ENTRY -> TestEntryScreen(
                modifier = Modifier.padding(padding),
                patients = patients,
                labTests = labTests,
                testParameters = testParameters,
                initialPatientId = testEntryPatientId,
                onBack = {
                    currentScreen = CurrentScreen.DASHBOARD
                    selectedTab = "Dashboard"
                },
                onCreateTest = { test, onCreated ->
                    val patient = patients.find { it.id == test.patientId }
                    scope.launch {
                        val id = withContext(Dispatchers.IO) {
                            val newTestId = labTestDao.insert(test)
                            val templates = getPredefinedParametersForTest(test.testName)
                            templates.forEach { t ->
                                val dynamicRange = if (patient != null) {
                                    com.surya.diagnostics.utils.ReferenceRangeHelper.getDynamicRange(t.name, patient.age, patient.gender)
                                } else ""
                                val finalRange = dynamicRange.ifBlank { t.range }

                                testParameterDao.insert(
                                    TestParameterEntity(
                                        testId = newTestId,
                                        parameterName = t.name,
                                        resultValue = "",
                                        unit = t.unit,
                                        referenceRange = finalRange,
                                        methodology = "",
                                        createdAt = System.currentTimeMillis()
                                    )
                                )
                            }
                            newTestId
                        }
                        onCreated(id)
                        Toast.makeText(
                            context,
                            "Test added. Enter result values below.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onAddParameter = { parameter ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            testParameterDao.insert(parameter)
                        }
                        Toast.makeText(
                            context,
                            "Parameter added",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onUpdateParameter = { parameter ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            testParameterDao.update(parameter)
                        }
                        Toast.makeText(
                            context,
                            "Parameter updated",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onDeleteParameter = { parameter ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            testParameterDao.delete(parameter)
                        }
                        Toast.makeText(
                            context,
                            "Parameter deleted",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )

            CurrentScreen.DASHBOARD -> {
                when (selectedTab) {
                    "Inventory" -> IndentStoreScreen(
                        modifier = Modifier.padding(padding),
                        inventoryItems = inventoryItems,
                        onUpdateStock = { id, newCount ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    inventoryDao.updateStock(id, newCount)
                                    val item = inventoryItems.firstOrNull { it.id == id }
                                    if (item != null) {
                                        com.surya.diagnostics.sync.FirebaseReportManager.syncInventoryItemToFirestore(item.copy(stockCount = newCount))
                                    }
                                }
                            }
                        },
                        onAddItem = { item ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    val newId = inventoryDao.insert(item)
                                    com.surya.diagnostics.sync.FirebaseReportManager.syncInventoryItemToFirestore(item.copy(id = newId))
                                }
                                Toast.makeText(context, "Item added to Indent Store & Cloud Synced", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDeleteItem = { item ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    inventoryDao.deleteById(item.id)
                                }
                                Toast.makeText(context, "Item deleted", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    "Bookings" -> Box(modifier = Modifier.padding(padding)) {
                        PhlebotomistHomeScreen(onLogout = {})
                    }
                    "Phlebotomists" -> AdminPhlebotomistsLiveMapScreen(modifier = Modifier.padding(padding))
                    else -> DashboardContent(
                        modifier = Modifier.padding(padding),
                        selectedTab = selectedTab,
                        patients = patients,
                        labTests = labTests,
                        testParameters = testParameters,
                        isAiAssistantEnabled = isAiAssistantEnabled,
                        onToggleAi = { isAiAssistantEnabled = it },
                        onRegister = { openRegistration() },
                        onTestEntry = { openTestEntry() },
                        onReports = { selectedTab = "Reports" },
                        onPhlebotomists = { selectedTab = "Phlebotomists" },
                        onBookings = { selectedTab = "Bookings" },
                        onShareReport = { patient, selectedTests, withHeader, withWatermark ->
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        val freshParams = testParameterDao.getAllParametersSync().filter { param -> selectedTests.any { it.id == param.testId } }
                                        val paramsToUse = if (freshParams.isNotEmpty()) freshParams else testParameters.filter { param -> selectedTests.any { it.id == param.testId } }
                                        createPatientReportPdf(
                                            context, patient,
                                            selectedTests, paramsToUse, withHeader, withWatermark
                                        )
                                    }
                                }.onSuccess { sharePdf(context, it) }
                                    .onFailure {
                                        Toast.makeText(context, "Could not create report", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        onOpenReport = { patient, selectedTests, withHeader, withWatermark ->
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        val freshParams = testParameterDao.getAllParametersSync().filter { param -> selectedTests.any { it.id == param.testId } }
                                        val paramsToUse = if (freshParams.isNotEmpty()) freshParams else testParameters.filter { param -> selectedTests.any { it.id == param.testId } }
                                        createPatientReportPdf(
                                            context, patient,
                                            selectedTests, paramsToUse, withHeader, withWatermark
                                        )
                                    }
                                }.onSuccess { viewPdf(context, it) }
                                    .onFailure {
                                        Toast.makeText(context, "Could not create report", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        onPrintReport = { patient, selectedTests, withHeader, withWatermark ->
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        val freshParams = testParameterDao.getAllParametersSync().filter { param -> selectedTests.any { it.id == param.testId } }
                                        val paramsToUse = if (freshParams.isNotEmpty()) freshParams else testParameters.filter { param -> selectedTests.any { it.id == param.testId } }
                                        createPatientReportPdf(
                                            context, patient,
                                            selectedTests, paramsToUse, withHeader, withWatermark
                                        )
                                    }
                                }.onSuccess { printPdf(context, it) }
                                    .onFailure {
                                        Toast.makeText(context, "Could not create report", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        onEditReport = { patient -> openTestEntry(patient.id) },
                        onDeletePatient = { patient ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    patientDao.delete(patient)
                                    com.surya.diagnostics.sync.FirebaseReportManager.deleteFirestoreReport(patient.id)
                                }
                                Toast.makeText(context, "Report deleted from Mobile & Firestore Cloud", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDeleteTest = { test ->
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    labTestDao.delete(test)
                                }
                                Toast.makeText(context, "Test deleted", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onClearAllReports = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    patientDao.deleteAll()
                                    labTestDao.deleteAll()
                                    testParameterDao.deleteAll()
                                    database.openHelper.writableDatabase.execSQL(
                                        "UPDATE sqlite_sequence SET seq = 91330000 WHERE name = 'patients'"
                                    )
                                }
                                Toast.makeText(context, "All old reports deleted. Patient ID reset to 91330001.", Toast.LENGTH_LONG).show()
                            }
                        },
                        onArchiveOldData = {
                            scope.launch {
                                Toast.makeText(context, "Archiving 2-year-old data to Google Drive...", Toast.LENGTH_SHORT).show()
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        // 2 Years in milliseconds (730 days)
                                        val twoYearsInMillis = 2L * 365L * 24L * 60L * 60L * 1000L
                                        val cutoffTime = System.currentTimeMillis() - twoYearsInMillis

                                        // Export the old data to JSON file
                                        val archiveFile = BackupRestoreManager.exportArchive(context, cutoffTime)
                                        if (archiveFile != null) {
                                            // Upload the archive to Google Drive
                                            BackupRestoreManager.shareBackupToGoogleDrive(context, archiveFile)
                                        }
                                        // Clean up Local Mobile DB AND Firestore Cloud
                                        patientDao.deletePatientsOlderThan(cutoffTime)
                                        com.surya.diagnostics.sync.FirebaseReportManager.deleteFirestoreReportsOlderThan(cutoffTime)
                                    }
                                }.onSuccess {
                                    Toast.makeText(context, "✅ Data older than 2 years deleted from Mobile & Firestore Cloud!", Toast.LENGTH_LONG).show()
                                }.onFailure {
                                    Toast.makeText(context, "Archive failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onCheckUpdate = {
                            triggerUpdateCheck = true
                        },
                        onLogout = {
                            prefs.edit { putBoolean("is_logged_in", false) }
                            isLoggedIn = false
                            scope.launch(Dispatchers.IO) {
                                runCatching {
                                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                    db.collection("system_config").document("admin_otp").set(
                                        mapOf(
                                            "status" to "LOGGED_OUT",
                                            "requestedBy" to "MOBILE_APP_LOGOUT",
                                            "timestamp" to System.currentTimeMillis()
                                        )
                                    )
                                }
                            }
                        },
                        onApprovePatientTests = { patient ->
                            scope.launch {
                                val patientTests = labTests.filter { it.patientId == patient.id }
                                val approveTime = System.currentTimeMillis()
                                withContext(Dispatchers.IO) {
                                    patientTests.forEach { test ->
                                        labTestDao.update(test.copy(isApproved = true, approvedAt = approveTime))
                                    }
                                }
                                
                                Toast.makeText(context, "✅ Results Approved for ${patient.name}! Syncing to Cloud...", Toast.LENGTH_SHORT).show()

                                scope.launch(Dispatchers.IO) {
                                    runCatching {
                                        val updatedTests = labTestDao.getTestsForPatientSync(patient.id)
                                        val patientParams = testParameters.filter { param -> updatedTests.any { it.id == param.testId } }
                                        
                                        val approvedPdf = createPatientReportPdf(context, patient, updatedTests, patientParams, withHeader = true, withWatermark = true)
                                        val backupFile = BackupRestoreManager.exportBackup(context)
                                        
                                        com.surya.diagnostics.sync.FirebaseReportManager.syncReportToFirestore(context, patient, updatedTests, patientParams)
                                        BackupRestoreManager.shareBackupToGoogleDrive(context, backupFile, approvedPdf)

                                        // Upload ONLY to Secure Cloudflare Worker
                                        val rawToken = com.surya.diagnostics.sync.CloudflareR2Manager.generateSecureToken()
                                        val uploadSuccess = com.surya.diagnostics.sync.CloudflareR2Manager.uploadPdfReportSecurely(context, approvedPdf, patient.id, rawToken)
                                        if (uploadSuccess) {
                                            val secureUrl = "${com.surya.diagnostics.sync.CloudflareR2Manager.WORKER_URL}/download/${patient.id}?token=$rawToken"
                                            com.surya.diagnostics.sync.FirebaseReportManager.updatePdfUrlInFirestore(patient.id, secureUrl)
                                            val qrPrefs = context.getSharedPreferences("surya_qr_prefs", android.content.Context.MODE_PRIVATE)
                                            qrPrefs.edit { putString("qr_url_${patient.id}", secureUrl) }
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "✅ PDF Uploaded Securely!", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun IndentStoreScreen(
    modifier: Modifier,
    inventoryItems: List<com.surya.diagnostics.data.InventoryEntity>,
    onUpdateStock: (Long, Int) -> Unit,
    onAddItem: (com.surya.diagnostics.data.InventoryEntity) -> Unit,
    onDeleteItem: (com.surya.diagnostics.data.InventoryEntity) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryFilter by rememberSaveable { mutableStateOf("All") }
    var showAddItemDialog by remember { mutableStateOf(false) }

    var newItemName by rememberSaveable { mutableStateOf("") }
    var newItemCategory by rememberSaveable { mutableStateOf("Biochemistry (CHEM-7)") }
    var newItemStock by rememberSaveable { mutableStateOf("10") }
    var newItemUnit by rememberSaveable { mutableStateOf("Kits") }

    val categories = remember(inventoryItems) {
        listOf("All") + inventoryItems.map { it.category }.distinct()
    }

    val lowStockItems = remember(inventoryItems) {
        inventoryItems.filter { item ->
            val limit = if (item.unit.contains("Tubes", ignoreCase = true) || item.unit.contains("Pcs", ignoreCase = true) || item.unit.contains("Strips", ignoreCase = true)) 50 else 3
            item.stockCount <= limit
        }
    }

    val filteredItems = remember(inventoryItems, searchQuery, selectedCategoryFilter) {
        inventoryItems.filter { item ->
            val matchesCategory = selectedCategoryFilter == "All" || item.category.equals(selectedCategoryFilter, ignoreCase = true)
            val matchesSearch = searchQuery.isBlank() || item.itemName.contains(searchQuery, ignoreCase = true) || item.category.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Indent Store (Lab Inventory)",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Navy
            )
            Text(
                text = "Reagent Kits, Consumables & Supplier Requisition Management",
                fontSize = 12.sp,
                color = Color.Gray
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${inventoryItems.size}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Navy)
                        Text("Total Items", fontSize = 11.sp, color = Color.Gray)
                    }
                }

                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = if (lowStockItems.isNotEmpty()) Color(0xFFFFEBEE) else Color.White),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${lowStockItems.size}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (lowStockItems.isNotEmpty()) Color.Red else Color(0xFF2E7D32))
                        Text("⚠️ Low Stock", fontSize = 11.sp, color = if (lowStockItems.isNotEmpty()) Color.Red else Color.Gray)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAddItemDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy)
                ) {
                    Text("➕ Add Item", fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        val dateStr = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                        val requisitionText = buildString {
                            append("🏥 *SURYA DIAGNOSTICS - REAGENT INDENT REQUISITION*\n")
                            append("📅 Date: $dateStr\n\n")
                            append("Please supply the following low-stock reagents & consumables urgently:\n")
                            append("---------------------------------------\n")
                            if (lowStockItems.isEmpty()) {
                                append("All inventory items currently in stock.\n")
                            } else {
                                lowStockItems.forEachIndexed { idx, item ->
                                    append("${idx + 1}. *${item.itemName}* (${item.category})\n")
                                    append("   Current Stock: ${item.stockCount} ${item.unit}\n")
                                }
                            }
                            append("---------------------------------------\n")
                            append("Authorized By: Surya Diagnostics LIS Store Manager\n")
                            append("Contact: 6383456268")
                        }

                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, requisitionText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Send Reagent Indent Requisition"))
                    },
                    modifier = Modifier.weight(1.3f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) {
                    Text("📋 Share Supplier Order", fontSize = 13.sp)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search reagent, tube, kit...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryFilter == cat,
                            onClick = { selectedCategoryFilter = cat },
                            label = { Text(cat, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        val groupedItems = filteredItems.groupBy { it.category }

        if (groupedItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No inventory items matching your search.", color = Color.Gray)
                }
            }
        } else {
            groupedItems.forEach { (category, items) ->
                item {
                    Text(
                        text = category,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.DarkGray,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(items) { item ->
                    val isLowStock = remember(item) {
                        val limit = if (item.unit.contains("Tubes", ignoreCase = true) || item.unit.contains("Pcs", ignoreCase = true) || item.unit.contains("Strips", ignoreCase = true)) 50 else 3
                        item.stockCount <= limit
                    }

                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = if (isLowStock) Color(0xFFFFF8F8) else Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(item.itemName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        if (isLowStock) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFFFFCDD2)
                                            ) {
                                                Text("⚠️ LOW STOCK", modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                                            }
                                        }
                                    }
                                    Text("Unit: ${item.unit}", fontSize = 12.sp, color = Color.Gray)
                                }

                                IconButton(onClick = { onDeleteItem(item) }) {
                                    Text("🗑️", fontSize = 14.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = { if (item.stockCount > 0) onUpdateStock(item.id, item.stockCount - 1) },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(Color(0xFFFFEBEE), RoundedCornerShape(16.dp))
                                    ) {
                                        Text("-", color = Color.Red, fontWeight = FontWeight.Bold)
                                    }

                                    Text("${item.stockCount}", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                                    IconButton(
                                        onClick = { onUpdateStock(item.id, item.stockCount + 1) },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(Color(0xFFE8F5E9), RoundedCornerShape(16.dp))
                                    ) {
                                        Text("+", color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(
                                        onClick = { onUpdateStock(item.id, item.stockCount + 10) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("+10", fontSize = 10.sp)
                                    }

                                    OutlinedButton(
                                        onClick = { onUpdateStock(item.id, item.stockCount + 50) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("+50", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddItemDialog) {
        AlertDialog(
                    onDismissRequest = { showAddItemDialog = false },
                    title = { Text("Add Inventory Item / Reagent", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Quick Pick Standard Lab Item:", fontSize = 12.sp, color = Color.Gray)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    Triple("Glucose Kit", "Biochemistry (CHEM-7)", "Kits"),
                                    Triple("Urea Kit", "Biochemistry (CHEM-7)", "Kits"),
                                    Triple("Creatinine Kit", "Biochemistry (CHEM-7)", "Kits"),
                                    Triple("Erba H360 Diluent", "Hematology (Erba H360)", "20L Box"),
                                    Triple("Erba H360 Lyse", "Hematology (Erba H360)", "500ml Bottle"),
                                    Triple("Reagent Pack (Na,K,Cl)", "Electrolytes (Sensa Core)", "Pack"),
                                    Triple("HbA1c Cards", "Finecare FIA", "Cards"),
                                    Triple("Dengue Rapid Cards", "Rapid Cards", "Cards"),
                                    Triple("EDTA Tubes (Purple)", "Consumables", "Tubes"),
                                    Triple("Serum Tubes (Red)", "Consumables", "Tubes"),
                                    Triple("Fluoride Tubes (Grey)", "Consumables", "Tubes"),
                                    Triple("Glass Slides", "Consumables", "Pcs"),
                                    Triple("Spirit Swabs", "Consumables", "Boxes")
                                ).forEach { (quickName, quickCat, quickUnit) ->
                                    SuggestionChip(
                                        onClick = {
                                            newItemName = quickName
                                            newItemCategory = quickCat
                                            newItemUnit = quickUnit
                                        },
                                        label = { Text(quickName, fontSize = 11.sp) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = newItemName,
                                onValueChange = { newItemName = it },
                                label = { Text("Item / Reagent Name *") },
                                placeholder = { Text("e.g. Glucose Kit, EDTA Tubes") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = newItemCategory,
                                onValueChange = { newItemCategory = it },
                                label = { Text("Category *") },
                                placeholder = { Text("e.g. Biochemistry, Hematology, Consumables") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newItemStock,
                                    onValueChange = { newItemStock = it },
                                    label = { Text("Stock Count") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = newItemUnit,
                                    onValueChange = { newItemUnit = it },
                                    label = { Text("Unit") },
                                    placeholder = { Text("Kits, Tubes, Pcs") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val count = newItemStock.toIntOrNull() ?: 10
                                if (newItemName.isNotBlank()) {
                                    onAddItem(
                                        com.surya.diagnostics.data.InventoryEntity(
                                            itemName = newItemName.trim(),
                                            category = newItemCategory.trim().ifBlank { "General Store" },
                                            stockCount = count,
                                            unit = newItemUnit.trim().ifBlank { "Pcs" }
                                        )
                                    )
                                    newItemName = ""
                                    showAddItemDialog = false
                                }
                            }
                        ) {
                            Text("Add to Store")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddItemDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }

@Suppress("unused")
@Composable
fun MachineInterfacingScreen(
    modifier: Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var astmLog by remember {
        mutableStateOf(
            """
            [LIS HUB] Listening on TCP/IP Port 5000 & Serial COM3...
            [INFO] Erba H360 Hematology Analyzer: 🟢 ONLINE
            [INFO] Erba Chem-7 Biochemistry Analyzer: 🟢 ONLINE
            [INFO] Sensa Core Electrolyte Analyzer: 🟢 ONLINE
            [INFO] Finecare FIA Immunoassay Analyzer: 🟢 ONLINE
            """.trimIndent()
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "📡 Laboratory Equipment Interfacing (LIS Machine Hub)",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Navy
            )
            Text(
                text = "Direct RS232 / TCP-IP Socket / ASTM / HL7 Analyzer Integration",
                fontSize = 12.sp,
                color = Color.Gray
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Connected Analyzers & Status", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Navy)

                    val machines = listOf(
                        Triple("Erba H360", "Hematology Analyzer (3-Part Diff)", "TCP/IP Port 5000 • 192.168.1.100"),
                        Triple("Erba Chem-7", "Biochemistry Analyzer", "RS-232 Serial • COM3 (Port 5001)"),
                        Triple("Sensa Core", "Electrolyte Analyzer (Na/K/Cl)", "RS-232 Serial • COM1 (Port 5002)"),
                        Triple("Finecare FIA", "Immunoassay (HbA1c/Thyroid/CRP)", "USB / ASTM Socket • Port 5003")
                    )

                    machines.forEach { (name, type, conn) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF0F4F8), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(type, fontSize = 11.sp, color = Color.DarkGray)
                                Text(conn, fontSize = 10.sp, color = Color.Gray)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFE8F5E9)
                            ) {
                                Text("🟢 ONLINE", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📠 Live ASTM/HL7 Transmission Feed", color = Color.Green, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        TextButton(onClick = {
                            val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                            astmLog += "\n[$timestamp] [REC] R|1|^^^HB|13.8|g/dL|12.0-16.0|N (Erba H360)"
                            astmLog += "\n[$timestamp] [REC] R|2|^^^RBS|108|mg/dL|70-140|N (Chem-7)"
                            Toast.makeText(context, "Simulated incoming ASTM packet from Erba H360 & Chem-7!", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("⚡ Test Interfacing Data Packet", fontSize = 11.sp, color = Color.Cyan)
                        }
                    }

                    Text(
                        text = astmLog,
                        color = Color.Green,
                        fontSize = 11.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("⚙️ Machine Interfacing Quick Actions", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Navy)
                    
                    Button(
                        onClick = {
                            Toast.makeText(context, "✅ Re-synchronized all lab equipment sockets on Ports 5000-5003", Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Navy)
                    ) {
                        Text("🔄 Re-Connect Analyzer Sockets & Ports")
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardContent(
    modifier: Modifier,
    selectedTab: String,
    patients: List<PatientEntity>,
    labTests: List<LabTestEntity>,
    testParameters: List<TestParameterEntity>,
    isAiAssistantEnabled: Boolean,
    onToggleAi: (Boolean) -> Unit,
    onRegister: () -> Unit,
    onTestEntry: () -> Unit,
    onReports: () -> Unit,
    onPhlebotomists: () -> Unit = {},
    onBookings: () -> Unit = {},
    onShareReport: (PatientEntity, List<LabTestEntity>, Boolean, Boolean) -> Unit,
    onOpenReport: (PatientEntity, List<LabTestEntity>, Boolean, Boolean) -> Unit,
    onPrintReport: (PatientEntity, List<LabTestEntity>, Boolean, Boolean) -> Unit,
    onEditReport: (PatientEntity) -> Unit,
    onDeletePatient: (PatientEntity) -> Unit,
    onDeleteTest: (LabTestEntity) -> Unit,
    onClearAllReports: () -> Unit,
    onArchiveOldData: () -> Unit,
    onCheckUpdate: () -> Unit,
    onLogout: () -> Unit,
    onApprovePatientTests: (PatientEntity) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showLinkWebDeviceDialog by remember { mutableStateOf(false) }
    var showChangePassDialog by remember { mutableStateOf(false) }
    var showPhlebManageDialog by remember { mutableStateOf(false) }
    var activeWebUrl by remember { mutableStateOf<String?>(null) }
    var activeWebTitle by remember { mutableStateOf("Surya Diagnostics Web Portal") }

    if (activeWebUrl != null) {
        InAppWebViewDialog(
            url = activeWebUrl!!,
            title = activeWebTitle,
            onDismiss = { activeWebUrl = null }
        )
    }

    var isAdminActiveState by remember {
        mutableStateOf(com.surya.diagnostics.admin.SuryaDeviceAdminReceiver.isAdminActive(context))
    }

    val adminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isAdminActiveState = com.surya.diagnostics.admin.SuryaDeviceAdminReceiver.isAdminActive(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                isAdminActiveState = com.surya.diagnostics.admin.SuryaDeviceAdminReceiver.isAdminActive(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isAiAssistantEnabled) {
        if (isAiAssistantEnabled) {
            val hasAudioPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            if (hasAudioPerm) {
                com.surya.diagnostics.ai.JarvisVoiceAssistant.startContinuousListening(
                    context = context,
                    onCommandRecognized = { spokenText ->
                        com.surya.diagnostics.ai.JarvisVoiceAssistant.handleContinuousVoiceCommand(
                            context = context,
                            spokenText = spokenText,
                            onPatientDetails = { _ -> onRegister() },
                            onOrderTests = { _ -> onRegister() },
                            onResultValues = { _ -> onTestEntry() },
                            onNavigate = { destination ->
                                when (destination) {
                                    "REGISTRATION" -> onRegister()
                                    "TEST_ENTRY" -> onTestEntry()
                                    "REPORTS" -> onReports()
                                }
                            }
                        )
                    }
                )
            }
        } else {
            com.surya.diagnostics.ai.JarvisVoiceAssistant.stopContinuousListening()
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                val spokenText = matches[0]
                Toast.makeText(context, "🎙️ SURYA Heard: \"$spokenText\"", Toast.LENGTH_LONG).show()

                val upperSpoken = spokenText.uppercase(Locale.getDefault())

                if (upperSpoken.contains("REGISTRATION") || upperSpoken.contains("NEW PATIENT") || upperSpoken.contains("SAMPLE")) {
                    com.surya.diagnostics.ai.JarvisVoiceAssistant.speak("Opening Patient Registration Boss")
                    onRegister()
                } else if (upperSpoken.contains("RESULT ENTRY") || upperSpoken.contains("TEST ENTRY") || upperSpoken.contains("ENTER VALUE")) {
                    com.surya.diagnostics.ai.JarvisVoiceAssistant.speak("Opening Test Result Entry Boss")
                    onTestEntry()
                } else if (upperSpoken.contains("REPORT") || upperSpoken.contains("APPROVAL") || upperSpoken.contains("DASHBOARD")) {
                    com.surya.diagnostics.ai.JarvisVoiceAssistant.speak("Opening Reports and Approvals Boss")
                    onReports()
                } else {
                    val foundTests = com.surya.diagnostics.ai.JarvisVoiceAssistant.parseVoiceCommandForTests(spokenText)
                    if (foundTests.isNotEmpty()) {
                        com.surya.diagnostics.ai.JarvisVoiceAssistant.speak("Boss, recognized ${foundTests.size} tests. Opening Registration.")
                        onRegister()
                    } else {
                        com.surya.diagnostics.ai.JarvisVoiceAssistant.speak("Executing voice command: $spokenText")
                    }
                }
            }
        }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            runCatching {
                voiceLauncher.launch(com.surya.diagnostics.ai.JarvisVoiceAssistant.createSpeechIntent())
            }
        }
    }

    if (showLinkWebDeviceDialog) {
        LinkWebDeviceDialog(onDismiss = { showLinkWebDeviceDialog = false })
    }

    if (showChangePassDialog) {
        ChangePasswordDialog(onDismiss = { showChangePassDialog = false })
    }

    if (showPhlebManageDialog) {
        ManagePhlebotomistsDialog(onDismiss = { showPhlebManageDialog = false })
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Image(
                        painter = painterResource(R.drawable.surya_logo),
                        contentDescription = "Surya Diagnostics logo",
                        modifier = Modifier
                            .height(70.dp)
                            .clickable { showLinkWebDeviceDialog = true },
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart
                    )
                    Text(
                        text = "Laboratory Information System • User: ${AuthManager.getUserId(context)}",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { showLinkWebDeviceDialog = true }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = {
                            activeWebTitle = "Surya Diagnostics Web Portal"
                            activeWebUrl = "https://suryadiagnostics-b490e.web.app/"
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("🌐 Web", fontSize = 10.sp)
                    }

                    OutlinedButton(
                        onClick = { showPhlebManageDialog = true },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("🚴 Phleb Staff", fontSize = 10.sp)
                    }

                    OutlinedButton(
                        onClick = { showChangePassDialog = true },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("🔑 Pass", fontSize = 10.sp)
                    }

                    OutlinedButton(
                        onClick = onCheckUpdate,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF2E7D32)),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("🚀 Update", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onLogout,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Logout", fontSize = 10.sp)
                    }
                }
            }
        }

        item {
            Text(
                text = selectedTab,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
        }

        when (selectedTab) {
            "Dashboard" -> {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isAiAssistantEnabled) Navy else Color(0xFFE0E0E0)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("🎙️", fontSize = 24.sp)
                                    Text(
                                        text = if (isAiAssistantEnabled) "SURYA AI Assistant: ON (Hands-Free)" else "SURYA AI Assistant: OFF",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAiAssistantEnabled) Color.White else Color.DarkGray,
                                        fontSize = 15.sp
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isAiAssistantEnabled) "ON" else "OFF",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAiAssistantEnabled) Color(0xFF66BB6A) else Color.Red
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Switch(
                                        checked = isAiAssistantEnabled,
                                        onCheckedChange = onToggleAi
                                    )
                                }
                            }

                            if (isAiAssistantEnabled) {
                                Text(
                                    text = "🎙️ Hands-Free Continuous Mode Active: Speak voice commands directly without tapping!",
                                    fontSize = 11.sp,
                                    color = Color.LightGray
                                )

                                Button(
                                    onClick = {
                                        val hasAudioPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED

                                        if (hasAudioPerm) {
                                            runCatching {
                                                voiceLauncher.launch(com.surya.diagnostics.ai.JarvisVoiceAssistant.createSpeechIntent("SURYA AI: Speak (e.g. 'Patient Hari Age 30', 'Add RBS, CBP')"))
                                            }.onFailure {
                                                Toast.makeText(context, "Voice recognition not supported on this device", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            audioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("🎙️ Speak Voice Command (SURYA AI)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            } else {
                                Text(
                                    text = "AI Voice Assistant is OFF. You can enter patient details and test reports manually below.",
                                    fontSize = 11.sp,
                                    color = Color.DarkGray
                                )
                            }
                        }
                    }
                }

                val pendingCount = labTests.count { !it.isApproved }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatCard(
                            title = "Total Patients",
                            value = patients.size.toString(),
                            modifier = Modifier.weight(1f)
                        )

                        StatCard(
                            title = "Total Tests",
                            value = labTests.size.toString(),
                            modifier = Modifier.weight(1f)
                        )

                        StatCard(
                            title = "Pending Approvals",
                            value = pendingCount.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Text(
                        text = "Work Flow Modules",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WorkFlowModuleCard(
                            title = "Sample Collection",
                            subtitle = "Patient Registration",
                            icon = "📋",
                            modifier = Modifier.weight(1f),
                            onClick = onRegister
                        )
                        WorkFlowModuleCard(
                            title = "Result Entry",
                            subtitle = "Test & Result Values",
                            icon = "🧪",
                            modifier = Modifier.weight(1f),
                            onClick = onTestEntry
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WorkFlowModuleCard(
                            title = "Result Approvals",
                            subtitle = "View & Print PDF",
                            icon = "📄",
                            modifier = Modifier.weight(1f),
                            onClick = onReports
                        )
                        WorkFlowModuleCard(
                            title = "Patient Dashboard",
                            subtitle = "Search Records",
                            icon = "👥",
                            modifier = Modifier.weight(1f),
                            onClick = onReports
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WorkFlowModuleCard(
                            title = "Phlebotomists Radar",
                            subtitle = "Live GPS Tracking",
                            icon = "🚴",
                            modifier = Modifier.weight(1f),
                            onClick = onPhlebotomists
                        )
                        WorkFlowModuleCard(
                            title = "Home Bookings",
                            subtitle = "Dispatch & Collection",
                            icon = "🏠",
                            modifier = Modifier.weight(1f),
                            onClick = onBookings
                        )
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isAdminActiveState) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isAdminActiveState) "🔒 Uninstall Protection: ACTIVE" else "⚠️ Uninstall Protection: INACTIVE",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (isAdminActiveState) Color(0xFF2E7D32) else Color(0xFFE65100)
                                    )
                                    Text(
                                        text = if (isAdminActiveState) "App is locked against uninstallation. Only phone factory reset can remove it."
                                               else "Activate Device Admin to lock & protect app from uninstallation.",
                                        fontSize = 11.sp,
                                        color = Color.DarkGray
                                    )
                                }

                                if (!isAdminActiveState) {
                                    Button(
                                        onClick = {
                                            val intent = Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                                putExtra(
                                                    android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                                                    com.surya.diagnostics.admin.SuryaDeviceAdminReceiver.getComponentName(context)
                                                )
                                                putExtra(
                                                    android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                                    "Enable Device Admin to lock & protect Surya Diagnostics from uninstallation."
                                                )
                                            }
                                            adminLauncher.launch(intent)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Navy)
                                    ) {
                                        Text("Activate Lock", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "Patients" -> {
                item {
                    ActionCard(
                        title = "➕ New Patient Registration",
                        onClick = onRegister
                    )
                }

                if (patients.isEmpty()) {
                    item {
                        Text(
                            text = "No patient records yet.",
                            color = Color.Gray
                        )
                    }
                } else {
                    val groupedPatients = patients.groupBy { it.umrNo.ifBlank { it.id.toString() } }
                    
                    items(groupedPatients.entries.toList(), key = { it.key }) { entry ->
                        val umrNo = entry.key
                        val visits = entry.value.sortedByDescending { it.registeredAt }
                        val latestPatientInfo = visits.first()
                        
                        var expanded by rememberSaveable { mutableStateOf(false) }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expanded = !expanded },
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = latestPatientInfo.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            color = Color(0xFF1E293B)
                                        )
                                        Text(
                                            text = "${latestPatientInfo.mobile} • UMR: $umrNo",
                                            color = Color.Gray,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "Total Visits: ${visits.size}",
                                            color = Color(0xFF2563EB),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = if (expanded) "▲" else "▼",
                                        color = Color.Gray,
                                        fontSize = 18.sp
                                    )
                                }

                                if (expanded) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                    Text("Visit History:", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                                    
                                    visits.forEach { visit ->
                                        val dateStr = SimpleDateFormat("dd MMM yy, hh:mm a", Locale.getDefault()).format(Date(visit.registeredAt))
                                        val billNo = if (visit.id in 63830000L until 90000000L) (visit.id + 27500000L).toString() else visit.id.toString()
                                        val visitTests = labTests.filter { it.patientId == visit.id }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("Bill: $billNo", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                                Text(dateStr, color = Color.Gray, fontSize = 12.sp)
                                            }
                                            Row {
                                                TextButton(onClick = {
                                                    onOpenReport(visit, visitTests, true, true)
                                                }) {
                                                    Text("📄 View PDF")
                                                }
                                                TextButton(onClick = { onEditReport(visit) }) {
                                                    Text("✏️ Edit")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "Reports" -> {
                item {
                    ReportsSection(
                        patients = patients,
                        labTests = labTests,
                        testParameters = testParameters,
                        onShareReport = onShareReport,
                        onOpenReport = onOpenReport,
                        onPrintReport = onPrintReport,
                        onEditReport = onEditReport,
                        onDeletePatient = onDeletePatient,
                        onDeleteTest = onDeleteTest,
                        onClearAllReports = onClearAllReports,
                        onArchiveOldData = onArchiveOldData,
                        onApprovePatientTests = onApprovePatientTests
                    )
                }
            }

            else -> Unit
        }

        item {
            Text(
                text = "Offline LIS • Local database active",
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun ReportsSection(
    patients: List<PatientEntity>,
    labTests: List<LabTestEntity>,
    testParameters: List<TestParameterEntity>,
    onShareReport: (PatientEntity, List<LabTestEntity>, Boolean, Boolean) -> Unit,
    onOpenReport: (PatientEntity, List<LabTestEntity>, Boolean, Boolean) -> Unit,
    onPrintReport: (PatientEntity, List<LabTestEntity>, Boolean, Boolean) -> Unit,
    onEditReport: (PatientEntity) -> Unit,
    onDeletePatient: (PatientEntity) -> Unit,
    onDeleteTest: (LabTestEntity) -> Unit,
    onClearAllReports: () -> Unit,
    onArchiveOldData: () -> Unit,
    onApprovePatientTests: (PatientEntity) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            BackupRestoreManager.restoreBackupFromInputStream(context, inputStream)
                        } ?: 0
                    }
                }.onSuccess { count ->
                    Toast.makeText(context, "Backup Restored! $count patient records recovered.", Toast.LENGTH_LONG).show()
                }.onFailure {
                    Toast.makeText(context, "Restore failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    var selectedPatientId by rememberSaveable { mutableStateOf<Long?>(null) }
    var patientMenuOpen by remember { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var reportDateText by rememberSaveable { mutableStateOf("") }
    var fromDateMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var toDateMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var withHeader by rememberSaveable { mutableStateOf(true) }

    var showDeletePatientDialog by remember { mutableStateOf(false) }
    var testToDelete by remember { mutableStateOf<LabTestEntity?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showPrintDialogMode by remember { mutableStateOf<String?>(null) }
    var showBillDialog by remember { mutableStateOf(false) }
    var showInAppQrScanner by remember { mutableStateOf(false) }
    var activeWebUrl by remember { mutableStateOf<String?>(null) }
    var activeWebTitle by remember { mutableStateOf("Surya Diagnostics Web Report") }

    if (activeWebUrl != null) {
        InAppWebViewDialog(
            url = activeWebUrl!!,
            title = activeWebTitle,
            onDismiss = { activeWebUrl = null }
        )
    }

    val filteredPatients = remember(patients, labTests, testParameters, searchText, reportDateText, fromDateMillis, toDateMillis) {
        patients.filter { option ->
            val optionTests = labTests.filter { it.patientId == option.id }
            val optionParameters = testParameters.filter { value ->
                optionTests.any { it.id == value.testId }
            }
            val lastEntryTime = optionParameters.maxOfOrNull { it.createdAt }
                ?: optionTests.maxOfOrNull { it.createdAt }
                ?: option.registeredAt

            val matchesSearch = searchText.isBlank() ||
                option.name.contains(searchText, ignoreCase = true) ||
                option.id.toString().contains(searchText) ||
                option.mobile.contains(searchText)

            val matchesQuickDate = reportDateText.isBlank() ||
                formatReportSearchDate(lastEntryTime).contains(reportDateText)

            val matchesFromDate = fromDateMillis?.let { lastEntryTime >= it } ?: true
            val matchesToDate = toDateMillis?.let { lastEntryTime <= it } ?: true

            matchesSearch && matchesQuickDate && matchesFromDate && matchesToDate
        }
    }

    LaunchedEffect(filteredPatients) {
        if (filteredPatients.none { it.id == selectedPatientId }) {
            selectedPatientId = filteredPatients.firstOrNull()?.id
        }
    }

    val patient = filteredPatients.firstOrNull { it.id == selectedPatientId }
    val tests = labTests.filter { it.patientId == selectedPatientId }

    if (showDeletePatientDialog && patient != null) {
        AlertDialog(
            onDismissRequest = { showDeletePatientDialog = false },
            title = { Text("Delete Report / Patient") },
            text = { Text("Are you sure you want to delete patient '${patient.name}' (#${patient.id}) and all their test reports?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePatient(patient)
                        showDeletePatientDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeletePatientDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (testToDelete != null) {
        AlertDialog(
            onDismissRequest = { testToDelete = null },
            title = { Text("Delete Test") },
            text = { Text("Are you sure you want to delete '${testToDelete?.testName}' from this report?") },
            confirmButton = {
                Button(
                    onClick = {
                        testToDelete?.let { onDeleteTest(it) }
                        testToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("Delete Test")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { testToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    var showArchiveDialog by remember { mutableStateOf(false) }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Clear All Old Reports") },
            text = { Text("Are you sure you want to delete ALL old patient records and reports? New patient IDs will start from 63830001.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllReports()
                        showClearAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearAllDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showArchiveDialog) {
        AlertDialog(
            onDismissRequest = { showArchiveDialog = false },
            title = { Text("Delete / Archive 2-Year Old Reports") },
            text = { Text("This will copy all patient records older than 2 years into a JSON backup file, upload it to your Google Drive, and DELETE them from this device to free up space. Proceed?") },
            confirmButton = {
                Button(
                    onClick = {
                        onArchiveOldData()
                        showArchiveDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B))
                ) {
                    Text("Archive & Delete (2 Years)")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showArchiveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (patients.isEmpty()) {
                Text("No patient records available.", color = Color.Gray)
                return@Column
            }

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search Report: Patient Name, ID or Mobile") },
                singleLine = true
            )

            val todayStr = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
            val yesterdayStr = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date(System.currentTimeMillis() - 86400000L))

            Text("📅 Date-Wise Report Filter:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Navy)

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = reportDateText.isBlank() && fromDateMillis == null && toDateMillis == null,
                    onClick = { 
                        reportDateText = ""
                        fromDateMillis = null
                        toDateMillis = null
                    },
                    label = { Text("All Dates") }
                )
                FilterChip(
                    selected = reportDateText == todayStr,
                    onClick = { 
                        reportDateText = todayStr
                        fromDateMillis = null
                        toDateMillis = null
                    },
                    label = { Text("Today ($todayStr)") }
                )
                FilterChip(
                    selected = reportDateText == yesterdayStr,
                    onClick = { 
                        reportDateText = yesterdayStr
                        fromDateMillis = null
                        toDateMillis = null
                    },
                    label = { Text("Yesterday") }
                )
                FilterChip(
                    selected = reportDateText.isNotBlank() && reportDateText != todayStr && reportDateText != yesterdayStr,
                    onClick = {
                        val cal = java.util.Calendar.getInstance()
                        android.app.DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val selectedDate = String.format(Locale.US, "%02d-%02d-%04d", dayOfMonth, month + 1, year)
                                reportDateText = selectedDate
                                fromDateMillis = null
                                toDateMillis = null
                            },
                            cal.get(java.util.Calendar.YEAR),
                            cal.get(java.util.Calendar.MONTH),
                            cal.get(java.util.Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    label = { Text(if (reportDateText.isBlank() || reportDateText == todayStr || reportDateText == yesterdayStr) "📅 Pick Single Date" else "📅 Date: $reportDateText") }
                )
                FilterChip(
                    selected = fromDateMillis != null,
                    onClick = {
                        val cal = java.util.Calendar.getInstance()
                        android.app.DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val selectedCal = java.util.Calendar.getInstance().apply {
                                    set(year, month, dayOfMonth, 0, 0, 0)
                                }
                                fromDateMillis = selectedCal.timeInMillis
                                reportDateText = "" // clear single date filter
                            },
                            cal.get(java.util.Calendar.YEAR),
                            cal.get(java.util.Calendar.MONTH),
                            cal.get(java.util.Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    label = { Text(fromDateMillis?.let { "📅 From: ${SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date(it))}" } ?: "📅 From Date") }
                )
                FilterChip(
                    selected = toDateMillis != null,
                    onClick = {
                        val cal = java.util.Calendar.getInstance()
                        android.app.DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                val selectedCal = java.util.Calendar.getInstance().apply {
                                    set(year, month, dayOfMonth, 23, 59, 59)
                                    set(java.util.Calendar.MILLISECOND, 999)
                                }
                                toDateMillis = selectedCal.timeInMillis
                                reportDateText = "" // clear single date filter
                            },
                            cal.get(java.util.Calendar.YEAR),
                            cal.get(java.util.Calendar.MONTH),
                            cal.get(java.util.Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    label = { Text(toDateMillis?.let { "📅 To: ${SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date(it))}" } ?: "📅 To Date") }
                )
            }

            var driveEmail by rememberSaveable { mutableStateOf(AutoSyncManager.getTargetEmail(context)) }

            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = ScreenBackground),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "☁️ Google Drive & Auto-Sync Backup",
                        fontWeight = FontWeight.Bold,
                        color = Navy,
                        fontSize = 14.sp
                    )

                    OutlinedTextField(
                        value = driveEmail,
                        onValueChange = {
                            driveEmail = it
                            AutoSyncManager.setTargetEmail(context, it)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Backup Email / Google Drive Account") },
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { AutoSyncManager.sendAllReportsViaEmailOrDrive(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sync PDFs", fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        withContext(Dispatchers.IO) {
                                            BackupRestoreManager.exportBackup(context)
                                        }
                                    }.onSuccess { backupFile ->
                                        BackupRestoreManager.shareBackupToGoogleDrive(context, backupFile)
                                    }.onFailure {
                                        Toast.makeText(context, "Backup failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("💾 Export", fontSize = 11.sp)
                        }

                        OutlinedButton(
                            onClick = { restoreLauncher.launch("*/*") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("📥 Restore", fontSize = 11.sp)
                        }
                    }

                    Text(
                        text = "• Automatically detects Net ON status for Google Drive sync (${driveEmail}).\n• Export Backup to Google Drive to restore on any new mobile in future.",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = withHeader,
                    onCheckedChange = { withHeader = it }
                )
                Spacer(Modifier.width(10.dp))
                Text(if (withHeader) "With Header PDF" else "Without Header PDF")
            }

            if (filteredPatients.isEmpty()) {
                Text("No reports match this search.", color = Color.Gray)
                return@Column
            }

            Box {
                OutlinedButton(
                    onClick = { patientMenuOpen = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = patient?.let { "Patient: #${it.id} • ${it.name}" }
                            ?: "Select patient",
                        modifier = Modifier.weight(1f)
                    )
                    Text("Change")
                }

                DropdownMenu(
                    expanded = patientMenuOpen,
                    onDismissRequest = { patientMenuOpen = false }
                ) {
                    filteredPatients.forEach { option ->
                        DropdownMenuItem(
                            text = { Text("#${option.id} • ${option.name}") },
                            onClick = {
                                selectedPatientId = option.id
                                patientMenuOpen = false
                            }
                        )
                    }
                }
            }

            if (patient != null) {
                val isReportApproved = tests.isNotEmpty() && tests.all { it.isApproved }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SURYA DIAGNOSTICS", fontWeight = FontWeight.Bold, color = Navy)
                        Text("Laboratory Report", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }

                    Row {
                        OutlinedButton(onClick = { onEditReport(patient) }) {
                            Text("Edit / Add Tests", fontSize = 11.sp)
                        }
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = { showDeletePatientDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                        ) {
                            Text("Delete Report", fontSize = 11.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusText = if (tests.isEmpty()) "⚪ No Tests Added" else if (isReportApproved) "🔵 APPROVED & VERIFIED" else "🟡 PENDING APPROVAL"
                    val statusColor = if (tests.isEmpty()) Color.Gray else if (isReportApproved) Color(0xFF1976D2) else Color(0xFFE65100)
                    
                    Text(
                        text = "Status: $statusText",
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        fontSize = 13.sp
                    )

                    Button(
                        onClick = { onApprovePatientTests(patient) },
                        enabled = tests.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
                    ) {
                        Text("✅ Approve Results", fontSize = 11.sp)
                    }
                }

                Text("Patient: ${patient.name}  •  ID: ${patient.id}", fontWeight = FontWeight.Bold, color = Navy)
                Text("Age: ${patient.age}  •  Gender: ${patient.gender}", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                HorizontalDivider()

                if (tests.isEmpty()) {
                    Text("No tests or result values have been added for this patient.", color = Color.Gray)
                } else {
                    tests.forEach { test ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(test.testName, fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (test.isApproved) "[Approved]" else "[Pending]",
                                    fontSize = 11.sp,
                                    color = if (test.isApproved) Color(0xFF1976D2) else Color(0xFFE65100)
                                )
                            }
                            TextButton(onClick = { testToDelete = test }) {
                                Text("Delete Test", color = Color.Red, fontSize = 11.sp)
                            }
                        }

                        val values = testParameters.filter { it.testId == test.id }
                        if (values.isEmpty()) {
                            Text("No values entered", color = Color.Gray, fontSize = 13.sp)
                        } else {
                            values.forEach { value ->
                                Text(
                                    buildString {
                                        append("${value.parameterName}: ${value.resultValue}")
                                        if (value.unit.isNotBlank()) append(" ${value.unit}")
                                        if (value.referenceRange.isNotBlank()) {
                                            append("  (Range: ${value.referenceRange})")
                                        }
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }

                if (!isReportApproved && tests.isNotEmpty()) {
                    Text(
                        text = "🔒 Result Approval Pending by Pathologist. Click 'Approve Results' above to unlock PDF Printing & Sharing.",
                        fontSize = 12.sp,
                        color = Color(0xFFE65100),
                        fontWeight = FontWeight.Bold
                    )
                }

                val aiSummaryNote = remember(patient, tests, testParameters) {
                    val patientSpecificParams = testParameters.filter { param -> tests.any { it.id == param.testId } }
                    generateAiResultInterpretation(patientSpecificParams)
                }

                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("🤖 AI Diagnostic Clinical Summary Assistant", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), fontSize = 13.sp)
                        Text(aiSummaryNote, fontSize = 12.sp, color = Color.DarkGray)
                    }
                }

                if (showPrintDialogMode != null) {
                    ResultEntryReportPrintDialog(
                        patient = patient,
                        tests = tests,
                        onDismiss = { showPrintDialogMode = null },
                        onConfirmPrint = { selectedTestsToPrint, withHeaderOption, withWatermarkOption ->
                            when (showPrintDialogMode) {
                                "SHARE" -> onShareReport(patient, selectedTestsToPrint, withHeaderOption, withWatermarkOption)
                                "VIEW" -> onOpenReport(patient, selectedTestsToPrint, withHeaderOption, withWatermarkOption)
                                "PRINT" -> onPrintReport(patient, selectedTestsToPrint, withHeaderOption, withWatermarkOption)
                            }
                        }
                    )
                }

                if (showBillDialog) {
                    PatientBillDialog(
                        patient = patient,
                        tests = tests,
                        onDismiss = { showBillDialog = false },
                        onConfirmBill = { testPrices, discount, mode ->
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        createPatientBillPdf(context, patient, tests, testPrices, discount, mode)
                                    }
                                }.onSuccess { billFile -> viewPdf(context, billFile) }
                                    .onFailure { Toast.makeText(context, "Could not create Bill PDF: ${it.message}", Toast.LENGTH_SHORT).show() }
                            }
                        }
                    )
                }

                if (showInAppQrScanner) {
                    InAppQrReportScannerDialog(
                        patients = patients,
                        labTests = labTests,
                        testParameters = testParameters,
                        onDismiss = { showInAppQrScanner = false },
                        onOpenPdfReport = { pdfFile -> viewPdf(context, pdfFile) }
                    )
                }

                Button(
                    onClick = { showInAppQrScanner = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("📷 Scan / Load Report QR Code (In-App PDF View)", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { showBillDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Navy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🧾 Generate Patient Cash Bill & Receipt", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val patientToken = java.util.UUID.nameUUIDFromBytes("${patient.id}_${patient.registeredAt}".toByteArray()).toString().take(12)
                        val webLink = "https://suryadiagnostics-b490e.web.app/report.html?id=${patient.id}&token=$patientToken"
                        com.surya.diagnostics.sync.FirebaseReportManager.syncReportToFirestore(context, patient, tests, testParameters)
                        activeWebTitle = "Live Web Report • #${patient.id}"
                        activeWebUrl = webLink
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0288D1)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🌐 Open Live Web Report", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        sharePdfToWhatsApp(context, patient, tests, testParameters)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("💬 Share Report via WhatsApp", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { showPrintDialogMode = "SHARE" },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Generate PDF & Share")
                }

                OutlinedButton(
                    onClick = { showPrintDialogMode = "VIEW" },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("👁️ View PDF Report")
                }

                OutlinedButton(
                    onClick = { showPrintDialogMode = "PRINT" },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🖨️ Print PDF Report")
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = { showArchiveDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🧹 Delete / Archive 2-Year Old Reports", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ChangePasswordDialog(
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var currentPassInput by rememberSaveable { mutableStateOf("") }
    var newUserIdInput by rememberSaveable { mutableStateOf(AuthManager.getUserId(context)) }
    var newPassInput by rememberSaveable { mutableStateOf("") }
    var confirmPassInput by rememberSaveable { mutableStateOf("") }
    var phlebUserIdInput by rememberSaveable { mutableStateOf(AuthManager.getPhlebotomistUserId(context)) }
    var phlebPassInput by rememberSaveable { mutableStateOf(AuthManager.getPhlebotomistPassword(context)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("🔑 Change User IDs & Passwords", fontWeight = FontWeight.Bold, color = Navy, fontSize = 17.sp)
                Text("Manage Admin & Phlebotomist Login Credentials", fontSize = 12.sp, color = Color.Gray)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("👨‍🔬 Lab Admin Credentials", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Navy)

                OutlinedTextField(
                    value = currentPassInput,
                    onValueChange = {
                        currentPassInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Current Admin Password *") },
                    placeholder = { Text("Enter current password to verify") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )

                OutlinedTextField(
                    value = newUserIdInput,
                    onValueChange = {
                        newUserIdInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Admin User ID") },
                    placeholder = { Text("Enter Admin User ID") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = newPassInput,
                    onValueChange = {
                        newPassInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("New Admin Password (Optional)") },
                    placeholder = { Text("Leave blank to keep current") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )

                OutlinedTextField(
                    value = confirmPassInput,
                    onValueChange = {
                        confirmPassInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Confirm New Admin Password") },
                    placeholder = { Text("Re-enter new password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )

                HorizontalDivider()
                Text("🚴 Phlebotomist (Collector) Credentials", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Navy)

                OutlinedTextField(
                    value = phlebUserIdInput,
                    onValueChange = {
                        phlebUserIdInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Phlebotomist User ID *") },
                    placeholder = { Text("Enter User ID") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = phlebPassInput,
                    onValueChange = {
                        phlebPassInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Phlebotomist Password *") },
                    placeholder = { Text("Enter Password") },
                    singleLine = true
                )

                errorMessage?.let { msg ->
                    Text(msg, color = Color.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val validCurrent = AuthManager.getPassword(context)
                        if (currentPassInput.trim() != validCurrent) {
                            errorMessage = "Current Admin Password is incorrect!"
                            return@Button
                        }

                        val finalUser = newUserIdInput.trim().ifBlank { AuthManager.getUserId(context) }
                        val finalPass = if (newPassInput.isNotBlank()) {
                            if (newPassInput.trim() != confirmPassInput.trim()) {
                                errorMessage = "New Admin Passwords do not match!"
                                return@Button
                            }
                            newPassInput.trim()
                        } else {
                            AuthManager.getPassword(context)
                        }

                        val finalPhlebUser = phlebUserIdInput.trim().ifBlank { "1996" }
                        val finalPhlebPass = phlebPassInput.trim().ifBlank { "2001" }

                        AuthManager.updateCredentials(context, finalUser, finalPass)
                        AuthManager.updatePhlebotomistCredentials(context, finalPhlebUser, finalPhlebPass)

                        // Sync new credentials to Cloud Firestore for Web Admin Portal
                        scope.launch(Dispatchers.IO) {
                            runCatching {
                                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                db.collection("system_config").document("admin_credentials").set(
                                    mapOf(
                                        "userId" to finalUser,
                                        "password" to finalPass,
                                        "phlebUserId" to finalPhlebUser,
                                        "phlebPassword" to finalPhlebPass,
                                        "updatedAt" to System.currentTimeMillis()
                                    )
                                )
                            }
                        }

                        Toast.makeText(context, "✅ Credentials Saved! Phlebotomist: $finalPhlebUser / $finalPhlebPass", Toast.LENGTH_LONG).show()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Navy),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("🔑 Save Credentials & Sync", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun EmbeddedLiveTrackerMap(
    phlebName: String,
    lat: Double,
    lng: Double,
    patientName: String = "",
    patientLat: Double? = null,
    patientLng: Double? = null
) {
    val htmlContent = remember(phlebName, lat, lng, patientName, patientLat, patientLng) {
        val pLatStr = patientLat?.toString() ?: "null"
        val pLngStr = patientLng?.toString() ?: "null"
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
            <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
            <style>
                html, body, #map { width: 100%; height: 100%; margin: 0; padding: 0; background: #f5f5f5; }
                .bike-icon-box { font-size: 28px; text-align: center; filter: drop-shadow(0px 3px 3px rgba(0,0,0,0.4)); }
                .home-icon-box { font-size: 28px; text-align: center; filter: drop-shadow(0px 3px 3px rgba(0,0,0,0.4)); }
                .leaflet-control-attribution { display: none !important; }
            </style>
        </head>
        <body>
            <div id="map"></div>
            <script>
                var map = L.map('map', { zoomControl: false }).setView([$lat, $lng], 15);
                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19 }).addTo(map);

                var bikeIcon = L.divIcon({
                    html: '<div class="bike-icon-box">🚴</div>',
                    iconSize: [36, 36],
                    iconAnchor: [18, 18],
                    className: 'custom-bike-container'
                });

                var bikeMarker = L.marker([$lat, $lng], {icon: bikeIcon}).addTo(map)
                    .bindPopup("<b>🚴 $phlebName</b><br>Live Moving GPS").openPopup();

                var pLat = $pLatStr;
                var pLng = $pLngStr;
                if (pLat && pLng) {
                    var homeIcon = L.divIcon({
                        html: '<div class="home-icon-box">🏠</div>',
                        iconSize: [36, 36],
                        iconAnchor: [18, 18],
                        className: 'custom-home-container'
                    });
                    var homeMarker = L.marker([pLat, pLng], {icon: homeIcon}).addTo(map)
                        .bindPopup("<b>🏠 $patientName</b><br>Sample Collection Site");
                    
                    var bounds = L.latLngBounds([[$lat, $lng], [pLat, pLng]]);
                    map.fitBounds(bounds, {padding: [40, 40]});
                    L.polyline([[$lat, $lng], [pLat, pLng]], {color: '#1565C0', weight: 4, dashArray: '6, 8'}).addTo(map);
                }
            </script>
        </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        factory = { ctx ->
            android.webkit.WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                webViewClient = android.webkit.WebViewClient()
                loadDataWithBaseURL("https://openstreetmap.org", htmlContent, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL("https://openstreetmap.org", htmlContent, "text/html", "UTF-8", null)
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFFE0E0E0), RoundedCornerShape(12.dp))
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPhlebotomistsLiveMapScreen(
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var phlebList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var activeAssignments by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showManageDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("phlebotomist_users")
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null) {
                    isLoading = false
                    return@addSnapshotListener
                }
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.data?.plus("id" to doc.id)
                }
                phlebList = list
                isLoading = false
            }

        com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("home_sample_requests")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val list = snapshot.documents.mapNotNull { doc ->
                        doc.data?.plus("id" to doc.id)
                    }
                    activeAssignments = list
                }
            }
    }

    if (showManageDialog) {
        ManagePhlebotomistsDialog(onDismiss = { showManageDialog = false })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Navy),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("🚴 Phlebotomists Live Radar", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    Text("Real-Time GPS Location & Staff Roster", fontSize = 11.sp, color = Color.LightGray)
                }
                Button(
                    onClick = { showManageDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("➕ Roster", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Navy)
            }
        } else if (phlebList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No phlebotomist staff registered.", color = Color.Gray)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(phlebList) { item ->
                    val name = item["name"]?.toString() ?: item["userId"]?.toString() ?: "Phlebotomist"
                    val uid = item["userId"]?.toString() ?: ""
                    val pass = item["password"]?.toString() ?: ""
                    val mobile = item["mobile"]?.toString() ?: ""
                    val lat = (item["lastLat"] as? Number)?.toDouble()
                    val lng = (item["lastLng"] as? Number)?.toDouble()
                    val lastTime = (item["lastLocationTime"] as? Number)?.toLong() ?: 0L
                    val statusStr = item["status"]?.toString() ?: "ACTIVE"

                    val isOnline = statusStr.equals("ACTIVE", ignoreCase = true) || (lastTime > 0 && (System.currentTimeMillis() - lastTime) < 24 * 60 * 60 * 1000L)

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp).fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("🚴 $name", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Navy)
                                    Text("User ID: $uid  |  PIN: $pass", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold)
                                    if (mobile.isNotBlank() && mobile != "-") {
                                        Text("📞 Mobile: $mobile", fontSize = 11.sp, color = Color.DarkGray)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isOnline) Color(0xFFE8F5E9) else Color(0xFFF5F5F5)
                                ) {
                                    Text(
                                        text = if (isOnline) "🟢 ONLINE" else "⚪ OFFLINE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOnline) Color(0xFF2E7D32) else Color.Gray,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val currentTask = activeAssignments.firstOrNull { b ->
                                val bStatus = b["status"]?.toString() ?: ""
                                val bPhleb = b["acceptedPhlebName"]?.toString() ?: ""
                                bStatus == "ACCEPTED" && (bPhleb.contains(uid, ignoreCase = true) || (name.isNotBlank() && bPhleb.contains(name, ignoreCase = true)))
                            }

                            if (currentTask != null) {
                                val taskBookingId = currentTask["id"]?.toString() ?: currentTask["bookingId"]?.toString() ?: ""
                                val taskPatientName = currentTask["name"]?.toString() ?: "Patient"
                                val taskAddress = currentTask["address"]?.toString() ?: ""

                                Spacer(Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFE3F2FD),
                                    border = BorderStroke(1.dp, Color(0xFF90CAF9)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text("🛵 ACCEPTED & ON WAY TO TASK: #$taskBookingId ($taskPatientName)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF0D47A1))
                                        Text("📍 Patient Address: $taskAddress", fontSize = 10.sp, color = Color(0xFF1565C0))
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            if (lat != null && lng != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFE0F2F1),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp).fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("📍 LIVE GPS LOCATION:", fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color(0xFF004D40))
                                            Text("${String.format(Locale.US, "%.4f", lat)}, ${String.format(Locale.US, "%.4f", lng)}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00695C))
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Button(
                                                onClick = {
                                                    val mapIntent = Intent(Intent.ACTION_VIEW, "https://www.google.com/maps?q=$lat,$lng".toUri())
                                                    context.startActivity(mapIntent)
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Navy),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("🗺️ Map", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }

                                            if (mobile.isNotBlank() && mobile != "-") {
                                                IconButton(
                                                    onClick = {
                                                        val dialIntent = Intent(Intent.ACTION_DIAL, "tel:$mobile".toUri())
                                                        context.startActivity(dialIntent)
                                                    }
                                                ) {
                                                    Text("📞", fontSize = 16.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFFFF3E0),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("📍 GPS Location not received yet. Staff needs to log in on mobile app.", fontSize = 10.sp, color = Color(0xFFE65100), modifier = Modifier.padding(6.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManagePhlebotomistsDialog(
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var phlebList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<Map<String, Any>?>(null) }

    var nameInput by remember { mutableStateOf("") }
    var userIdInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var mobileInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun fetchPhlebs() {
        isLoading = true
        com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("phlebotomist_users")
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null) {
                    isLoading = false
                    return@addSnapshotListener
                }
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.data?.plus("id" to doc.id)
                }
                if (list.isEmpty()) {
                    val defaultPhleb = mapOf(
                        "id" to "1996",
                        "name" to "Default Phlebotomist",
                        "userId" to "1996",
                        "password" to "2001",
                        "mobile" to "6383456268",
                        "status" to "ACTIVE"
                    )
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection("phlebotomist_users")
                        .document("1996")
                        .set(defaultPhleb)
                } else {
                    phlebList = list
                    isLoading = false
                }
            }
    }

    LaunchedEffect(Unit) {
        fetchPhlebs()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("🚴 Phlebotomists Staff Roster", fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp)
                    Text("Total Registered Staff: ${phlebList.size}", fontSize = 12.sp, color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        nameInput = ""
                        userIdInput = ""
                        passInput = ""
                        mobileInput = ""
                        editingUser = null
                        showAddDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("➕ Add New", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        text = {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Navy)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(phlebList) { item ->
                        val id = item["id"]?.toString() ?: ""
                        val name = item["name"]?.toString() ?: item["userId"]?.toString() ?: "Phlebotomist"
                        val uid = item["userId"]?.toString() ?: id
                        val pass = item["password"]?.toString() ?: "2001"
                        val mobile = item["mobile"]?.toString() ?: "-"
                        val lat = (item["lastLat"] as? Number)?.toDouble()
                        val lng = (item["lastLng"] as? Number)?.toDouble()

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp).fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("🚴 $name", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Navy)
                                        Text("User ID: $uid  |  Password: $pass", fontSize = 11.sp, color = Color.DarkGray, fontWeight = FontWeight.SemiBold)
                                        if (mobile.isNotBlank() && mobile != "-") {
                                            Text("📞 Mobile: $mobile", fontSize = 10.sp, color = Color.Gray)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                editingUser = item
                                                nameInput = name
                                                userIdInput = uid
                                                passInput = pass
                                                mobileInput = mobile
                                                showAddDialog = true
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("✏️ Edit", fontSize = 10.sp)
                                        }
                                        IconButton(
                                            onClick = {
                                                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                                    .collection("phlebotomist_users")
                                                    .document(id)
                                                    .delete()
                                            }
                                        ) {
                                            Text("🗑️", fontSize = 12.sp)
                                        }
                                    }
                                }

                                if (lat != null && lng != null) {
                                    Spacer(Modifier.height(4.dp))
                                    HorizontalDivider()
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "🟢 Live Location: ${String.format(Locale.US, "%.4f", lat)}, ${String.format(Locale.US, "%.4f", lng)}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2E7D32)
                                        )
                                        TextButton(
                                            onClick = {
                                                val mapIntent = Intent(Intent.ACTION_VIEW, "https://www.google.com/maps?q=$lat,$lng".toUri())
                                                context.startActivity(mapIntent)
                                            },
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                        ) {
                                            Text("🗺️ Track on Map", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Navy)
                                        }
                                    }
                                } else {
                                    Text("📍 GPS Location: Not active yet", fontSize = 10.sp, color = Color.Gray, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Color.Gray)
            }
        }
    )

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(if (editingUser != null) "✏️ Edit / Replace Phlebotomist" else "➕ Add New Phlebotomist", fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Phlebotomist Name *") },
                        placeholder = { Text("e.g. K. Ramesh") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = userIdInput,
                        onValueChange = { userIdInput = it },
                        label = { Text("User ID (Login ID) *") },
                        placeholder = { Text("Enter User ID") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it },
                        label = { Text("Password / PIN *") },
                        placeholder = { Text("Enter Password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mobileInput,
                        onValueChange = { mobileInput = it },
                        label = { Text("Mobile Number (Optional)") },
                        placeholder = { Text("e.g. 9876543210") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    errorMessage?.let { msg ->
                        Text(msg, color = Color.Red, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalName = nameInput.trim()
                        val finalUid = userIdInput.trim()
                        val finalPass = passInput.trim()
                        val finalMobile = mobileInput.trim()

                        if (finalName.isBlank() || finalUid.isBlank() || finalPass.isBlank()) {
                            errorMessage = "Name, User ID & Password are required!"
                            return@Button
                        }

                        val docId = editingUser?.get("id")?.toString() ?: finalUid
                        val data = mapOf(
                            "name" to finalName,
                            "userId" to finalUid,
                            "password" to finalPass,
                            "mobile" to finalMobile,
                            "status" to "ACTIVE",
                            "updatedAt" to System.currentTimeMillis()
                        )

                        AuthManager.updatePhlebotomistCredentials(context, finalUid, finalPass)

                        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection("phlebotomist_users")
                            .document(docId)
                            .set(data)
                            .addOnSuccessListener {
                                Toast.makeText(context, "Staff details saved successfully!", Toast.LENGTH_SHORT).show()
                                showAddDialog = false
                            }
                            .addOnFailureListener { e ->
                                errorMessage = "Failed to save: ${e.message}"
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Navy)
                ) {
                    Text("Save Staff Credentials", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel", color = Color.Gray)
                }
            }
        )
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun LinkWebDeviceDialog(
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var isScanned by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(
                        painter = painterResource(R.drawable.surya_logo),
                        contentDescription = "Logo",
                        modifier = Modifier.size(36.dp),
                        contentScale = ContentScale.Fit
                    )
                    Text("📷 Scan QR Code to Link Web", fontWeight = FontWeight.Bold, color = Navy, fontSize = 17.sp)
                }
                Text("Point camera at computer browser screen QR Code", fontSize = 12.sp, color = Color.Gray)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(290.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (hasCameraPermission) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                            cameraProviderFuture.addListener({
                                val cameraProvider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }

                                val barcodeScanner = BarcodeScanning.getClient()
                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                imageAnalysis.setAnalyzer(Executors.newSingleThreadExecutor()) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null && !isScanned) {
                                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                        barcodeScanner.process(image)
                                            .addOnSuccessListener { barcodes ->
                                                for (barcode in barcodes) {
                                                    val rawValue = barcode.rawValue
                                                    if (!rawValue.isNullOrBlank() && !isScanned) {
                                                        isScanned = true
                                                        val trimmed = rawValue.trim()
                                                        scope.launch(Dispatchers.IO) {
                                                            runCatching {
                                                                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                                                db.collection("system_config").document("admin_otp").set(
                                                                    mapOf(
                                                                        "status" to "VERIFIED_SUCCESS",
                                                                        "otp" to trimmed,
                                                                        "requestedBy" to "MOBILE_APP",
                                                                        "timestamp" to System.currentTimeMillis()
                                                                    )
                                                                )
                                                            }
                                                        }
                                                        Toast.makeText(context, "✅ Web Device Linked Successfully!", Toast.LENGTH_LONG).show()
                                                        onDismiss()
                                                        break
                                                    }
                                                }
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }
                                    } else {
                                        imageProxy.close()
                                    }
                                }

                                try {
                                    cameraProvider.unbindAll()
                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageAnalysis
                                    )
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }, ContextCompat.getMainExecutor(ctx))

                            previewView
                        },
                        modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Text("📷 Camera permission required to scan QR Code.", color = Color.Red, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Grant Camera Permission")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { openWebUrl(context, "https://suryadiagnostics-b490e.web.app/") },
                colors = ButtonDefaults.buttonColors(containerColor = Navy)
            ) {
                Text("🌐 Open Web Portal", fontSize = 12.sp)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun InAppQrReportScannerDialog(
    patients: List<PatientEntity>,
    labTests: List<LabTestEntity>,
    testParameters: List<TestParameterEntity>,
    onDismiss: () -> Unit,
    onOpenPdfReport: (File) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var scanInput by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("📷 In-App QR Report Scanner & Viewer", fontWeight = FontWeight.Bold, color = Navy, fontSize = 17.sp)
                Text("Scan or Enter Patient ID / QR Code Link to load PDF directly", fontSize = 12.sp, color = Color.Gray)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = scanInput,
                    onValueChange = {
                        scanInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Patient ID or QR Code Text *") },
                    placeholder = { Text("e.g. 63830001 or paste QR link") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                errorMessage?.let { msg ->
                    Text(msg, color = Color.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val inputTrimmed = scanInput.trim()
                        if (inputTrimmed.startsWith("http://", ignoreCase = true) || 
                            inputTrimmed.startsWith("https://", ignoreCase = true) || 
                            inputTrimmed.contains(".web.app", ignoreCase = true) ||
                            inputTrimmed.contains("suryadiagnostics", ignoreCase = true)) {
                            val targetUrl = if (!inputTrimmed.startsWith("http", ignoreCase = true)) "https://$inputTrimmed" else inputTrimmed
                            openWebUrl(context, targetUrl)
                            Toast.makeText(context, "🌐 Opening Web Link in Browser...", Toast.LENGTH_SHORT).show()
                            onDismiss()
                            return@Button
                        }

                        if (inputTrimmed.contains("QR_LINK_") || inputTrimmed.startsWith("QR_")) {
                            scope.launch(Dispatchers.IO) {
                                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                db.collection("system_config").document("admin_otp").set(
                                    mapOf(
                                        "status" to "VERIFIED_SUCCESS",
                                        "otp" to inputTrimmed,
                                        "timestamp" to System.currentTimeMillis()
                                    )
                                )
                            }
                            Toast.makeText(context, "✅ Web Device Linked Successfully!", Toast.LENGTH_LONG).show()
                            onDismiss()
                            return@Button
                        }

                        val numberPattern = Regex("\\b\\d{8}\\b|\\b\\d{4,8}\\b")
                        val matchedId = numberPattern.find(scanInput)?.value?.toLongOrNull()

                        val matchedPatient = patients.firstOrNull { it.id == matchedId }
                        if (matchedPatient != null) {
                            val patientTests = labTests.filter { it.patientId == matchedPatient.id }
                            val patientParams = testParameters.filter { param -> patientTests.any { it.id == param.testId } }
                            val pdfFile = createPatientReportPdf(context, matchedPatient, patientTests, patientParams, withHeader = true, withWatermark = true)
                            Toast.makeText(context, "✅ Report Loaded for ${matchedPatient.name} (#${matchedPatient.id})!", Toast.LENGTH_SHORT).show()
                            onOpenPdfReport(pdfFile)
                            onDismiss()
                        } else {
                            errorMessage = "No matching patient report found for ID/QR Code '$scanInput'!"
                        }
                    },
                    enabled = scanInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("🔍 Load & View PDF Report", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
@Composable
fun InAppWebViewDialog(
    url: String,
    title: String = "Surya LIS Web Portal",
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<android.webkit.WebView?>(null) }
    var currentUrlState by remember(url) { mutableStateOf(url) }
    var hasErrorState by remember { mutableStateOf(false) }
    var errorMessageState by remember { mutableStateOf<String?>(null) }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Navy)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentUrlState,
                            color = Color.LightGray,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    Row {
                        IconButton(onClick = {
                            hasErrorState = false
                            webViewRef?.reload()
                        }) {
                            Text("🔄", fontSize = 16.sp)
                        }
                        IconButton(onClick = { openWebUrl(context, currentUrlState) }) {
                            Text("↗️", fontSize = 16.sp)
                        }
                        IconButton(onClick = onDismiss) {
                            Text("❌", fontSize = 16.sp)
                        }
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF1E88E5)
                    )
                }

                if (hasErrorState) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("🌐 Web Page Connection Error", fontWeight = FontWeight.Bold, color = Navy, fontSize = 16.sp)
                                Text(
                                    errorMessageState ?: "Could not connect to $currentUrlState. Please check internet connection.",
                                    fontSize = 12.sp,
                                    color = Color.DarkGray
                                )

                                Button(
                                    onClick = {
                                        hasErrorState = false
                                        val altUrl = if (currentUrlState.contains("suryadiagnostics-b490e.web.app")) {
                                            currentUrlState.replace("suryadiagnostics-b490e.web.app", "suryadiagnostics-b490e.firebaseapp.com")
                                        } else {
                                            "https://suryadiagnostics-b490e.web.app/"
                                        }
                                        currentUrlState = altUrl
                                        webViewRef?.loadUrl(altUrl)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Navy),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("🔄 Try Alternative Firebase Domain", fontSize = 12.sp)
                                }

                                OutlinedButton(
                                    onClick = { openWebUrl(context, currentUrlState) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("↗️ Open in Chrome Browser")
                                }
                            }
                        }
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            android.webkit.WebView(ctx).apply {
                                webViewRef = this
                                layoutParams = android.view.ViewGroup.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = true
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.allowFileAccess = true
                                settings.allowContentAccess = true
                                settings.setSupportZoom(true)
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                settings.userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

                                webViewClient = object : android.webkit.WebViewClient() {
                                    override fun onPageStarted(view: android.webkit.WebView?, u: String?, favicon: Bitmap?) {
                                        isLoading = true
                                        hasErrorState = false
                                    }

                                    override fun onPageFinished(view: android.webkit.WebView?, u: String?) {
                                        isLoading = false
                                    }

                                    override fun shouldOverrideUrlLoading(view: android.webkit.WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                                        val navUrl = request?.url?.toString() ?: return false
                                        if (navUrl.startsWith("http://") || navUrl.startsWith("https://")) {
                                            view?.loadUrl(navUrl)
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onReceivedSslError(
                                        view: android.webkit.WebView?,
                                        handler: android.webkit.SslErrorHandler?,
                                        error: android.net.http.SslError?
                                    ) {
                                        handler?.cancel()
                                    }

                                    override fun onReceivedError(
                                        view: android.webkit.WebView?,
                                        request: android.webkit.WebResourceRequest?,
                                        error: android.webkit.WebResourceError?
                                    ) {
                                        if (request?.isForMainFrame == true) {
                                            isLoading = false
                                            hasErrorState = true
                                            errorMessageState = error?.description?.toString() ?: "Network Connection Error"
                                        }
                                    }
                                }

                                webChromeClient = object : android.webkit.WebChromeClient() {
                                    override fun onProgressChanged(view: android.webkit.WebView?, newProgress: Int) {
                                        if (newProgress >= 100) isLoading = false
                                    }

                                    override fun onJsAlert(
                                        view: android.webkit.WebView?,
                                        url: String?,
                                        message: String?,
                                        result: android.webkit.JsResult?
                                    ): Boolean {
                                        Toast.makeText(ctx, message ?: "", Toast.LENGTH_LONG).show()
                                        result?.confirm()
                                        return true
                                    }
                                }

                                loadUrl(currentUrlState)
                            }
                        },
                        update = { wv ->
                            if (wv.url != currentUrlState && !hasErrorState) {
                                wv.loadUrl(currentUrlState)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun ResultEntryReportPrintDialog(
    patient: PatientEntity,
    tests: List<LabTestEntity>,
    onDismiss: () -> Unit,
    onConfirmPrint: (List<LabTestEntity>, Boolean, Boolean) -> Unit
) {
    var withHeaderState by rememberSaveable { mutableStateOf(true) }
    var withWatermarkState by rememberSaveable { mutableStateOf(true) }
    var isOriginalState by rememberSaveable { mutableStateOf(true) }
    val selectedTestIds = remember { mutableStateListOf<Long>().apply { addAll(tests.map { it.id }) } }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(16.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp), 
                    horizontalArrangement = Arrangement.SpaceBetween, 
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Result Entry Report", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                        Text("Patient: ${patient.name}   |   ID: #${patient.id}", fontSize = 12.sp, color = Color.Red, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) {
                        Text("✕", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    }
                }
                
                HorizontalDivider()

                // Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Table Header for Tests
                    Row(
                        modifier = Modifier.fillMaxWidth().background(Color(0xFFE0E0E0)).padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = selectedTestIds.size == tests.size,
                            onCheckedChange = { isChecked ->
                                selectedTestIds.clear()
                                if (isChecked) selectedTestIds.addAll(tests.map { it.id })
                            },
                            modifier = Modifier.weight(0.15f)
                        )
                        Text("Select All Tests", modifier = Modifier.weight(0.85f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    tests.forEach { test ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (selectedTestIds.contains(test.id)) {
                                        selectedTestIds.remove(test.id)
                                    } else {
                                        selectedTestIds.add(test.id)
                                    }
                                }
                                .padding(vertical = 2.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selectedTestIds.contains(test.id),
                                onCheckedChange = { isChecked ->
                                    if (isChecked) selectedTestIds.add(test.id) else selectedTestIds.remove(test.id)
                                },
                                modifier = Modifier.weight(0.15f)
                            )
                            Text(test.testName.uppercase(Locale.getDefault()), modifier = Modifier.weight(0.85f), fontSize = 12.sp)
                        }
                        HorizontalDivider(color = Color.LightGray, thickness = 0.5.dp)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Printing Options Row 1
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            RadioButton(selected = !withHeaderState, onClick = { withHeaderState = false })
                            Text("Without Header", fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            RadioButton(selected = isOriginalState, onClick = { isOriginalState = true })
                            Text("Original", fontSize = 12.sp)
                        }
                    }
                    
                    // Printing Options Row 2
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            RadioButton(selected = withHeaderState, onClick = { withHeaderState = true })
                            Text("With Header", fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            RadioButton(selected = !isOriginalState, onClick = { isOriginalState = false })
                            Text("Duplicate", fontSize = 12.sp)
                        }
                    }

                    // Printing Options Row 3
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = withWatermarkState, onCheckedChange = { withWatermarkState = it })
                        Text("Include Watermark Logo", fontSize = 12.sp)
                    }
                }
                
                HorizontalDivider()
                
                // Footer
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.padding(end = 8.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val filteredTests = tests.filter { selectedTestIds.contains(it.id) }
                            onConfirmPrint(filteredTests, withHeaderState, withWatermarkState)
                            onDismiss()
                        },
                        enabled = selectedTestIds.isNotEmpty()
                    ) {
                        Text("OK")
                    }
                }
            }
        }
    }
}

data class ParameterTemplate(
    val name: String,
    val unit: String,
    val range: String
)

val MASTER_TEST_CATALOG = listOf(
    "Hemoglobin (Hb)",
    "Serum Creatinine",
    "Blood Urea",
    "CBC (Complete Blood Count)",
    "MP (Malaria Parasite - Smear/Card)",
    "Widal Test (Typhoid Serology)",
    "LFT (Liver Function Test)",
    "SE (Serum Electrolytes)",
    "RFT / KFT (Renal Function Test)",
    "Lipid Profile",
    "Thyroid Profile (T3, T4, TSH)",
    "Fasting Blood Sugar (FBS)",
    "Post Prandial Blood Sugar (PPBS)",
    "Random Blood Sugar (RBS)",
    "HbA1c (Glycated Hemoglobin)",
    "ESR (Erythrocyte Sedimentation Rate)",
    "CRP (C-Reactive Protein)",
    "Dengue (NS1 Ag & IgG/IgM)",
    "Urine Routine & Microscopy",
    "Vitamin D3 (25-OH Vitamin D)",
    "Vitamin B12",
    "Serum Calcium",
    "Serum Phosphorus",
    "Serum Ferritin",
    "D-Dimer",
    "Troponin-I (Cardiac Marker)",
    "CK-MB (Creatine Kinase)",
    "Procalcitonin",
    "Prothrombin Time (PT / INR)",
    "APTT (Activated Partial Thromboplastin Time)",
    "Blood Grouping & Rh Typing",
    "RA Factor (Rheumatoid Factor)",
    "ASO Titre",
    "Serum Amylase & Lipase",
    "LDH (Lactate Dehydrogenase)",
    "Serum Uric Acid",
    "HIV 1 & 2 Screening",
    "HBsAg (Hepatitis B Surface Ag)",
    "HCV (Hepatitis C Virus)",
    "VDRL / RPR (Syphilis)",
    "Mantoux Test (Tuberculin)",
    "Stool Routine & Microscopy",
    "Torch Profile (IgG / IgM)",
    "Prolactin",
    "Serum Cortisol",
    "Testosterone (Total)",
    "FSH & LH",
    "Serum Insulin (Fasting)",
    "PSA (Prostate Specific Ag)",
    "CEA (Carcinoembryonic Ag)",
    "CA-125 (Ovarian Marker)",
    "AFP (Alpha Fetoprotein)",
    // NEWLY ADDED ADVANCED TESTS
    "Microalbuminuria (Urine Microalbumin)",
    "C-Peptide",
    "Chikungunya (IgM & IgG)",
    "Peripheral Smear Examination",
    "Iron Profile (Serum Iron, TIBC, Transferrin)",
    "Free Thyroid Profile (FT3, FT4, TSH)",
    "Anti-TPO (Thyroid Peroxidase)",
    "Beta HCG (Quantitative)",
    "Progesterone",
    "AMH (Anti-Mullerian Hormone)",
    "Urine Pregnancy Test (UPT)",
    "hs-CRP (High Sensitivity CRP)",
    "ANA (Anti-Nuclear Antibodies)",
    "Anti-CCP",
    "HLA-B27",
    "Serum Bilirubin (Total, Direct, Indirect)",
    "CA 15-3 (Breast Cancer Marker)",
    "CA 19-9 (Pancreatic Marker)",
    "Typhoid IgM & IgG (Typhidot)",
    "Bleeding Time & Clotting Time (BT & CT)",
    "Whole Blood Clotting Time (20-min WBCT)",
    "NT-proBNP (Cardiac Marker)"
)

fun getSuggestionsForParameter(paramName: String): List<String> {
    val upperName = paramName.uppercase(Locale.getDefault())
    return when {
        upperName.contains("TYPHI") || upperName.contains("PARATYPHI") || upperName.contains("WIDAL") || upperName.contains("SALMONELLA") || upperName.contains("S. TYPHI") || upperName.contains("S. AH") || upperName.contains("S. BH") -> listOf(
            "Negative", "1:20", "1:40", "1:80", "1:160", "1:320", "1:640"
        )
        upperName.contains("PUS CELL") || upperName.contains("EPITHELIAL") || upperName.contains("RBC") || upperName.contains("CAST") || upperName.contains("CRYSTAL") || upperName.contains("OTHER") -> listOf(
            "Nil", "1-2", "2-3", "3-5", "5-10", "10-15", "10-20", "Plenty", "Loaded", "Granular", "Hyaline", "Calcium Oxalate", "Uric Acid", "Triple Phosphate", "Bacteria Present", "Yeast Cells Present"
        )
        upperName.contains("COLOUR") || upperName.contains("COLOR") -> listOf(
            "Pale Yellow", "Yellow", "Dark Yellow", "Amber", "Red", "Brown", "Milky"
        )
        upperName.contains("APPEARANCE") || upperName.contains("CLARITY") -> listOf(
            "Clear", "Slightly Hazy", "Hazy", "Turbid", "Cloudy"
        )
        upperName.contains("SPECIFIC GRAVITY") -> listOf(
            "1.005", "1.010", "1.015", "1.020", "1.025", "1.030"
        )
        upperName.contains("STRIP") || upperName.contains("PROTEIN") || upperName.contains("SUGAR") || upperName.contains("BILIRUBIN") || upperName.contains("UROBILINOGEN") || upperName.contains("BLOOD") || upperName.contains("LEUCOCYTE") || upperName.contains("NITRITE") -> listOf(
            "Nil", "Trace", "+", "++", "+++", "++++", "Negative", "Positive", "Normal"
        )
        upperName.contains("MOTILITY") -> listOf(
            "Active", "Sluggish", "Non-Motile", "Nil"
        )
        upperName.contains("LIQUEFACTION") -> listOf(
            "< 30 mins", "30-60 mins", "> 60 mins"
        )
        upperName.contains("VISCOSITY") -> listOf(
            "Normal", "High", "Low"
        )
        upperName.contains("BLOOD GROUP") -> listOf(
            "A Positive", "A Negative", "B Positive", "B Negative", "O Positive", "O Negative", "AB Positive", "AB Negative"
        )
        upperName.contains("REACTION") || upperName.contains("PH") -> listOf(
            "Acidic", "Alkaline", "Neutral", "6.0", "6.5", "7.0"
        )
        upperName.contains("HIV") || upperName.contains("HCV") || upperName.contains("HBSAG") || upperName.contains("DENGUE") || upperName.contains("TYPHI IGM") || upperName.contains("TYPHI IGG") || upperName.contains("VDRL") || upperName.contains("UPT") || upperName.contains("CHIKUNGUNYA") || upperName.contains("SCRUB TYPHUS") || upperName.contains("ANTIBODY") || upperName.contains("ANTIGEN") || upperName.contains("MP") || upperName.contains("MALARIA") || upperName.contains("P. VIVAX") || upperName.contains("P. FALCIPARUM") -> listOf(
            "Negative", "Positive", "Reactive", "Non-Reactive", "Weakly Positive"
        )
        else -> emptyList()
    }
}

fun getPredefinedParametersForTest(testName: String): List<ParameterTemplate> {
    val upper = testName.trim().uppercase(Locale.getDefault())
    return when {
        upper == "SERUM CREATININE" || upper == "CREATININE" -> listOf(
            ParameterTemplate("Serum Creatinine", "mg/dL", "0.6 - 1.2")
        )
        upper == "BLOOD UREA" || upper == "UREA" -> listOf(
            ParameterTemplate("Blood Urea", "mg/dL", "15 - 45")
        )
        upper == "HEMOGLOBIN" || upper == "HB" || upper.contains("HEMOGLOBIN (HB)") -> listOf(
            ParameterTemplate("Hemoglobin (Hb)", "g/dL", "12.0 - 16.0 (Female) / 13.0 - 17.0 (Male)")
        )
        upper.contains("CBC") || upper.contains("COMPLETE BLOOD") -> listOf(
            ParameterTemplate("Hemoglobin (Hb)", "g/dL", "12.0 - 16.0"),
            ParameterTemplate("Total RBC Count", "mill/cu.mm", "4.5 - 5.5"),
            ParameterTemplate("Packed Cell Volume (PCV)", "%", "40 - 50"),
            ParameterTemplate("MCV", "fL", "83 - 101"),
            ParameterTemplate("MCH", "pg", "27 - 32"),
            ParameterTemplate("MCHC", "g/dL", "31.5 - 34.5"),
            ParameterTemplate("Total WBC Count (TLC)", "cells/cu.mm", "4000 - 11000"),
            ParameterTemplate("Neutrophils", "%", "40 - 70"),
            ParameterTemplate("Lymphocytes", "%", "20 - 40"),
            ParameterTemplate("Eosinophils", "%", "1 - 6"),
            ParameterTemplate("Monocytes", "%", "2 - 8"),
            ParameterTemplate("Basophils", "%", "0 - 1"),
            ParameterTemplate("Platelet Count", "lakhs/cu.mm", "1.5 - 4.5")
        )
        upper.contains("MP") || upper.contains("MALARIA") -> listOf(
            ParameterTemplate("P. vivax", "", "Negative"),
            ParameterTemplate("P. falciparum", "", "Negative")
        )
        upper.contains("WIDAL") || upper.contains("TYPHOID") -> listOf(
            ParameterTemplate("Salmonella Typhi 'O'", "titer", "< 1:80"),
            ParameterTemplate("Salmonella Typhi 'H'", "titer", "< 1:80"),
            ParameterTemplate("Salmonella Paratyphi 'AH'", "titer", "< 1:80"),
            ParameterTemplate("Salmonella Paratyphi 'BH'", "titer", "< 1:80")
        )
        upper.contains("LFT") || upper.contains("LIVER") -> listOf(
            ParameterTemplate("Serum Bilirubin (Total)", "mg/dL", "0.2 - 1.2"),
            ParameterTemplate("Serum Bilirubin (Direct)", "mg/dL", "0.0 - 0.3"),
            ParameterTemplate("Serum Bilirubin (Indirect)", "mg/dL", "0.2 - 0.8"),
            ParameterTemplate("SGOT / AST", "U/L", "5 - 40"),
            ParameterTemplate("SGPT / ALT", "U/L", "5 - 40"),
            ParameterTemplate("Alkaline Phosphatase (ALP)", "U/L", "30 - 120"),
            ParameterTemplate("Total Protein", "g/dL", "6.0 - 8.3"),
            ParameterTemplate("Serum Albumin", "g/dL", "3.5 - 5.2"),
            ParameterTemplate("Serum Globulin", "g/dL", "2.3 - 3.5"),
            ParameterTemplate("A/G Ratio", "", "1.1 - 2.2")
        )
        upper.contains("BILIRUBIN") || upper.contains("BILRUBIN") -> listOf(
            ParameterTemplate("Serum Bilirubin (Total)", "mg/dL", "0.2 - 1.2"),
            ParameterTemplate("Serum Bilirubin (Direct)", "mg/dL", "0.0 - 0.3"),
            ParameterTemplate("Serum Bilirubin (Indirect)", "mg/dL", "0.2 - 0.8")
        )
        upper == "SE" || upper.contains("ELECTROLYTE") || upper.contains("ELETROLYTE") -> listOf(
            ParameterTemplate("Serum Sodium (Na+)", "mmol/L", "135 - 145"),
            ParameterTemplate("Serum Potassium (K+)", "mmol/L", "3.5 - 5.1"),
            ParameterTemplate("Serum Chloride (Cl-)", "mmol/L", "96 - 106")
        )
        upper.contains("RFT") || upper.contains("KFT") || upper.contains("RENAL") || upper.contains("KIDNEY") -> listOf(
            ParameterTemplate("Blood Urea", "mg/dL", "15 - 45"),
            ParameterTemplate("Serum Creatinine", "mg/dL", "0.6 - 1.2"),
            ParameterTemplate("Serum Uric Acid", "mg/dL", "3.5 - 7.2"),
            ParameterTemplate("BUN (Blood Urea Nitrogen)", "mg/dL", "7 - 20")
        )
        upper.contains("LIPID") -> listOf(
            ParameterTemplate("Total Cholesterol", "mg/dL", "< 200"),
            ParameterTemplate("Triglycerides", "mg/dL", "< 150"),
            ParameterTemplate("HDL Cholesterol", "mg/dL", "40 - 60"),
            ParameterTemplate("VLDL Cholesterol", "mg/dL", "< 30"),
            ParameterTemplate("LDL Cholesterol", "mg/dL", "< 100"),
            ParameterTemplate("CHO / HDL Ratio", "", "3.3 - 4.4")
        )
        upper.contains("THYROID") || upper.contains("T3") || upper.contains("TSH") -> listOf(
            ParameterTemplate("Total T3", "ng/dL", "80 - 200"),
            ParameterTemplate("Total T4", "µg/dL", "4.5 - 12.0"),
            ParameterTemplate("TSH", "µIU/mL", "0.45 - 4.5")
        )
        upper.contains("FREE THYROID") || upper.contains("FT3") -> listOf(
            ParameterTemplate("Free T3 (FT3)", "pg/mL", "2.0 - 4.4"),
            ParameterTemplate("Free T4 (FT4)", "ng/dL", "0.8 - 2.0"),
            ParameterTemplate("TSH", "µIU/mL", "0.45 - 4.5")
        )
        upper.contains("ANTI-TPO") || upper.contains("THYROID PEROXIDASE") -> listOf(
            ParameterTemplate("Anti-TPO Antibodies", "IU/mL", "< 34.0")
        )
        upper.contains("HBA1C") -> listOf(
            ParameterTemplate("HbA1c (Glycated Hb)", "%", "< 5.7 (Normal)"),
            ParameterTemplate("Estimated Avg Glucose (eAG)", "mg/dL", "< 117")
        )
        upper.contains("FBS") || upper.contains("FASTING BLOOD") -> listOf(
            ParameterTemplate("Fasting Blood Sugar (FBS)", "mg/dL", "70 - 100")
        )
        upper.contains("PPBS") || upper.contains("POST PRANDIAL") -> listOf(
            ParameterTemplate("Post Prandial Blood Sugar (PPBS)", "mg/dL", "70 - 160")
        )
        upper.contains("RBS") || upper.contains("RANDOM BLOOD") -> listOf(
            ParameterTemplate("Random Blood Sugar (RBS)", "mg/dL", "70 - 140")
        )
        upper.contains("SUGAR") || upper.contains("GLUCOSE") || upper.contains("DIABET") -> listOf(
            ParameterTemplate("Fasting Blood Sugar (FBS)", "mg/dL", "70 - 100"),
            ParameterTemplate("Post Prandial Blood Sugar (PPBS)", "mg/dL", "70 - 160"),
            ParameterTemplate("Random Blood Sugar (RBS)", "mg/dL", "70 - 140")
        )
        upper.contains("ESR") -> listOf(
            ParameterTemplate("ESR (1st Hour)", "mm/hr", "0 - 15 (Male) / 0 - 20 (Female)")
        )
        upper.contains("CRP") -> listOf(
            ParameterTemplate("C-Reactive Protein (CRP)", "mg/L", "< 6.0")
        )
        upper.contains("DENGUE") -> listOf(
            ParameterTemplate("Dengue NS1 Antigen", "", "Negative"),
            ParameterTemplate("Dengue IgG Antibody", "", "Negative"),
            ParameterTemplate("Dengue IgM Antibody", "", "Negative")
        )
        upper.contains("CHIKUNGUNYA") -> listOf(
            ParameterTemplate("Chikungunya IgM Antibody", "", "Negative"),
            ParameterTemplate("Chikungunya IgG Antibody", "", "Negative")
        )
        upper.contains("TYPHOID IGM") || upper.contains("TYPHIDOT") || upper.contains("TYPHOID CARD") || upper.contains("TYPHOID (IGM") || upper.contains("TYPHOID IGM & IGG") -> listOf(
            ParameterTemplate("Salmonella Typhi IgM Antibody", "", "Negative"),
            ParameterTemplate("Salmonella Typhi IgG Antibody", "", "Negative")
        )
        upper == "BT" || upper == "CT" || upper.contains("BLEEDING TIME") || upper.contains("CLOTTING TIME") || upper.contains("BT & CT") -> listOf(
            ParameterTemplate("Bleeding Time (BT) - Duke's", "mins", "2 - 7 mins"),
            ParameterTemplate("Clotting Time (CT) - Lee & White", "mins", "5 - 11 mins")
        )
        upper.contains("WBCT") || upper.contains("WHOLE BLOOD CLOTTING") || upper.contains("20 MIN WBCT") -> listOf(
            ParameterTemplate("Whole Blood Clotting Time (20-min WBCT)", "mins", "< 20 mins (Clot Formed)")
        )
        upper.contains("NT-PROBNP") || upper.contains("NT PROBNP") || upper.contains("PROBNP") || upper.contains("BNP") -> listOf(
            ParameterTemplate("NT-proBNP", "pg/mL", "< 125 pg/mL (< 75 yrs)")
        )
        upper.contains("SEMEN") -> listOf(
            ParameterTemplate("Volume", "mL", "1.5 - 5.0"),
            ParameterTemplate("Color", "", "Greyish White"),
            ParameterTemplate("Liquefaction Time", "mins", "< 30 mins"),
            ParameterTemplate("Viscosity", "", "Normal"),
            ParameterTemplate("Reaction (pH)", "", "7.2 - 8.0"),
            ParameterTemplate("Sperm Count", "mill/mL", "> 15"),
            ParameterTemplate("Active Motility", "%", "> 40"),
            ParameterTemplate("Sluggish Motility", "%", ""),
            ParameterTemplate("Non-Motile", "%", ""),
            ParameterTemplate("Normal Morphology", "%", "> 4"),
            ParameterTemplate("Pus Cells", "/hpf", "0 - 4"),
            ParameterTemplate("Epithelial Cells", "/hpf", "0 - 2"),
            ParameterTemplate("RBC", "/hpf", "Nil")
        )
        upper.contains("TYPHI") -> listOf(
            ParameterTemplate("Salmonella Typhi IgM", "", "Negative"),
            ParameterTemplate("Salmonella Typhi IgG", "", "Negative")
        )
        upper.contains("SMEAR") || upper.contains("PERIPHERAL") -> listOf(
            ParameterTemplate("RBC Morphology", "", "Normocytic Normochromic"),
            ParameterTemplate("WBC Morphology", "", "Normal in number & morphology"),
            ParameterTemplate("Platelets", "", "Adequate on smear"),
            ParameterTemplate("Hemoparasites", "", "Not Seen")
        )
        upper.contains("URINE") -> listOf(
            ParameterTemplate("Colour ( Manual )", "", "Pale Yellow"),
            ParameterTemplate("Appearance ( Manual )", "", "Clear"),
            ParameterTemplate("Specific Gravity ( Strip )", "", "1.005 - 1.030"),
            ParameterTemplate("protein ( Strip )", "", "Nil"),
            ParameterTemplate("Sugar ( Strip )", "", "Nil"),
            ParameterTemplate("Bilirubin ( Strip )", "", "Nil"),
            ParameterTemplate("Urobilinogen ( Strip )", "", "Normal"),
            ParameterTemplate("Blood ( Strip )", "", "Nil"),
            ParameterTemplate("Leucocytes ( Strip )", "", "Nil"),
            ParameterTemplate("Nitrite ( Strip )", "", "Nil"),
            ParameterTemplate("Pus cells ( Microscopy )", "/hpf", "0 - 5"),
            ParameterTemplate("Epithelial Cells ( Microscopy )", "/hpf", "0 - 5"),
            ParameterTemplate("RBC ( Microscopy )", "/hpf", "Nil / 0 - 2"),
            ParameterTemplate("Casts ( Microscopy )", "", "Nil"),
            ParameterTemplate("Crystals ( Microscopy )", "", "Nil"),
            ParameterTemplate("Others ( Microscopy )", "", "")
        )
        upper.contains("VITAMIN D") -> listOf(
            ParameterTemplate("Vitamin D3 (25-OH)", "ng/mL", "30.0 - 100.0")
        )
        upper.contains("VITAMIN B12") -> listOf(
            ParameterTemplate("Vitamin B12", "pg/mL", "211 - 911")
        )
        upper.contains("CALCIUM") && !upper.contains("PHOSPHORUS") -> listOf(
            ParameterTemplate("Serum Calcium", "mg/dL", "8.5 - 10.5")
        )
        upper.contains("PHOSPHORUS") && !upper.contains("CALCIUM") -> listOf(
            ParameterTemplate("Serum Phosphorus", "mg/dL", "2.5 - 4.5")
        )
        upper.contains("CALCIUM") || upper.contains("PHOSPHORUS") -> listOf(
            ParameterTemplate("Serum Calcium", "mg/dL", "8.5 - 10.5"),
            ParameterTemplate("Serum Phosphorus", "mg/dL", "2.5 - 4.5")
        )
        upper.contains("MAGNESIUM") -> listOf(
            ParameterTemplate("Serum Magnesium", "mg/dL", "1.7 - 2.2")
        )
        upper.contains("FERRITIN") -> listOf(
            ParameterTemplate("Serum Ferritin", "ng/mL", "30.0 - 400.0 (Male) / 15.0 - 150.0 (Female)")
        )
        upper.contains("IRON") -> listOf(
            ParameterTemplate("Serum Iron", "µg/dL", "65 - 175"),
            ParameterTemplate("TIBC", "µg/dL", "250 - 450"),
            ParameterTemplate("Transferrin Saturation", "%", "20 - 50")
        )
        upper.contains("DIMER") -> listOf(
            ParameterTemplate("D-Dimer", "µg/FEU mL", "< 0.5")
        )
        upper.contains("TROPONIN") -> listOf(
            ParameterTemplate("Troponin-I", "ng/mL", "< 0.04")
        )
        upper.contains("AMYLASE") -> listOf(
            ParameterTemplate("Serum Amylase", "U/L", "28 - 100")
        )
        upper.contains("LIPASE") -> listOf(
            ParameterTemplate("Serum Lipase", "U/L", "13 - 60")
        )
        upper.contains("LDH") -> listOf(
            ParameterTemplate("Lactate Dehydrogenase (LDH)", "U/L", "135 - 225")
        )
        upper.contains("PROTHROMBIN") || upper.contains("PT") -> listOf(
            ParameterTemplate("Prothrombin Time (Patient)", "seconds", "11.0 - 15.0"),
            ParameterTemplate("Prothrombin Time (Control)", "seconds", "12.0 - 14.0"),
            ParameterTemplate("INR", "", "0.8 - 1.2")
        )
        upper.contains("HIV") -> listOf(
            ParameterTemplate("HIV 1 & 2 Antibodies", "", "Non-Reactive")
        )
        upper.contains("HBSAG") -> listOf(
            ParameterTemplate("HBsAg (Hepatitis B)", "", "Non-Reactive")
        )
        upper.contains("HCV") -> listOf(
            ParameterTemplate("HCV (Hepatitis C)", "", "Non-Reactive")
        )
        upper.contains("VDRL") || upper.contains("RPR") -> listOf(
            ParameterTemplate("VDRL / RPR", "", "Non-Reactive")
        )
        upper.contains("URIC") -> listOf(
            ParameterTemplate("Serum Uric Acid", "mg/dL", "3.5 - 7.2 (Male) / 2.6 - 6.0 (Female)")
        )
        upper.contains("RA") || upper.contains("RHEUMATOID") -> listOf(
            ParameterTemplate("RA Factor (Rheumatoid Factor)", "IU/mL", "< 14.0 (Negative)")
        )
        upper.contains("ASO") || upper.contains("ANTISTREPTOLYSIN") -> listOf(
            ParameterTemplate("ASO Titre (Antistreptolysin O)", "IU/mL", "< 200.0 (Negative)")
        )
        upper.contains("STOOL") -> listOf(
            ParameterTemplate("Color", "", "Brown"),
            ParameterTemplate("Consistency", "", "Semi-solid"),
            ParameterTemplate("Pus Cells", "/hpf", "Nil"),
            ParameterTemplate("RBCs", "/hpf", "Nil"),
            ParameterTemplate("Ova / Cysts", "", "Not Seen"),
            ParameterTemplate("Occult Blood", "", "Negative")
        )
        upper.contains("MICROALBUMIN") -> listOf(
            ParameterTemplate("Urine Microalbumin", "mg/L", "< 20.0")
        )
        upper.contains("PEPTIDE") -> listOf(
            ParameterTemplate("C-Peptide (Fasting)", "ng/mL", "1.1 - 4.4")
        )
        upper.contains("BETA HCG") || upper.contains("PREGNANCY TEST") -> listOf(
            ParameterTemplate("Beta HCG", "mIU/mL", "< 5.0 (Non-Pregnant)"),
            ParameterTemplate("Urine Pregnancy Test (UPT)", "", "Negative")
        )
        upper.contains("PROGESTERONE") -> listOf(
            ParameterTemplate("Serum Progesterone", "ng/mL", "0.2 - 28.0 (Depends on cycle phase)")
        )
        upper.contains("AMH") -> listOf(
            ParameterTemplate("Anti-Mullerian Hormone (AMH)", "ng/mL", "1.0 - 4.0")
        )
        upper.contains("HS-CRP") -> listOf(
            ParameterTemplate("hs-CRP", "mg/L", "< 1.0 (Low Risk) / > 3.0 (High Risk)")
        )
        upper.contains("ANA") || upper.contains("NUCLEAR") -> listOf(
            ParameterTemplate("ANA (Anti-Nuclear Antibodies)", "", "Negative")
        )
        upper.contains("CCP") -> listOf(
            ParameterTemplate("Anti-CCP", "U/mL", "< 20.0 (Negative)")
        )
        upper.contains("HLA") -> listOf(
            ParameterTemplate("HLA-B27", "", "Negative")
        )
        upper.contains("CA 15-3") -> listOf(
            ParameterTemplate("CA 15-3", "U/mL", "< 31.3")
        )
        upper.contains("CA 19-9") -> listOf(
            ParameterTemplate("CA 19-9", "U/mL", "< 37.0")
        )
        else -> listOf(
            ParameterTemplate(testName.trim(), "", "")
        )
    }
}

fun checkAbnormalResult(resultValue: String, referenceRange: String): String? {
    if (resultValue.isBlank()) return null
    
    val valUpper = resultValue.trim().uppercase(Locale.getDefault())

    // Widal Titer Interpretation: <= 1:80 is Normal (Black), > 1:80 (1:160, 1:320, 1:640) is High (Red)
    if (valUpper.contains("1:160") || valUpper.contains("1:320") || valUpper.contains("1:640")) {
        return "High"
    }
    if (valUpper.contains("1:20") || valUpper.contains("1:40") || valUpper.contains("1:80")) {
        return "Normal"
    }

    // Card Tests (Rapid Cards / Typhoid IgM & IgG)
    if (valUpper == "POSITIVE" || valUpper == "REACTIVE" || valUpper.contains("WEAKLY POSITIVE")) {
        return "High"
    }
    if (valUpper == "NEGATIVE" || valUpper == "NON-REACTIVE" || valUpper == "NON REACTIVE" || valUpper == "NIL") {
        return "Normal"
    }

    if (referenceRange.isBlank()) return null
    
    val cleanValueStr = resultValue.replace(Regex("[^0-9.]"), "")
    val value = cleanValueStr.toDoubleOrNull() ?: return null

    // Pattern for ranges like "4.5 - 5.5" or "12.0 - 16.0"
    val rangePattern = Regex("""([0-9.]+)\s*-\s*([0-9.]+)""")
    val rangeMatch = rangePattern.find(referenceRange)
    if (rangeMatch != null) {
        val (lowStr, highStr) = rangeMatch.destructured
        val low = lowStr.toDoubleOrNull()
        val high = highStr.toDoubleOrNull()
        
        if (low != null && high != null) {
            if (value < low) return "Low"
            if (value > high) return "High"
            return "Normal"
        }
    }
    
    // Pattern for ranges like "< 200" or "> 15"
    val lessThanPattern = Regex("""<\s*([0-9.]+)""")
    val lessThanMatch = lessThanPattern.find(referenceRange)
    if (lessThanMatch != null) {
        val limit = lessThanMatch.groupValues[1].toDoubleOrNull()
        if (limit != null) {
            if (value >= limit) return "High"
            return "Normal"
        }
    }

    val greaterThanPattern = Regex(""">\s*([0-9.]+)""")
    val greaterThanMatch = greaterThanPattern.find(referenceRange)
    if (greaterThanMatch != null) {
        val limit = greaterThanMatch.groupValues[1].toDoubleOrNull()
        if (limit != null) {
            if (value <= limit) return "Low"
            return "Normal"
        }
    }

    return null
}

fun autoCalculateBiochemistry(
    testName: String,
    resultMap: MutableMap<Long, String>,
    parameters: List<TestParameterEntity>
) {
    val upperTest = testName.uppercase(Locale.getDefault())

    // 1. Lipid Profile or Biochemistry containing Lipids
    if (upperTest.contains("LIPID") || upperTest.contains("CHOLESTEROL") || upperTest.contains("BIOCHEMISTRY")) {
        val choParam = parameters.firstOrNull {
            val name = it.parameterName.uppercase(Locale.getDefault())
            (name.contains("CHOLESTEROL") || name.contains("CHO") || name.contains("TOTAL")) &&
                    !name.contains("HDL") && !name.contains("LDL") && !name.contains("VLDL") && !name.contains("RATIO")
        }
        val tglParam = parameters.firstOrNull {
            val name = it.parameterName.uppercase(Locale.getDefault())
            name.contains("TRIGLYCERIDE") || name.contains("TGL")
        }
        val hdlParam = parameters.firstOrNull {
            val name = it.parameterName.uppercase(Locale.getDefault())
            name.contains("HDL") && !name.contains("RATIO") && !name.contains("LDL") && !name.contains("VLDL")
        }
        val vldlParam = parameters.firstOrNull {
            val name = it.parameterName.uppercase(Locale.getDefault())
            name.contains("VLDL")
        }
        val ldlParam = parameters.firstOrNull {
            val name = it.parameterName.uppercase(Locale.getDefault())
            name.contains("LDL") && !name.contains("VLDL")
        }
        val ratioParam = parameters.firstOrNull {
            val name = it.parameterName.uppercase(Locale.getDefault())
            name.contains("RATIO") || name.contains("CHO/HDL") || name.contains("C/HDL")
        }

        val cho = choParam?.let { resultMap[it.id] ?: it.resultValue }?.toDoubleOrNull()
        val tgl = tglParam?.let { resultMap[it.id] ?: it.resultValue }?.toDoubleOrNull()
        val hdl = hdlParam?.let { resultMap[it.id] ?: it.resultValue }?.toDoubleOrNull()

        // VLDL = TGL / 5.0
        if (tgl != null && vldlParam != null) {
            val vldl = String.format(Locale.US, "%.1f", tgl / 5.0)
            resultMap[vldlParam.id] = vldl
        }

        // LDL = Total Cholesterol - HDL - VLDL
        val vldlVal = vldlParam?.let { resultMap[it.id] ?: it.resultValue }?.toDoubleOrNull()
        if (cho != null && hdl != null && vldlVal != null && ldlParam != null) {
            val ldl = String.format(Locale.US, "%.1f", cho - hdl - vldlVal)
            resultMap[ldlParam.id] = ldl
        }

        // CHO / HDL Ratio = Total Cholesterol / HDL
        if (cho != null && hdl != null && hdl > 0 && ratioParam != null) {
            val ratio = String.format(Locale.US, "%.1f", cho / hdl)
            resultMap[ratioParam.id] = ratio
        }
    }

    // 2. HbA1c Calculations: eAG = (28.7 * HbA1c) - 46.7
    val hba1cParam = parameters.firstOrNull {
        val name = it.parameterName.uppercase(Locale.getDefault())
        name.contains("HBA1C") || name.contains("GLYCATED") || name.contains("GLYCOSYLATED") || name.contains("GHB")
    }
    val eagParam = parameters.firstOrNull {
        val name = it.parameterName.uppercase(Locale.getDefault())
        name.contains("EAG") || name.contains("GLUCOSE") || name.contains("PLASMA") || name.contains("MEAN") || name.contains("AVERAGE")
    }

    val hba1cVal = hba1cParam?.let { resultMap[it.id] ?: it.resultValue }?.toDoubleOrNull()
    if (hba1cVal != null && eagParam != null) {
        val eag = String.format(Locale.US, "%.2f", (28.7 * hba1cVal) - 46.7)
        resultMap[eagParam.id] = eag
    }
}

@Composable
fun TestEntryScreen(
    modifier: Modifier,
    patients: List<PatientEntity>,
    labTests: List<LabTestEntity>,
    testParameters: List<TestParameterEntity>,
    initialPatientId: Long? = null,
    onBack: () -> Unit,
    onCreateTest: (LabTestEntity, (Long) -> Unit) -> Unit,
    onAddParameter: (TestParameterEntity) -> Unit,
    onUpdateParameter: (TestParameterEntity) -> Unit,
    onDeleteParameter: (TestParameterEntity) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedPatientId by rememberSaveable { mutableStateOf(initialPatientId) }
    var selectedTestId by rememberSaveable { mutableStateOf<Long?>(null) }
    var testName by rememberSaveable { mutableStateOf("") }
    var parameterName by rememberSaveable { mutableStateOf("") }
    var resultValue by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("") }
    var referenceRange by rememberSaveable { mutableStateOf("") }
    var methodology by rememberSaveable { mutableStateOf("") }
    var patientMenuOpen by remember { mutableStateOf(false) }
    var testMenuOpen by remember { mutableStateOf(false) }
    var isMicroscopeAiLoading by remember { mutableStateOf(false) }
    var microscopeAiResult by remember { mutableStateOf<String?>(null) }
    var showMicroscopeDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    
    val resultValuesState = remember(selectedTestId) {
        mutableStateMapOf<Long, String>()
    }

    val selectedPatient = patients.firstOrNull { it.id == selectedPatientId }
    val patientTests = labTests.filter { it.patientId == selectedPatientId }
    val pendingEntryTests = patientTests.filter { test ->
        val params = testParameters.filter { it.testId == test.id }
        params.isEmpty() || params.any { it.resultValue.isBlank() } || test.id == selectedTestId
    }

    val selectedTest = pendingEntryTests.firstOrNull { it.id == selectedTestId }
    val selectedTestParameters = testParameters.filter { it.testId == selectedTestId }

    val microscopeGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isMicroscopeAiLoading = true
            showMicroscopeDialog = true
            scope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    if (android.os.Build.VERSION.SDK_INT < 28) {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    } else {
                        val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
                        android.graphics.ImageDecoder.decodeBitmap(source)
                    }
                }
                microscopeAiResult = com.surya.diagnostics.ai.MicroscopeAiManager.analyzeMicroscopicImage(context, bitmap)
                isMicroscopeAiLoading = false
            }
        }
    }

    val microscopeCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            isMicroscopeAiLoading = true
            showMicroscopeDialog = true
            scope.launch {
                microscopeAiResult = com.surya.diagnostics.ai.MicroscopeAiManager.analyzeMicroscopicImage(context, bitmap)
                isMicroscopeAiLoading = false
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            Toast.makeText(context, "Scanning Uploaded Image...", Toast.LENGTH_SHORT).show()
            runCatching {
                val image = InputImage.fromFilePath(context, uri)
                val recognizer = com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        val parsedResults = com.surya.diagnostics.ai.JarvisVoiceAssistant.parseOcrVisionTextBlocks(visionText)
                        
                        var updatedCount = 0
                        selectedTestParameters.forEach { param ->
                            val paramNameUpper = param.parameterName.uppercase(Locale.getDefault())
                            val matchedKey = parsedResults.keys.firstOrNull { key -> 
                                val upperKey = key.uppercase(Locale.getDefault())
                                paramNameUpper.contains(upperKey) || upperKey.contains(paramNameUpper)
                            }
                            val extractedVal = matchedKey?.let { parsedResults[it] }
                            if (extractedVal != null) {
                                resultValuesState[param.id] = extractedVal
                                if (selectedTest != null) {
                                    autoCalculateBiochemistry(selectedTest.testName, resultValuesState, selectedTestParameters)
                                }
                                updatedCount++
                            }
                        }

                        if (updatedCount > 0) {
                            Toast.makeText(context, "📸 Auto-OCR Success: Extracted $updatedCount values!", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "📸 OCR Scan completed but no exact values recognized.", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(context, "OCR Scan Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            Toast.makeText(context, "Scanning Test Report Image...", Toast.LENGTH_SHORT).show()
            val image = InputImage.fromBitmap(bitmap, 0)
            val recognizer = com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val parsedResults = com.surya.diagnostics.ai.JarvisVoiceAssistant.parseOcrVisionTextBlocks(visionText)
                    
                    var updatedCount = 0
                    selectedTestParameters.forEach { param ->
                        val paramNameUpper = param.parameterName.uppercase(Locale.getDefault())
                        val matchedKey = parsedResults.keys.firstOrNull { key -> 
                            val upperKey = key.uppercase(Locale.getDefault())
                            paramNameUpper.contains(upperKey) || upperKey.contains(paramNameUpper)
                        }
                        val extractedVal = matchedKey?.let { parsedResults[it] }
                        if (extractedVal != null) {
                            resultValuesState[param.id] = extractedVal
                            if (selectedTest != null) {
                                autoCalculateBiochemistry(selectedTest.testName, resultValuesState, selectedTestParameters)
                            }
                            updatedCount++
                        }
                    }

                    if (updatedCount > 0) {
                        Toast.makeText(context, "📸 Auto-OCR Success: Extracted $updatedCount values!", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, "📸 OCR Scan completed but no exact values recognized.", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(context, "OCR Scan Failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    LaunchedEffect(testParameters, selectedTestId) {
        testParameters.filter { it.testId == selectedTestId }.forEach { param ->
            if (!resultValuesState.containsKey(param.id)) {
                resultValuesState[param.id] = param.resultValue
            }
        }
    }

    LaunchedEffect(patients) {
        if (selectedPatientId == null && patients.isNotEmpty()) {
            selectedPatientId = patients.first().id
        }
    }

    if (showMicroscopeDialog) {
        AlertDialog(
            onDismissRequest = { showMicroscopeDialog = false },
            title = { Text("Microscopic Analysis", fontWeight = FontWeight.Bold, color = Navy) },
            text = {
                if (isMicroscopeAiLoading) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = Navy)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("AI Pathologist is analyzing the image...", color = Color.Gray)
                    }
                } else {
                    Text(microscopeAiResult ?: "No analysis available.", modifier = Modifier.verticalScroll(rememberScrollState()))
                }
            },
            confirmButton = {
                TextButton(onClick = { showMicroscopeDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    LaunchedEffect(selectedPatientId, pendingEntryTests) {
        if (pendingEntryTests.none { it.id == selectedTestId }) {
            selectedTestId = pendingEntryTests.firstOrNull()?.id
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("Back") }
                Text(
                    text = "Test Entry",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Microscope AI 🔬:", fontWeight = FontWeight.Bold, color = Navy)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { microscopeCameraLauncher.launch(null) },
                                colors = ButtonDefaults.buttonColors(containerColor = Navy)
                            ) {
                                Text("Snap")
                            }
                            Button(
                                onClick = { microscopeGalleryLauncher.launch("image/*") },
                                colors = ButtonDefaults.buttonColors(containerColor = Navy)
                            ) {
                                Text("Upload")
                            }
                        }
                    }
                    HorizontalDivider()

                    if (patients.isEmpty()) {
                        Text(
                            text = "Add a patient first, then add a test.",
                            color = Color.Gray
                        )
                    } else {
                        Box {
                            OutlinedButton(
                                onClick = { patientMenuOpen = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = selectedPatient?.let {
                                        "Patient: #${it.id} • ${it.name}"
                                    } ?: "Select patient",
                                    modifier = Modifier.weight(1f)
                                )
                                Text("Change")
                            }

                            DropdownMenu(
                                expanded = patientMenuOpen,
                                onDismissRequest = { patientMenuOpen = false }
                            ) {
                                patients.forEach { patient ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("#${patient.id} • ${patient.name}")
                                        },
                                        onClick = {
                                            selectedPatientId = patient.id
                                            selectedTestId = null
                                            patientMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Text("Quick Select Test Profile:", fontSize = 12.sp, color = Color.Gray)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("CBC", "LFT", "SE", "RFT", "Lipid Profile", "Thyroid Profile", "Blood Sugar", "Widal").forEach { quickName ->
                                SuggestionChip(
                                    onClick = { testName = quickName },
                                    label = { Text(quickName, fontSize = 12.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = testName,
                            onValueChange = { testName = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Test Name *") },
                            placeholder = { Text("Example: CBC, LFT, SE, Blood Sugar") },
                            singleLine = true
                        )

                        Button(
                            onClick = {
                                val pid = selectedPatientId ?: return@Button
                                onCreateTest(
                                    LabTestEntity(
                                        patientId = pid,
                                        testName = testName.trim(),
                                        createdAt = System.currentTimeMillis()
                                    )
                                ) { newTestId ->
                                    selectedTestId = newTestId
                                }
                                testName = ""
                            },
                            enabled = selectedPatientId != null && testName.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Test")
                        }

                        // Image Picker & Camera Launchers moved to top of TestEntryScreen component

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { cameraLauncher.launch(null) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("📸 Camera")
                            }

                            Button(
                                onClick = { imagePickerLauncher.launch("image/*") },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("🖼️ Upload Photo")
                            }
                        }

                        if (patientTests.isNotEmpty()) {
                            HorizontalDivider()

                            Box {
                                OutlinedButton(
                                    onClick = { testMenuOpen = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = selectedTest?.testName ?: "Select Test",
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("Change")
                                }

                                DropdownMenu(
                                    expanded = testMenuOpen,
                                    onDismissRequest = { testMenuOpen = false }
                                ) {
                                    pendingEntryTests.forEach { test ->
                                        DropdownMenuItem(
                                            text = { Text(test.testName) },
                                            onClick = {
                                                selectedTestId = test.id
                                                testMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (selectedTestParameters.isNotEmpty()) {
                                Text(
                                    text = "Enter Result Values for ${selectedTest?.testName}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = Navy
                                )

                                selectedTestParameters.forEach { parameter ->
                                    Card(
                                        shape = RoundedCornerShape(8.dp),
                                        colors = CardDefaults.cardColors(containerColor = ScreenBackground),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                val previousResultParam = remember(selectedPatientId, parameter) {
                                                    val allOtherPatientTests = labTests.filter { it.patientId == selectedPatientId && it.id != selectedTestId }
                                                    testParameters.filter { param ->
                                                        allOtherPatientTests.any { it.id == param.testId } &&
                                                        param.parameterName.trim().equals(parameter.parameterName.trim(), ignoreCase = true) &&
                                                        param.resultValue.isNotBlank()
                                                    }.maxByOrNull { it.createdAt }
                                                }

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        parameter.parameterName,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.sp
                                                    )
                                                    Text(
                                                        text = buildString {
                                                            if (parameter.unit.isNotBlank()) append("Unit: ${parameter.unit}")
                                                            if (parameter.referenceRange.isNotBlank()) {
                                                                if (isNotEmpty()) append("  •  ")
                                                                append("Ref: ${parameter.referenceRange}")
                                                            }
                                                        },
                                                        fontSize = 11.sp,
                                                        color = Color.Gray
                                                    )
                                                    if (previousResultParam != null) {
                                                        Text(
                                                            text = "📊 Prev Visit Result: ${previousResultParam.resultValue} ${previousResultParam.unit} (${formatReportSearchDate(previousResultParam.createdAt)})",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF1976D2)
                                                        )
                                                    }
                                                }

                                                TextButton(
                                                    onClick = { onDeleteParameter(parameter) }
                                                ) {
                                                    Text("Delete", color = Color.Red, fontSize = 11.sp)
                                                }
                                            }

                                            val currentVal = resultValuesState[parameter.id] ?: parameter.resultValue
                                            val suggestions = getSuggestionsForParameter(parameter.parameterName)
                                            var suggestionMenuOpen by remember { mutableStateOf(false) }
                                            
                                            val abnormality = checkAbnormalResult(currentVal, parameter.referenceRange)
                                            val isAbnormal = abnormality == "High" || abnormality == "Low"
                                            val textColor = if (isAbnormal) Color.Red else Color.Black

                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                OutlinedTextField(
                                                    value = currentVal,
                                                    onValueChange = { newVal ->
                                                        resultValuesState[parameter.id] = newVal
                                                        if (selectedTest != null) {
                                                            autoCalculateBiochemistry(
                                                                testName = selectedTest.testName,
                                                                resultMap = resultValuesState,
                                                                parameters = selectedTestParameters
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    label = { 
                                                        Row {
                                                            Text("Result Value")
                                                            if (isAbnormal) {
                                                                Text(" ($abnormality)", color = Color.Red, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                                                            }
                                                        }
                                                    },
                                                    textStyle = androidx.compose.ui.text.TextStyle(color = textColor),
                                                    singleLine = true,
                                                    trailingIcon = {
                                                        if (suggestions.isNotEmpty()) {
                                                            IconButton(onClick = { suggestionMenuOpen = true }) {
                                                                Text("▼", fontSize = 12.sp, color = Navy)
                                                            }
                                                        }
                                                    }
                                                )

                                                if (suggestions.isNotEmpty()) {
                                                    DropdownMenu(
                                                        expanded = suggestionMenuOpen,
                                                        onDismissRequest = { suggestionMenuOpen = false }
                                                    ) {
                                                        suggestions.forEach { option ->
                                                            DropdownMenuItem(
                                                                text = { Text(option) },
                                                                onClick = {
                                                                    resultValuesState[parameter.id] = option
                                                                    if (selectedTest != null) {
                                                                        autoCalculateBiochemistry(
                                                                            testName = selectedTest.testName,
                                                                            resultMap = resultValuesState,
                                                                            parameters = selectedTestParameters
                                                                        )
                                                                    }
                                                                    suggestionMenuOpen = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (selectedTest != null) {
                                            autoCalculateBiochemistry(
                                                testName = selectedTest.testName,
                                                resultMap = resultValuesState,
                                                parameters = selectedTestParameters
                                            )
                                        }
                                        selectedTestParameters.forEach { parameter ->
                                            val newVal = resultValuesState[parameter.id] ?: parameter.resultValue
                                            if (newVal.isNotBlank()) {
                                                onUpdateParameter(parameter.copy(resultValue = newVal.trim()))
                                            }
                                        }
                                        Toast.makeText(
                                            context,
                                            "✅ Results saved for ${selectedTest?.testName}! Moved to Result Approvals.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        selectedTestId = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Save All Result Values & Move to Approvals")
                                }

                                HorizontalDivider()
                            }

                            Text(
                                text = "Add Custom Parameter",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )

                            OutlinedTextField(
                                value = parameterName,
                                onValueChange = { parameterName = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Parameter Name *") },
                                placeholder = { Text("Example: Hemoglobin, WBC") },
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = resultValue,
                                onValueChange = { resultValue = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Result Value *") },
                                placeholder = { Text("Example: 13.5") },
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = unit,
                                onValueChange = { unit = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Unit") },
                                placeholder = { Text("Example: g/dL") },
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = referenceRange,
                                onValueChange = { referenceRange = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Reference Range") },
                                placeholder = { Text("Example: 12.0 - 16.0") },
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = methodology,
                                onValueChange = { methodology = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Methodology") },
                                placeholder = { Text("Example: Electrical Impedance") },
                                singleLine = true
                            )

                            Button(
                                onClick = {
                                    val tid = selectedTestId ?: return@Button
                                    onAddParameter(
                                        TestParameterEntity(
                                            testId = tid,
                                            parameterName = parameterName.trim(),
                                            resultValue = resultValue.trim(),
                                            unit = unit.trim(),
                                            referenceRange = referenceRange.trim(),
                                            methodology = methodology.trim(),
                                            createdAt = System.currentTimeMillis()
                                        )
                                    )
                                    parameterName = ""
                                    resultValue = ""
                                    unit = ""
                                    referenceRange = ""
                                    methodology = ""
                                },
                                enabled = selectedTestId != null &&
                                    parameterName.isNotBlank() && resultValue.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Add Custom Parameter")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PatientRegistrationForm(
    modifier: Modifier,
    savedPatientId: Long?,
    patients: List<PatientEntity>,
    onBack: () -> Unit,
    onSave: (PatientEntity, List<String>) -> Unit
) {
    var titlePrefix by rememberSaveable { mutableStateOf("Mr.") }
    var name by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf("Male") }
    var mobile by rememberSaveable { mutableStateOf("") }
    var doctor by rememberSaveable { mutableStateOf("") }
    var selectedUmr by rememberSaveable { mutableStateOf("") }
    var showTitleMenu by remember { mutableStateOf(false) }
    var showGenderMenu by remember { mutableStateOf(false) }

    var oldPatientSearchText by rememberSaveable { mutableStateOf("") }
    var showOldPatientMenu by remember { mutableStateOf(false) }

    var testSearchText by rememberSaveable { mutableStateOf("") }
    val selectedTestNames = remember { mutableStateListOf<String>() }

    val context = androidx.compose.ui.platform.LocalContext.current
    val regVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK && result.data != null) {
            val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            if (!matches.isNullOrEmpty()) {
                val voiceText = matches[0]
                Toast.makeText(context, "🎙️ SURYA Heard: \"$voiceText\"", Toast.LENGTH_LONG).show()

                val details = com.surya.diagnostics.ai.JarvisVoiceAssistant.parseVoicePatientDetails(voiceText)
                if (!details.name.isNullOrBlank()) name = details.name
                if (details.age != null) age = details.age.toString()
                if (!details.gender.isNullOrBlank()) gender = details.gender
                if (!details.mobile.isNullOrBlank()) mobile = details.mobile

                val foundTests = com.surya.diagnostics.ai.JarvisVoiceAssistant.parseVoiceCommandForTests(voiceText)
                foundTests.forEach { testFullName ->
                    if (!selectedTestNames.contains(testFullName)) selectedTestNames.add(testFullName)
                }

                com.surya.diagnostics.ai.JarvisVoiceAssistant.speak("Boss, processed voice details.")
            }
        }
    }

    val filteredCatalog = MASTER_TEST_CATALOG.filter {
        testSearchText.isBlank() || it.contains(testSearchText, ignoreCase = true)
    }

    val isValid = name.isNotBlank() && age.toIntOrNull() != null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) {
                    Text("Back")
                }

                Text(
                    text = "Patient Registration & Sample Collection",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box {
                        OutlinedTextField(
                            value = oldPatientSearchText,
                            onValueChange = { 
                                oldPatientSearchText = it
                                showOldPatientMenu = it.isNotBlank()
                            },
                            label = { Text("Search Existing Patient by Name/Mobile") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        DropdownMenu(
                            expanded = showOldPatientMenu && patients.any { it.name.contains(oldPatientSearchText, true) || it.mobile.contains(oldPatientSearchText, true) },
                            onDismissRequest = { showOldPatientMenu = false },
                            modifier = Modifier.fillMaxWidth(0.9f).heightIn(max = 200.dp)
                        ) {
                            patients.filter { it.name.contains(oldPatientSearchText, true) || it.mobile.contains(oldPatientSearchText, true) }
                                .take(10)
                                .forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text("${p.name} - ${p.mobile} (UMR: ${p.umrNo.ifBlank { p.id }})") },
                                        onClick = {
                                            val potentialTitle = "^(Mr\\.|Mrs\\.|Master\\.|Miss\\.|Dr\\.)\\s+".toRegex(RegexOption.IGNORE_CASE).find(p.name)?.value?.trim()
                                            name = if (potentialTitle != null) {
                                                titlePrefix = potentialTitle.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                                                p.name.substring(potentialTitle.length).trim()
                                            } else p.name
                                            
                                            age = p.age.split(" ").firstOrNull() ?: p.age
                                            gender = p.gender
                                            mobile = p.mobile
                                            doctor = p.referringDoctor
                                            selectedUmr = p.umrNo.ifBlank { p.id.toString() }
                                            
                                            oldPatientSearchText = ""
                                            showOldPatientMenu = false
                                        }
                                    )
                                }
                        }
                    }
                    
                    if (selectedUmr.isNotBlank()) {
                        Text(
                            text = "Selected UMR: $selectedUmr (New Bill will be generated)",
                            color = Navy,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = {
                            regVoiceLauncher.launch(com.surya.diagnostics.ai.JarvisVoiceAssistant.createSpeechIntent("SURYA AI: Speak (e.g. 'Patient Hari Age 30 Male', 'Add RBS, CBP')"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Navy),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🎙️ Speak Patient Details or Tests (SURYA AI)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Text(
                        text = savedPatientId?.let {
                            "Saved Patient ID: $it"
                        } ?: "Patient ID: Auto-generated on save",
                        color = Navy,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.width(105.dp)) {
                            OutlinedButton(
                                onClick = { showTitleMenu = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(titlePrefix, fontSize = 13.sp)
                            }

                            DropdownMenu(
                                expanded = showTitleMenu,
                                onDismissRequest = { showTitleMenu = false }
                            ) {
                                listOf("Mr.", "Mrs.", "Master.", "Miss.", "Dr.").forEach { prefix ->
                                    DropdownMenuItem(
                                        text = { Text(prefix) },
                                        onClick = {
                                            titlePrefix = prefix
                                            if (prefix == "Mr." || prefix == "Master.") gender = "Male"
                                            if (prefix == "Mrs." || prefix == "Miss.") gender = "Female"
                                            showTitleMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("Patient Name *") },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                autoCorrectEnabled = true
                            ),
                            singleLine = true
                        )
                    }

                    var ageType by rememberSaveable { mutableStateOf("Y") }
                    var showAgeTypeMenu by remember { mutableStateOf(false) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = age,
                            onValueChange = { input ->
                                val filtered = input.filter { character -> character.isDigit() }
                                age = filtered
                                val ageInt = filtered.toIntOrNull()
                                if (ageInt != null && ageType == "Y") {
                                    if (gender == "Male") {
                                        titlePrefix = if (ageInt < 15) "Master." else "Mr."
                                    } else if (gender == "Female") {
                                        titlePrefix = if (ageInt < 18) "Miss." else "Mrs."
                                    }
                                } else if (ageType == "M" || ageType == "D") {
                                    if (gender == "Male") titlePrefix = "Master."
                                    if (gender == "Female") titlePrefix = "Miss."
                                }
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text("Age *") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number
                            ),
                            singleLine = true
                        )

                        Box(modifier = Modifier.width(105.dp)) {
                            OutlinedButton(
                                onClick = { showAgeTypeMenu = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (ageType == "Y") "Years" else if (ageType == "M") "Months" else "Days", fontSize = 13.sp)
                            }

                            DropdownMenu(
                                expanded = showAgeTypeMenu,
                                onDismissRequest = { showAgeTypeMenu = false }
                            ) {
                                listOf("Years" to "Y", "Months" to "M", "Days" to "D").forEach { (label, code) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            ageType = code
                                            val ageInt = age.toIntOrNull()
                                            if (code == "M" || code == "D") {
                                                if (gender == "Male") titlePrefix = "Master."
                                                if (gender == "Female") titlePrefix = "Miss."
                                            } else if (code == "Y" && ageInt != null) {
                                                if (gender == "Male") titlePrefix = if (ageInt < 18) "Master." else "Mr."
                                                if (gender == "Female") titlePrefix = if (ageInt < 18) "Miss." else "Mrs."
                                            }
                                            showAgeTypeMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        OutlinedButton(
                            onClick = { showGenderMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Gender: $gender",
                                modifier = Modifier.weight(1f)
                            )
                            Text("Change")
                        }

                        DropdownMenu(
                            expanded = showGenderMenu,
                            onDismissRequest = {
                                showGenderMenu = false
                            }
                        ) {
                            listOf("Male", "Female", "Other").forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        gender = option
                                        val ageInt = age.toIntOrNull()
                                        if (option == "Male") {
                                            titlePrefix = if (ageInt != null && ageInt < 18) "Master." else "Mr."
                                        } else if (option == "Female") {
                                            titlePrefix = if (ageInt != null && ageInt < 18) "Miss." else "Mrs."
                                        }
                                        showGenderMenu = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = mobile,
                        onValueChange = {
                            mobile = it.filter { character ->
                                character.isDigit()
                            }.take(15)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Mobile Number") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone
                        ),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = doctor,
                        onValueChange = { doctor = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Referring Doctor") },
                        singleLine = true
                    )

                    HorizontalDivider()

                    Text(
                        text = "🧪 Order Tests for Patient (Sample Collection):",
                        fontWeight = FontWeight.Bold,
                        color = Navy,
                        fontSize = 15.sp
                    )

                    if (selectedTestNames.isNotEmpty()) {
                        Text("Selected Tests (${selectedTestNames.size}):", fontSize = 12.sp, color = Color.Gray)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            selectedTestNames.forEach { selectedName ->
                                SuggestionChip(
                                    onClick = { selectedTestNames.remove(selectedName) },
                                    label = { Text("$selectedName ✖", fontSize = 12.sp) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = testSearchText,
                        onValueChange = { testSearchText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Search Test Catalog (e.g. CBC, MP, Widal, LFT)") },
                        placeholder = { Text("Type to search tests...") },
                        singleLine = true
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (testSearchText.isNotBlank()) {
                            val customSearchName = testSearchText.trim()
                            val isCustomSelected = selectedTestNames.contains(customSearchName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isCustomSelected) selectedTestNames.remove(customSearchName)
                                        else {
                                            selectedTestNames.add(customSearchName)
                                            testSearchText = ""
                                        }
                                    }
                                    .background(Color(0xFFE8F5E9), shape = RoundedCornerShape(6.dp))
                                    .padding(vertical = 6.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("➕ Add Custom Test: \"$customSearchName\"", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), fontSize = 13.sp)
                            }
                            HorizontalDivider()
                        }

                        filteredCatalog.forEach { testFullName ->
                            val isSelected = selectedTestNames.contains(testFullName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isSelected) selectedTestNames.remove(testFullName)
                                        else selectedTestNames.add(testFullName)
                                    }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (!selectedTestNames.contains(testFullName)) selectedTestNames.add(testFullName)
                                        } else {
                                            selectedTestNames.remove(testFullName)
                                        }
                                    }
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    testFullName,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Navy else Color.Black
                                )
                            }
                        }
                    }

                    Text(
                        text = "Registration: ${formatDate(System.currentTimeMillis())}",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )

                    Button(
                        onClick = {
                            val fullName = if (name.startsWith(titlePrefix)) name.trim() else "$titlePrefix ${name.trim()}".trim()
                            val newPatient = PatientEntity(
                                id = 0,
                                umrNo = selectedUmr.ifBlank { "" },
                                name = fullName,
                                age = age.trim(),
                                gender = if (ageType == "Y") gender else if (ageType == "M") "Months / $gender" else "Days / $gender",
                                mobile = mobile.trim(),
                                referringDoctor = doctor.trim(),
                                registeredAt = System.currentTimeMillis()
                            )
                            onSave(newPatient, selectedTestNames.toList())
                        },
                        enabled = isValid,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Patient & Order Tests")
                    }
                }
            }
        }
    }
}






@Suppress("unused")
@Composable
fun PatientCard(patient: PatientEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "#${patient.id} • ${patient.name}",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Navy
            )

            Text(
                text = "${patient.age} years • ${patient.gender}",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = Color(0xFF0F172A)
            )

            if (patient.mobile.isNotBlank()) {
                Text(
                    text = patient.mobile,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFF0F172A)
                )
            }

            Text(
                text = formatDate(patient.registeredAt),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E293B)
            )
        }
    }
}

@Composable
fun WorkFlowModuleCard(
    title: String,
    subtitle: String,
    icon: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(icon, fontSize = 22.sp)
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Navy)
            Text(subtitle, fontSize = 11.sp, color = Color.Gray)
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp)
        ) {
            Text(
                text = title,
                color = Color.Gray,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Navy
            )
        }
    }
}

@Composable
fun ActionCard(
    title: String,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(20.dp),
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp
        )
    }
}

fun getTestPrice(testName: String): Int {
    val upper = testName.uppercase(Locale.getDefault())
    return when {
        upper.contains("CBC") || upper.contains("CBP") -> 350
        upper.contains("LFT") || upper.contains("LIVER") -> 650
        upper.contains("RFT") || upper.contains("KFT") || upper.contains("RENAL") -> 550
        upper.contains("LIPID") || upper.contains("CHOLESTEROL") -> 500
        upper.contains("THYROID") || upper.contains("T3") -> 450
        upper.contains("HBA1C") -> 400
        upper.contains("SE") || upper.contains("ELECTROLYTE") -> 400
        upper.contains("SUGAR") || upper.contains("GLUCOSE") || upper.contains("FBS") || upper.contains("PPBS") || upper.contains("RBS") -> 100
        upper.contains("DENGUE") || upper.contains("WIDAL") || upper.contains("CRP") -> 300
        upper.contains("VITAMIN") -> 800
        else -> 300
    }
}

private fun createPatientBillPdf(
    context: android.content.Context,
    patient: PatientEntity,
    tests: List<LabTestEntity>,
    testPrices: Map<Long, Int>,
    discountPercent: Int,
    paymentMode: String
): File {
    val suryaLisDir = File(context.getExternalFilesDir(null), "SURYA LIS")
    if (!suryaLisDir.exists()) suryaLisDir.mkdirs()

    val patientNameUpper = patient.name.trim().uppercase(Locale.getDefault())
    val doctorNameUpper = patient.referringDoctor.trim().uppercase(Locale.getDefault())
    val safeName = patientNameUpper.replace(Regex("[^A-Za-z0-9_]"), "_")
    val fileName = "BILL_${patient.id}_${safeName}.pdf"
    val outputFile = File(suryaLisDir, fileName)

    val pdf = PdfDocument()
    val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
    val canvas = page.canvas

    val rawSeal = BitmapFactory.decodeResource(context.resources, R.drawable.surya_seal)
    val sealBitmap = rawSeal?.let { removeGreyBackground(it) }

    val serifNormal = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL)
    val serifBold = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 15f
        typeface = serifBold
        color = android.graphics.Color.BLACK
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 9.5f
        typeface = serifNormal
        color = android.graphics.Color.BLACK
    }
    val boldPaint = Paint(bodyPaint).apply { typeface = serifBold }
    val smallPaint = Paint(bodyPaint).apply { textSize = 8f }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }

    val currentPrintTime = SimpleDateFormat("dd-MMM-yyyy hh:mm a", Locale.getDefault()).format(Date())
    val formattedBillNo = if (patient.id in 63830000L until 90000000L) (patient.id + 27500000L).toString() else patient.id.toString()
    val rawUmr = patient.umrNo.ifBlank { patient.id.toString() }
    val umrNo = "P-MR$rawUmr"
    val gbnNo = "GBN${rawUmr.takeLast(6)}"

    // 1. Official Header
    canvas.drawText("SURYA DIAGNOSTICS", 210f, 40f, titlePaint)
    canvas.drawText("(Computerised Laboratory Information System)", 185f, 53f, boldPaint)
    canvas.drawText("H No. 10-236, Adithya Ram Complex, Korrapadu Road, Near Petrol Bunk, Proddatur,", 130f, 65f, smallPaint)
    canvas.drawText("Kadapa, Andhra Pradesh - 516360 | Phone: +91 63834 56268", 165f, 76f, smallPaint)

    canvas.drawRect(40f, 85f, 555f, 103f, borderPaint)
    canvas.drawText("OPD REGISTRATION AND BILLING", 205f, 98f, boldPaint)

    // 2. Patient Information Grid Box (5 Rows)
    val boxTop = 108f
    val boxBottom = boxTop + 75f
    canvas.drawRect(40f, boxTop, 555f, boxBottom, borderPaint)

    // Column dividers
    canvas.drawLine(115f, boxTop, 115f, boxBottom, borderPaint)
    canvas.drawLine(330f, boxTop, 330f, boxBottom, borderPaint)
    canvas.drawLine(410f, boxTop, 410f, boxBottom, borderPaint)

    // Row 1
    canvas.drawText("UMR #", 42f, boxTop + 12f, boldPaint)
    canvas.drawText(": $umrNo", 118f, boxTop + 12f, bodyPaint)
    canvas.drawText("Receipt No", 332f, boxTop + 12f, boldPaint)
    canvas.drawText(": $formattedBillNo", 412f, boxTop + 12f, boldPaint)
    canvas.drawLine(40f, boxTop + 15f, 555f, boxTop + 15f, borderPaint)

    // Row 2
    canvas.drawText("Patient Name", 42f, boxTop + 27f, boldPaint)
    canvas.drawText(": $patientNameUpper", 118f, boxTop + 27f, boldPaint)
    canvas.drawText("Age/Sex", 332f, boxTop + 27f, boldPaint)
    canvas.drawText(": ${patient.age}Y(x) / ${patient.gender}", 412f, boxTop + 27f, bodyPaint)
    canvas.drawLine(40f, boxTop + 30f, 555f, boxTop + 30f, borderPaint)

    // Row 3
    canvas.drawText("Patient Type", 42f, boxTop + 42f, boldPaint)
    canvas.drawText(": ${paymentMode.uppercase(Locale.getDefault())}", 118f, boxTop + 42f, bodyPaint)
    canvas.drawText("Group Bill No", 332f, boxTop + 42f, boldPaint)
    canvas.drawText(": $gbnNo", 412f, boxTop + 42f, bodyPaint)
    canvas.drawLine(40f, boxTop + 45f, 555f, boxTop + 45f, borderPaint)

    // Row 4
    canvas.drawText("Ref By", 42f, boxTop + 57f, boldPaint)
    canvas.drawText(": ${doctorNameUpper.ifBlank { "WALKIN" }}", 118f, boxTop + 57f, bodyPaint)
    canvas.drawText("Bill Date", 332f, boxTop + 57f, boldPaint)
    canvas.drawText(": $currentPrintTime", 412f, boxTop + 57f, bodyPaint)
    canvas.drawLine(40f, boxTop + 60f, 555f, boxTop + 60f, borderPaint)

    // Row 5
    canvas.drawText("Consultant", 42f, boxTop + 72f, boldPaint)
    canvas.drawText(": ${doctorNameUpper.ifBlank { "SELF" }}", 118f, boxTop + 72f, bodyPaint)
    canvas.drawText("Phone No", 332f, boxTop + 72f, boldPaint)
    canvas.drawText(": ${patient.mobile.ifBlank { "-" }}", 412f, boxTop + 72f, bodyPaint)

    // 3. Main Investigation Table (No Test Code Column)
    val tableTop = boxBottom + 12f
    canvas.drawRect(40f, tableTop, 555f, tableTop + 16f, borderPaint)

    canvas.drawText("S No", 45f, tableTop + 12f, boldPaint)
    canvas.drawText("Name of Investigation / Procedure", 75f, tableTop + 12f, boldPaint)
    canvas.drawText("Bill No", 370f, tableTop + 12f, boldPaint)
    canvas.drawText("Qty", 435f, tableTop + 12f, boldPaint)
    canvas.drawText("Rate", 465f, tableTop + 12f, boldPaint)
    canvas.drawText("Amount", 515f, tableTop + 12f, boldPaint)

    // Vertical dividers in table header
    canvas.drawLine(70f, tableTop, 70f, tableTop + 16f, borderPaint)
    canvas.drawLine(365f, tableTop, 365f, tableTop + 16f, borderPaint)
    canvas.drawLine(430f, tableTop, 430f, tableTop + 16f, borderPaint)
    canvas.drawLine(460f, tableTop, 460f, tableTop + 16f, borderPaint)
    canvas.drawLine(510f, tableTop, 510f, tableTop + 16f, borderPaint)

    var y = tableTop + 30f
    var subtotal = 0
    tests.forEachIndexed { idx, test ->
        val price = testPrices[test.id] ?: getTestPrice(test.testName)
        subtotal += price

        canvas.drawText("${idx + 1}", 48f, y, bodyPaint)
        canvas.drawText(test.testName, 75f, y, boldPaint)
        canvas.drawText("P-OB$formattedBillNo", 370f, y, bodyPaint)
        canvas.drawText("1", 440f, y, bodyPaint)
        canvas.drawText(String.format(Locale.US, "%.2f", price.toFloat()), 465f, y, bodyPaint)
        canvas.drawText(String.format(Locale.US, "%.2f", price.toFloat()), 515f, y, boldPaint)

        y += 18f
    }

    val discountAmount = (subtotal * discountPercent) / 100
    val netTotal = (subtotal - discountAmount).coerceAtLeast(0)

    // 4. Totals (Right Aligned)
    val totalsY = y + 10f
    canvas.drawText("Gross Amount :  ${String.format(Locale.US, "%.2f", subtotal.toFloat())}", 415f, totalsY, boldPaint)
    canvas.drawText("Net Amount :  ${String.format(Locale.US, "%.2f", netTotal.toFloat())}", 415f, totalsY + 14f, boldPaint)
    canvas.drawText("Receipt Amount :  ${String.format(Locale.US, "%.2f", netTotal.toFloat())}", 415f, totalsY + 28f, boldPaint)

    // 5. Payment Details Section
    val payTop = totalsY + 45f
    canvas.drawRect(40f, payTop, 555f, payTop + 40f, borderPaint)
    canvas.drawRect(40f, payTop, 555f, payTop + 14f, borderPaint)
    canvas.drawText("PAYMENT DETAILS", 245f, payTop + 10f, boldPaint)

    canvas.drawLine(130f, payTop + 14f, 130f, payTop + 40f, borderPaint)
    canvas.drawLine(270f, payTop + 14f, 270f, payTop + 40f, borderPaint)
    canvas.drawLine(440f, payTop + 14f, 440f, payTop + 40f, borderPaint)

    canvas.drawText("PAYMENT MODE", 45f, payTop + 24f, boldPaint)
    canvas.drawText("BANK NAME", 140f, payTop + 24f, boldPaint)
    canvas.drawText("TRANSACTION", 280f, payTop + 24f, boldPaint)
    canvas.drawText("AMOUNT", 460f, payTop + 24f, boldPaint)

    canvas.drawLine(40f, payTop + 27f, 555f, payTop + 27f, borderPaint)

    canvas.drawText(paymentMode.uppercase(Locale.getDefault()), 45f, payTop + 37f, bodyPaint)
    canvas.drawText("CANARA BANK", 140f, payTop + 37f, bodyPaint)
    canvas.drawText("2604752326", 280f, payTop + 37f, bodyPaint)
    canvas.drawText(String.format(Locale.US, "%.2f", netTotal.toFloat()), 460f, payTop + 37f, boldPaint)

    // 6. Footer Section (Barcodes & Official Seal Over Authorized Signatory)
    val footerTop = payTop + 55f
    canvas.drawRect(40f, footerTop, 555f, footerTop + 60f, borderPaint)

    val barcodeBitmap = generateSampleBarcode("${patient.id}")
    if (barcodeBitmap != null) {
        canvas.drawBitmap(barcodeBitmap, null, Rect(45, (footerTop + 5f).toInt(), 160, (footerTop + 25f).toInt()), null)
    }
    canvas.drawText(umrNo, 45f, footerTop + 32f, bodyPaint)
    canvas.drawText("Created By : NAGENDRA KUMAR", 45f, footerTop + 43f, smallPaint)
    canvas.drawText("Print By : SURYA_MOBILE", 45f, footerTop + 53f, smallPaint)

    // Official Seal stamped right over (Authorized Signatory) at center
    if (sealBitmap != null) {
        canvas.drawBitmap(sealBitmap, null, Rect(245, (footerTop - 15f).toInt(), 335, (footerTop + 55f).toInt()), null)
    }
    canvas.drawText("(Authorized Signatory)", 235f, footerTop + 50f, boldPaint)

    val billBarcodeBitmap = generateSampleBarcode("P-OB$formattedBillNo")
    if (billBarcodeBitmap != null) {
        canvas.drawBitmap(billBarcodeBitmap, null, Rect(440, (footerTop + 5f).toInt(), 550, (footerTop + 25f).toInt()), null)
    }
    canvas.drawText("P-OB$formattedBillNo", 440f, footerTop + 32f, bodyPaint)
    canvas.drawText("Create Date : $currentPrintTime", 440f, footerTop + 43f, smallPaint)
    canvas.drawText("Print Date : $currentPrintTime", 440f, footerTop + 53f, smallPaint)

    pdf.finishPage(page)
    FileOutputStream(outputFile).use { out -> pdf.writeTo(out) }
    pdf.close()

    return outputFile
}

@Composable
fun PatientBillDialog(
    patient: PatientEntity,
    tests: List<LabTestEntity>,
    onDismiss: () -> Unit,
    onConfirmBill: (Map<Long, Int>, Int, String) -> Unit
) {
    val testPricesState = remember(tests) {
        mutableStateMapOf<Long, Int>().apply {
            tests.forEach { put(it.id, getTestPrice(it.testName)) }
        }
    }
    var discountInput by rememberSaveable { mutableStateOf("0") }
    var selectedPaymentMode by rememberSaveable { mutableStateOf("CASH") }

    val subtotal = tests.sumOf { testPricesState[it.id] ?: getTestPrice(it.testName) }
    val discount = discountInput.toIntOrNull() ?: 0
    val netTotal = (subtotal - discount).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("🧾 Patient Cash Bill & Invoice", fontWeight = FontWeight.Bold, color = Navy, fontSize = 18.sp)
                Text("Patient: ${patient.name}  •  ID: #${patient.id}", fontSize = 12.sp, color = Color.Gray)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider()

                Text("Investigation Fees (Rs.):", fontWeight = FontWeight.Bold, fontSize = 13.sp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tests.forEach { test ->
                        val currentPrice = testPricesState[test.id] ?: getTestPrice(test.testName)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(test.testName, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            OutlinedTextField(
                                value = currentPrice.toString(),
                                onValueChange = { input ->
                                    val price = input.filter { it.isDigit() }.toIntOrNull() ?: 0
                                    testPricesState[test.id] = price
                                },
                                modifier = Modifier.width(90.dp),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Subtotal:", fontWeight = FontWeight.Bold)
                    Text("Rs. $subtotal.00", fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Discount (%):")
                    OutlinedTextField(
                        value = discountInput,
                        onValueChange = { input -> discountInput = input.filter { it.isDigit() } },
                        modifier = Modifier.width(100.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("NET AMOUNT:", fontWeight = FontWeight.Bold, color = Navy, fontSize = 15.sp)
                    Text("Rs. $netTotal.00", fontWeight = FontWeight.Bold, color = Navy, fontSize = 15.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mode:", fontSize = 12.sp)
                    listOf("CASH", "UPI / PhonePe", "CARD").forEach { mode ->
                        FilterChip(
                            selected = selectedPaymentMode == mode,
                            onClick = { selectedPaymentMode = mode },
                            label = { Text(mode, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmBill(testPricesState.toMap(), discount, selectedPaymentMode)
                    onDismiss()
                }
            ) {
                Text("Generate Bill PDF")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

fun formatDate(timeMillis: Long): String {
    return SimpleDateFormat(
        "dd MMM yyyy, hh:mm a",
        Locale.getDefault()
    ).format(Date(timeMillis))
}

fun generateAiResultInterpretation(parameters: List<TestParameterEntity>): String {
    val notes = mutableListOf<String>()

    parameters.forEach { param ->
        val flag = evaluateResultFlag(param.resultValue, param.referenceRange)
        val name = param.parameterName.uppercase(Locale.getDefault())

        if (flag == ResultFlag.HIGH) {
            when {
                name.contains("BILIRUBIN") || name.contains("SGPT") || name.contains("SGOT") ->
                    notes.add("Elevated Liver Enzymes / Bilirubin (${param.parameterName}: ${param.resultValue}). Suggestive of Hepatic stress. Clinical correlation advised.")
                name.contains("CREATININE") || name.contains("UREA") || name.contains("URIC") ->
                    notes.add("Elevated Renal Biomarkers (${param.parameterName}: ${param.resultValue}). Nephrology correlation recommended.")
                name.contains("CHOLESTEROL") || name.contains("TRIGLYCERIDE") || name.contains("LDL") ->
                    notes.add("Lipid Profile Elevation (${param.parameterName}: ${param.resultValue}). Lifestyle modification & lipid management advised.")
                name.contains("HBA1C") ->
                    notes.add("Elevated Glycated Hemoglobin (${param.resultValue}%). Indicates Sub-optimal / Poor Glycemic Control over past 3 months.")
                name.contains("GLUCOSE") || name.contains("SUGAR") || name.contains("FBS") || name.contains("PPBS") ->
                    notes.add("Hyperglycemia detected (${param.parameterName}: ${param.resultValue} mg/dL). Physician consultation recommended.")
                name.contains("TLC") || name.contains("WBC") ->
                    notes.add("Leukocytosis (${param.resultValue}). Suggestive of Inflammatory / Infective Response.")
                name.contains("CRP") || name.contains("ESR") ->
                    notes.add("Elevated Inflammatory Markers (${param.parameterName}: ${param.resultValue}).")
            }
        } else if (flag == ResultFlag.LOW) {
            when {
                name.contains("HEMOGLOBIN") || name.contains("HB") ->
                    notes.add("Anemia / Low Hemoglobin (${param.resultValue} g/dL). Hematology evaluation & iron studies suggested.")
                name.contains("PLATELET") ->
                    notes.add("Thrombocytopenia / Low Platelet Count (${param.resultValue}). Clinical monitoring advised.")
                name.contains("POTASSIUM") || name.contains("SODIUM") ->
                    notes.add("Electrolyte Imbalance (${param.parameterName}: ${param.resultValue} mmol/L). Clinical correlation recommended.")
            }
        }
    }

    return buildString {
        if (notes.isEmpty()) {
            append("✓ No significant abnormal / critical parameters identified in this test report.")
        } else {
            append("⚠️ Abnormal clinical findings identified:\n")
            notes.forEach { note ->
                append("• $note\n")
            }
            append("\n(Disclaimer: This is an AI-generated clinical summary based on mathematical reference ranges. It does not replace a physician's formal diagnosis.)")
        }
    }
}

fun sharePdfToWhatsApp(
    context: android.content.Context,
    patient: PatientEntity,
    tests: List<LabTestEntity>,
    parameters: List<TestParameterEntity>
) {
    runCatching {
        val pdfFile = createPatientReportPdf(context, patient, tests, parameters, withHeader = true, withWatermark = true)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        
        val qrPrefs = context.getSharedPreferences("surya_qr_prefs", android.content.Context.MODE_PRIVATE)
        val securePdfUrl = qrPrefs.getString("qr_url_${patient.id}", null)
        val patientToken = java.util.UUID.nameUUIDFromBytes("${patient.id}_${patient.registeredAt}".toByteArray()).toString().take(12)
        val webLink = "https://suryadiagnostics-b490e.web.app/report.html?id=${patient.id}&token=$patientToken"

        // Ensure live report data is immediately available on Cloud Firestore
        com.surya.diagnostics.sync.FirebaseReportManager.syncReportToFirestore(context, patient, tests, parameters)

        // Auto background upload & retry to Cloudflare R2
        val scope = CoroutineScope(Dispatchers.IO)
        scope.launch {
            runCatching {
                var url = com.surya.diagnostics.sync.CloudflareR2Manager.uploadPdfReport(context, pdfFile, patient.id)
                var attempts = 1
                while (url == null && attempts < 3) {
                    attempts++
                    kotlinx.coroutines.delay(1.seconds)
                    url = com.surya.diagnostics.sync.CloudflareR2Manager.uploadPdfReport(context, pdfFile, patient.id)
                }
                if (url != null) {
                    qrPrefs.edit { putString("qr_url_${patient.id}", url) }
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("reports").document(patient.id.toString()).update("pdfDownloadUrl", url)
                }
            }
        }

        val reportLink = securePdfUrl.takeIf { !it.isNullOrBlank() } ?: webLink
        
        val message = """
Dear ${patient.name},
Thanks for choosing Surya Diagnostics, PRODDATUR.

Your lab reports are ready! 
You can view or download your detailed report using this secure web link:
🌐 👉 $reportLink

(Please find the PDF document attached below).

If you have any queries, please feel free to contact us at 6383456268.
        """.trimIndent()

        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        val clip = ClipData.newPlainText("Surya Diagnostics Message", message)
        @Suppress("UsePropertyAccessSyntax")
        clipboard?.setPrimaryClip(clip)

        Toast.makeText(
            context,
            "📋 Message copied! Long-press & Paste into WhatsApp chat.",
            Toast.LENGTH_LONG
        ).show()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, "Share Report via WhatsApp"))
    }.onFailure {
        Toast.makeText(context, "Could not share report via WhatsApp: ${it.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun formatReportSearchDate(timeMillis: Long): String =
    SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date(timeMillis))

fun getDepartmentForTest(testName: String): String {
    val upper = testName.trim().uppercase(Locale.getDefault())
    return when {
        upper.contains("WIDAL") || upper.contains("TYPHOID") || upper.contains("TYPHIDOT") ||
        upper.contains("SEROLOGY") || upper.contains("DENGUE") ||
        upper.contains("HIV") || upper.contains("HBSAG") || upper.contains("HCV") ||
        upper.contains("VDRL") || upper.contains("RPR") ||
        upper.contains("ASO") || upper.contains("IMMUNO") || upper.contains("TORCH") -> "DEPARTMENT OF SEROLOGY"

        upper.contains("CRP") || upper.contains("RA TEST") || upper.contains("RA FACTOR") || upper.contains("HBA1C") || upper.contains("GLYCATED") || upper.contains("GLYCOSYLATED") ||
        upper.contains("LIVER") || upper.contains("LFT") ||
        upper.contains("RENAL") || upper.contains("RFT") || upper.contains("KFT") || upper.contains("KIDNEY") ||
        upper.contains("LIPID") || upper.contains("CHOLESTEROL") ||
        upper.contains("ELECTROLYTE") || upper.contains("SE") || upper.contains("SODIUM") || upper.contains("POTASSIUM") ||
        upper.contains("SUGAR") || upper.contains("GLUCOSE") || upper.contains("FBS") || upper.contains("PPBS") || upper.contains("RBS") || upper.contains("DIABET") ||
        upper.contains("THYROID") || upper.contains("T3") || upper.contains("TSH") ||
        upper.contains("CALCIUM") || upper.contains("VITAMIN") || upper.contains("AMYLASE") || upper.contains("LIPASE") ||
        upper.contains("UREA") || upper.contains("CREATININE") || upper.contains("MAGNES") || upper.contains("MANGNES") || upper.contains("URIC") || upper.contains("BUN") ||
        upper.contains("FERRITIN") || upper.contains("DIMER") || upper.contains("TROPONIN") || upper.contains("LDH") ||
        upper.contains("BIOCHEMISTRY") -> "DEPARTMENT OF BIOCHEMISTRY"

        upper.contains("CBC") || upper.contains("CBP") || upper.contains("HAEMATOLOGY") ||
        upper.contains("HEMATOLOGY") || upper.contains("HEMOGLOBIN") || upper.contains(" HB") || upper.contains("HB ") ||
        upper.contains("BLOOD COUNT") ||
        upper.contains("ESR") || upper.contains("PLATELET") || upper.contains("AEC") -> "DEPARTMENT OF HAEMATOLOGY"

        upper.contains("MALARIA") || upper.contains("MP") || upper.contains("URINE") || upper.contains("STOOL") || upper.contains("SEMEN") ||
        upper.contains("CLINICAL PATHOLOGY") -> "DEPARTMENT OF CLINICAL PATHOLOGY"

        else -> "DEPARTMENT OF CLINICAL PATHOLOGY"
    }
}

private fun removeGreyBackground(source: Bitmap): Bitmap {
    val width = source.width
    val height = source.height
    val transparentBitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)

    for (i in pixels.indices) {
        val pixel = pixels[i]
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF

        if (r > 180 && g > 180 && b > 180) {
            pixels[i] = android.graphics.Color.TRANSPARENT
        }
    }

    transparentBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    return transparentBitmap
}

private fun generateQrCode(text: String): Bitmap? {
    return runCatching {
        val bitMatrix = QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            150,
            150
        )
        val width = bitMatrix.width
        val height = bitMatrix.height
        val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap[x, y] = if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }
        bitmap
    }.getOrNull()
}

private fun generateSampleBarcode(text: String, width: Int = 160, height: Int = 35): Bitmap? {
    return runCatching {
        val bitMatrix = com.google.zxing.oned.Code128Writer().encode(
            text,
            BarcodeFormat.CODE_128,
            width,
            height
        )
        val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap[x, y] = if (bitMatrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }
        bitmap
    }.getOrNull()
}

@Suppress("UNUSED_PARAMETER")
fun createPatientReportPdf(
    context: android.content.Context,
    patient: PatientEntity,
    tests: List<LabTestEntity>,
    parameters: List<TestParameterEntity>,
    withHeader: Boolean,
    withWatermark: Boolean = true
): File {
    val suryaLisDir = File(context.getExternalFilesDir(null), "SURYA LIS")
    if (!suryaLisDir.exists()) suryaLisDir.mkdirs()

    val patientNameUpper = patient.name.trim().uppercase(Locale.getDefault())
    val doctorNameUpper = patient.referringDoctor.trim().uppercase(Locale.getDefault())
    val safeName = patientNameUpper.replace(Regex("[^A-Za-z0-9_]"), "_")
    val fileName = "${patient.id}_${safeName}.pdf"
    val outputFile = File(suryaLisDir, fileName)

    data class ReportRow(
        val section: String? = null,
        val parameter: TestParameterEntity? = null
    )
    
    val patientToken = java.util.UUID.nameUUIDFromBytes("${patient.id}_${patient.registeredAt}".toByteArray()).toString().take(12)
    val webLink = "https://suryadiagnostics-b490e.web.app/report.html?id=${patient.id}&token=$patientToken"

    // Always encode permanent Web Report URL into QR Code for 100% reliable camera scanning
    val verificationUrl = webLink
    
    val qrCodeBitmap = generateQrCode(verificationUrl)

    val pdf = PdfDocument()
    
    // Using full resolution for letterhead to avoid blur, compression is not an issue with Drive
    val letterhead = BitmapFactory.decodeResource(context.resources, R.drawable.surya_letterhead)
    val rawSealBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.surya_seal)
    val sealBitmap: Bitmap? = rawSealBitmap?.let { removeGreyBackground(it) }
    val barcodeBitmap = generateSampleBarcode("${patient.id}")

    val serifNormal = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL)
    val serifBold = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)

    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 10f
        typeface = serifNormal
        color = android.graphics.Color.BLACK
    }
    val boldPaint = Paint(bodyPaint).apply {
        typeface = serifBold
    }
    val smallPaint = Paint(bodyPaint).apply {
        textSize = 8f
        typeface = serifNormal
    }
    val footerSmallPaint = Paint(bodyPaint).apply {
        textSize = 7f
        typeface = serifNormal
    }
    val footerBoldPaint = Paint(bodyPaint).apply {
        textSize = 7f
        typeface = serifBold
    }
    val redPaint = Paint(bodyPaint).apply {
        typeface = serifBold
        color = android.graphics.Color.rgb(190, 35, 35)
    }
    val bluePaint = Paint(bodyPaint).apply {
        typeface = serifBold
        color = android.graphics.Color.rgb(30, 136, 229)
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }

    data class PdfPageData(
        val departmentTitle: String,
        val pageRows: List<ReportRow>,
        val isDeptHbA1c: Boolean,
        val deptTests: List<LabTestEntity>
    )

    val departmentGroups = buildList {
        val hba1cTests = tests.filter { it.testName.uppercase(Locale.getDefault()).contains("HBA1C") }
        val nonHba1cTests = tests.filter { !it.testName.uppercase(Locale.getDefault()).contains("HBA1C") }

        nonHba1cTests.groupBy { getDepartmentForTest(it.testName) }
            .entries
            .sortedBy { (dept, _) -> departmentPriorityMap[dept] ?: 99 }
            .forEach { (dept, deptTestsList) ->
                add(dept to deptTestsList)
            }

        if (hba1cTests.isNotEmpty()) {
            add("DEPARTMENT OF BIOCHEMISTRY" to hba1cTests)
        }
    }

    val allPdfPages = buildList {
        departmentGroups.forEach { (departmentTitle, deptTests) ->
            val sortedDeptTests = deptTests.sortedWith(Comparator { t1, t2 ->
                val u1 = t1.testName.uppercase(Locale.getDefault())
                val u2 = t2.testName.uppercase(Locale.getDefault())
                val isF1 = u1.contains("FBS") || u1.contains("FASTING")
                val isF2 = u2.contains("FBS") || u2.contains("FASTING")
                val isP1 = u1.contains("PPBS") || u1.contains("POST PRANDIAL")
                val isP2 = u2.contains("PPBS") || u2.contains("POST PRANDIAL")

                if (isF1 && !isF2) -1
                else if (!isF1 && isF2) 1
                else if (isP1 && !isP2) 1
                else if (!isP1 && isP2) -1
                else 0
            })

            val deptRows = buildList {
                sortedDeptTests.forEach { test ->
                    add(ReportRow(section = test.testName.uppercase(Locale.getDefault())))
                    val values = parameters.filter { it.testId == test.id }
                    if (values.isEmpty()) {
                        add(ReportRow(parameter = TestParameterEntity(
                            testId = test.id,
                            parameterName = "No result values entered",
                            resultValue = "-",
                            unit = "",
                            referenceRange = "",
                            methodology = "",
                            createdAt = 0
                        )))
                    } else {
                        values.forEach { add(ReportRow(parameter = it)) }
                    }
                }
            }

            val isDeptHba1c = deptTests.any { it.testName.uppercase(Locale.getDefault()).contains("HBA1C") }

            // Max 17 rows per page so test results stop nicely before footer/seal
            val chunkSize = when {
                isDeptHba1c -> 10
                else -> 17
            }

            deptRows.chunked(chunkSize).ifEmpty { listOf(emptyList()) }.forEach { pageRows ->
                add(PdfPageData(departmentTitle, pageRows, isDeptHba1c, deptTests))
            }
        }
    }

    val totalPages = allPdfPages.size.coerceAtLeast(1)

    allPdfPages.forEachIndexed { pageIndex, pageData ->
        val globalPageIndex = pageIndex + 1
        val departmentTitle = pageData.departmentTitle
        val pageRows = pageData.pageRows
        val deptTests = pageData.deptTests

        val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, globalPageIndex).create())
        val canvas = page.canvas

        // Watermark removed to prevent overlapping seal and report content

        if (withHeader) {
            canvas.drawBitmap(letterhead, null, Rect(0, 0, 595, 842), null)
        }

        // QR Code prints on all reports (with or without header)
        if (qrCodeBitmap != null) {
            canvas.drawBitmap(qrCodeBitmap, null, Rect(500, 15, 560, 75), null)
        }

        // Exact same margins so 'Without Header' aligns with pre-printed letterhead
        val titleY = 165f
        val boxTop = 180f
        val boxBottom = boxTop + 58f
        val separatorY = boxBottom + 25f
        val sectionY = separatorY + 19f
        val columnY = sectionY + 20f
        val rowStartY = columnY + 23f

        val mainTitle = "LABORATORY REPORT"
        val mainTitleWidth = boldPaint.measureText(mainTitle)
        val mainTitleStartX = (595f - mainTitleWidth) / 2f
        val mainTitleEndX = mainTitleStartX + mainTitleWidth

        canvas.drawText(mainTitle, mainTitleStartX, titleY, boldPaint)
        canvas.drawLine(mainTitleStartX, titleY + 3f, mainTitleEndX, titleY + 3f, borderPaint)

        canvas.drawRect(40f, boxTop, 555f, boxBottom, borderPaint)

        // Patient ID on top line inside box
        canvas.drawText("Patient ID", 42f, boxTop + 15f, boldPaint)
        canvas.drawText(": #${patient.id}", 122f, boxTop + 15f, bodyPaint)
        canvas.drawText("Sample Date", 350f, boxTop + 15f, boldPaint)
        canvas.drawText(": ${formatDate(patient.registeredAt)}", 430f, boxTop + 15f, bodyPaint)

        // Name below Patient ID
        canvas.drawText("Name", 42f, boxTop + 31f, boldPaint)
        canvas.drawText(": ${patient.name}", 122f, boxTop + 31f, bodyPaint)
        canvas.drawText("Report Date", 350f, boxTop + 31f, boldPaint)
        
        // If report is approved, show the time it was approved, else show last entry time
        val isFullyApproved = deptTests.isNotEmpty() && deptTests.all { it.isApproved }
        val reportTime = if (isFullyApproved) {
            deptTests.maxOfOrNull { it.approvedAt }.takeIf { it != null && it > 0L } ?: System.currentTimeMillis()
        } else {
            deptTests.maxOfOrNull { test ->
                parameters.filter { it.testId == test.id }.maxOfOrNull { it.createdAt } ?: test.createdAt
            } ?: patient.registeredAt
        }
        canvas.drawText(": ${formatDate(reportTime)}", 430f, boxTop + 31f, bodyPaint)

        // Age & Gender below Name
        canvas.drawText("Age / Gender", 42f, boxTop + 47f, boldPaint)
        canvas.drawText(": ${patient.age} Y / ${patient.gender}", 122f, boxTop + 47f, bodyPaint)
        canvas.drawText("Doctor Name", 350f, boxTop + 47f, boldPaint)
        canvas.drawText(": ${doctorNameUpper.ifBlank { "-" }}", 430f, boxTop + 47f, bodyPaint)

        canvas.drawLine(40f, separatorY, 555f, separatorY, borderPaint)

        val deptTextWidth = boldPaint.measureText(departmentTitle)
        val deptStartX = (595f - deptTextWidth) / 2f
        val deptEndX = deptStartX + deptTextWidth

        canvas.drawText(departmentTitle, deptStartX, sectionY, boldPaint)
        canvas.drawLine(deptStartX, sectionY + 3f, deptEndX, sectionY + 3f, borderPaint)

        canvas.drawText("Test Description", 42f, columnY, boldPaint)
        canvas.drawText("Result Value", 240f, columnY, boldPaint)
        canvas.drawText("Units", 330f, columnY, boldPaint)
        canvas.drawText("Reference Range", 420f, columnY, boldPaint)
        canvas.drawLine(40f, columnY + 4f, 555f, columnY + 4f, borderPaint)

        var y = rowStartY
        pageRows.forEach { row ->
            if (row.section != null) {
                if (y > rowStartY) y += 6f
                canvas.drawText(row.section, 42f, y, boldPaint)
            } else if (row.parameter != null) {
                val value = row.parameter
                canvas.drawText(value.parameterName, 42f, y, bodyPaint)
                val resultText = buildString {
                    append(value.resultValue)
                    val flag = evaluateResultFlag(value.resultValue, value.referenceRange)
                    if (flag == ResultFlag.HIGH) append(" H")
                    if (flag == ResultFlag.LOW) append(" L")
                }
                val flag = evaluateResultFlag(value.resultValue, value.referenceRange)
                var paintToUse = when (flag) {
                    ResultFlag.HIGH -> redPaint
                    ResultFlag.LOW -> bluePaint
                    ResultFlag.NORMAL -> bodyPaint
                }
                if (value.parameterName.uppercase(Locale.getDefault()).contains("HBA1C")) {
                    val hba1cVal = value.resultValue.toDoubleOrNull()
                    if (hba1cVal != null) {
                        paintToUse = if (hba1cVal >= 6.5) redPaint else bodyPaint
                    }
                }
                canvas.drawText(resultText, 240f, y, paintToUse)
                canvas.drawText(value.unit, 330f, y, bodyPaint)
                val refRange = value.referenceRange.ifBlank { "-" }
                if (refRange.length > 25 && refRange.contains("/")) {
                    val parts = refRange.split(" / ", "/")
                    canvas.drawText(parts[0].trim(), 420f, y, bodyPaint)
                    canvas.drawText(parts.drop(1).joinToString(" / ").trim(), 420f, y + 12f, bodyPaint)
                    y += 12f
                } else {
                    canvas.drawText(refRange, 420f, y, bodyPaint)
                }
            }
            y += 18f
        }

        val hasDeptHbA1c = pageRows.any {
            it.section?.uppercase(Locale.getDefault())?.contains("HBA1C") == true ||
            it.parameter?.parameterName?.uppercase(Locale.getDefault())?.contains("HBA1C") == true
        }

        if (hasDeptHbA1c) {
            val interpY = y + 10f
            canvas.drawText("INTERPRETATION::", 42f, interpY, boldPaint)

            val tableTop = interpY + 6f
            val tableBottom = tableTop + 145f

            canvas.drawRect(40f, tableTop, 555f, tableBottom, borderPaint)

            canvas.drawLine(210f, tableTop, 210f, tableBottom, borderPaint)
            canvas.drawLine(330f, tableTop, 330f, tableBottom, borderPaint)
            canvas.drawLine(440f, tableTop, 440f, tableBottom, borderPaint)

            canvas.drawLine(210f, tableTop + 16f, 555f, tableTop + 16f, borderPaint)

            canvas.drawText("HBA1C Value in %", 220f, tableTop + 12f, boldPaint)
            canvas.drawText("Average Glucose in mg/dL", 332f, tableTop + 12f, boldPaint)
            canvas.drawText("Impression", 460f, tableTop + 12f, boldPaint)

            val noteLines = listOf(
                "A hemoglobin A1c (HbA1c) test",
                "measures the amount of blood",
                "sugar (glucose) attached to",
                "hemoglobin. High levels may indicate",
                "diabetes, a chronic condition",
                "causing serious health issues.",
                "",
                "References:",
                "American Diabetes Association.",
                "Standards of medical care in",
                "diabetes. Diabetes Care."
            )
            var noteY = tableTop + 12f
            noteLines.forEach { line ->
                canvas.drawText(line, 45f, noteY, if (line.startsWith("References") || line.startsWith("A hemoglobin")) boldPaint else smallPaint)
                noteY += 10f
            }

            val hba1cData = listOf(
                Triple("4.0", "68", ""),
                Triple("4.5", "82", ""),
                Triple("5.0", "97", "Non-Diabetic"),
                Triple("5.5", "111", ""),
                Triple("6.0", "125", "Pre-Diabetic /"),
                Triple("6.5", "140", "Good Control"),
                Triple("7.0", "154", ""),
                Triple("7.5", "169", ""),
                Triple("8.0", "183", "Diabetic /"),
                Triple("8.5", "197", "Poor Control"),
                Triple("9.0", "212", ""),
                Triple("9.5", "226", ""),
                Triple("10.0", "240", "")
            )

            var rowY = tableTop + 26f
            hba1cData.forEach { (pct, glc, imp) ->
                canvas.drawText(pct, 260f, rowY, bodyPaint)
                canvas.drawText(glc, 370f, rowY, bodyPaint)
                if (imp.isNotBlank()) {
                    val isDiabetic = imp.contains("Diabetic /") || imp.contains("Poor Control")
                    canvas.drawText(imp, 445f, rowY, if (isDiabetic) redPaint else boldPaint)
                }
                rowY += 9.2f
            }
        }

        val footerY = 700f
        canvas.drawText("***End of Department Report***", 225f, footerY, bodyPaint)

        // Footer details (Barcode, Verified By, Print Dt, Seal) print on all reports
        if (barcodeBitmap != null) {
            canvas.drawBitmap(barcodeBitmap, null, Rect(40, (footerY - 24f).toInt(), 160, (footerY - 2f).toInt()), null)
        }

        val currentPrintTime = SimpleDateFormat("dd-MMM-yyyy hh:mm a", Locale.getDefault()).format(Date())

        var vY = footerY + 8f
        canvas.drawText("Verified By", 40f, vY, footerBoldPaint)
        vY += 9f
        canvas.drawText("Lab Incharge : NAGENDRA KUMAR", 40f, vY, footerSmallPaint)
        vY += 9f
        canvas.drawText("Print Dt : $currentPrintTime", 40f, vY, footerSmallPaint)

        if (sealBitmap != null) {
            canvas.drawBitmap(sealBitmap, null, Rect(420, (footerY - 90f).toInt(), 540, (footerY + 30f).toInt()), null)
        }

        canvas.drawText("Lab-Incharge", 445f, footerY + 30f, boldPaint)
        val pageNumberText = "Page $globalPageIndex of $totalPages"
        canvas.drawText(pageNumberText, 485f, 770f, bodyPaint)
        pdf.finishPage(page)
    }

    FileOutputStream(outputFile).use { output ->
        pdf.writeTo(output)
    }
    pdf.close()
    return outputFile
}


enum class ResultFlag {
    HIGH,
    LOW,
    NORMAL
}

private fun evaluateResultFlag(resultStr: String, referenceRange: String): ResultFlag {
    if (referenceRange.isBlank() || resultStr == "-") return ResultFlag.NORMAL
    
    if (referenceRange.contains("1:80", ignoreCase = true) || resultStr.contains("1:")) {
        val parsedTiterStr = resultStr.replace("1:", "").trim()
        val resultTiter = parsedTiterStr.toIntOrNull() ?: return ResultFlag.NORMAL
        return if (resultTiter > 80) ResultFlag.HIGH else ResultFlag.NORMAL
    }

    if (resultStr.contains(':')) return ResultFlag.NORMAL

    val numberPattern = Regex("-?\\d+(?:\\.\\d+)?")
    val resultMatch = numberPattern.find(resultStr)?.value?.toDoubleOrNull() ?: return ResultFlag.NORMAL
    val rangeNumbers = numberPattern.findAll(referenceRange)
        .mapNotNull { it.value.toDoubleOrNull() }
        .toList()

    if (rangeNumbers.size >= 2) {
        val minVal = rangeNumbers[0]
        val maxVal = rangeNumbers[1]

        return when {
            resultMatch > maxVal -> ResultFlag.HIGH
            resultMatch < minVal -> ResultFlag.LOW
            else -> ResultFlag.NORMAL
        }
    } else if (rangeNumbers.size == 1) {
        val refVal = rangeNumbers[0]

        if (referenceRange.contains("<")) {
            return if (resultMatch > refVal) ResultFlag.HIGH else ResultFlag.NORMAL
        } else if (referenceRange.contains(">")) {
            return if (resultMatch < refVal) ResultFlag.LOW else ResultFlag.NORMAL
        }
    }
    return ResultFlag.NORMAL
}

private fun sharePdf(context: android.content.Context, file: File) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("SURYA report", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share laboratory report"))
}

private fun openWebUrl(context: android.content.Context, url: String) {
    runCatching {
        val uri = url.toUri()
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure { primaryError ->
        runCatching {
            val uri = url.toUri()
            val intent = Intent(Intent.ACTION_VIEW, uri)
            val chooser = Intent.createChooser(intent, "Open in Browser").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure {
            Toast.makeText(context, "Could not open browser: ${primaryError.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun viewPdf(context: android.content.Context, file: File) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/pdf")
        clipData = ClipData.newRawUri("SURYA report", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Open laboratory report"))
}

private fun printPdf(context: android.content.Context, file: File) {
    val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as? android.print.PrintManager
    if (printManager != null) {
        val jobName = "Surya_Diagnostics_Report_${file.name}"
        val printAdapter = object : android.print.PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: android.print.PrintAttributes?,
                newAttributes: android.print.PrintAttributes,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = android.print.PrintDocumentInfo.Builder(file.name)
                    .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(android.print.PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, newAttributes != oldAttributes)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: android.os.ParcelFileDescriptor,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(file).use { inStream ->
                        FileOutputStream(destination.fileDescriptor).use { outStream ->
                            inStream.copyTo(outStream)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        
        try {
            printManager.print(jobName, printAdapter, null)
            Toast.makeText(context, "🖨️ Opening Printer Service...", Toast.LENGTH_LONG).show()
            return
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    // Fallback if print manager fails
    viewPdf(context, file)
}

private fun getRequiredTubesForTests(testsStr: String): List<Pair<String, Color>> {
    val upper = testsStr.uppercase(Locale.getDefault())
    val list = mutableListOf<Pair<String, Color>>()

    if (upper.contains("ESR") || upper.contains("SEDIMENTATION")) {
        list.add("⬛ BLACK TUBE (CITRATE - ESR)" to Color(0xFF212121))
    }
    if (upper.contains("PT") || upper.contains("INR") || upper.contains("APTT") || upper.contains("D-DIMER") || upper.contains("DIMER")) {
        list.add("🔵 BLUE TUBE (CITRATE - PT/INR)" to Color(0xFF1565C0))
    }
    if (upper.contains("GLUCOSE") || upper.contains("SUGAR") || upper.contains("RBS") || upper.contains("FBS") || upper.contains("PPBS")) {
        list.add("🩶 GREY TUBE (FLUORIDE - SUGAR)" to Color(0xFF616161))
    }
    if (upper.contains("CBC") || upper.contains("CBP") || upper.contains("HB") || upper.contains("HEMOGLOBIN") || upper.contains("PLATELET") || upper.contains("BLOOD GROUP") || upper.contains("BGT")) {
        list.add("🟪 PURPLE TUBE (EDTA - BLOOD)" to Color(0xFF6A1B9A))
    }
    if (upper.contains("THYROID") || upper.contains("TSH") || upper.contains("VITAMIN") || upper.contains("HBA1C")) {
        list.add("🟡 YELLOW TUBE (GEL - THYROID/VIT)" to Color(0xFFF57F17))
    }
    if (upper.contains("URINE")) {
        list.add("🟩 STERILE URINE CONTAINER" to Color(0xFF2E7D32))
    }
    if (upper.contains("STOOL")) {
        list.add("🟫 STERILE STOOL CONTAINER" to Color(0xFF4E342E))
    }
    if (list.isEmpty() || upper.contains("LFT") || upper.contains("RFT") || upper.contains("KFT") || upper.contains("LIPID") || upper.contains("CALCIUM") || upper.contains("CREATININE") || upper.contains("UREA") || upper.contains("URIC")) {
        list.add("🔴 RED TUBE (SERUM - BIOCHEMISTRY)" to Color(0xFFC62828))
    }

    return list.distinctBy { it.first }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhlebotomistHomeScreen(
    onLogout: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val phlebPrefs = remember { context.getSharedPreferences("surya_phleb_prefs", android.content.Context.MODE_PRIVATE) }
    var isOnDuty by rememberSaveable { mutableStateOf(phlebPrefs.getBoolean("is_on_duty", true)) }

    var bookings by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var myPhlebName by remember { mutableStateOf(AuthManager.getPhlebotomistName(context)) }
    var activeRingtone by remember { mutableStateOf<android.media.Ringtone?>(null) }
    var activeAlertBooking by remember { mutableStateOf<Map<String, Any>?>(null) }
    var collectionPaymentBooking by remember { mutableStateOf<Map<String, Any>?>(null) }

    fun playOrderRingtone() {
        try {
            activeRingtone?.stop()
            val ringtoneUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)
                ?: android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            val r = android.media.RingtoneManager.getRingtone(context, ringtoneUri)
            r.play()
            activeRingtone = r
        } catch (_: Exception) {}
    }

    fun stopOrderRingtone() {
        try {
            activeRingtone?.stop()
            activeRingtone = null
        } catch (_: Exception) {}
    }

    @SuppressLint("MissingPermission")
    fun startLiveGpsTracking() {
        if (!isOnDuty) return
        runCatching {
            val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
            val currentPhlebUser = AuthManager.getPhlebotomistUserId(context)
            if (currentPhlebUser.isBlank()) return@runCatching

            val lastLoc = try {
                if (locationManager?.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) == true) {
                    locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                } else if (locationManager?.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) == true) {
                    locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                } else null
            } catch (_: SecurityException) { null }

            if (lastLoc != null) {
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("phlebotomist_users")
                    .document(currentPhlebUser)
                    .set(
                        mapOf(
                            "lastLat" to lastLoc.latitude,
                            "lastLng" to lastLoc.longitude,
                            "lastLocationTime" to System.currentTimeMillis()
                        ),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
            }

            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(loc: android.location.Location) {
                    if (isOnDuty) {
                        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection("phlebotomist_users")
                            .document(currentPhlebUser)
                            .set(
                                mapOf(
                                    "lastLat" to loc.latitude,
                                    "lastLng" to loc.longitude,
                                    "lastLocationTime" to System.currentTimeMillis()
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }

            if (locationManager?.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) == true) {
                locationManager.requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER, 5000L, 5f, listener)
            }
            if (locationManager?.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) == true) {
                locationManager.requestLocationUpdates(android.location.LocationManager.NETWORK_PROVIDER, 5000L, 5f, listener)
            }
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val fine = perms[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarse = perms[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fine || coarse) {
            startLiveGpsTracking()
        }
    }

    fun fetchBookings() {
        isLoading = true
        com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("home_sample_requests")
            .addSnapshotListener { result, e ->
                if (e != null || result == null) {
                    isLoading = false
                    return@addSnapshotListener
                }
                val list = result.documents.mapNotNull { doc ->
                    doc.data?.plus("id" to doc.id)
                }.sortedByDescending { (it["createdAt"] as? Long) ?: 0L }

                if (isOnDuty) {
                    val pendingBookings = list.filter { (it["status"]?.toString() ?: "PENDING") == "PENDING" }
                    val newestPending = pendingBookings.firstOrNull()

                    if (newestPending != null && activeAlertBooking?.get("id") != newestPending["id"]) {
                        activeAlertBooking = newestPending
                        playOrderRingtone()
                    }
                }

                bookings = list
                isLoading = false
            }
    }

    LaunchedEffect(Unit) {
        fetchBookings()

        val uid = AuthManager.getPhlebotomistUserId(context)
        if (uid.isNotBlank()) {
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("phlebotomist_users")
                .document(uid)
                .set(
                    mapOf(
                        "status" to "ACTIVE",
                        "lastLocationTime" to System.currentTimeMillis()
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                )

            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("phlebotomist_users")
                .document(uid)
                .get()
                .addOnSuccessListener { doc ->
                    val name = doc?.getString("name")
                    if (!name.isNullOrBlank()) {
                        myPhlebName = name
                        AuthManager.setPhlebotomistName(context, name)
                    }
                }
        }

        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            locationPermLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            startLiveGpsTracking()
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("🏠 HOME SAMPLE COLLECTION", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Navy)
                        Text("Collector Portal • Proddatur", fontSize = 11.sp, color = Color.Gray)
                    }
                    var triggerPhlebUpdateCheck by remember { mutableStateOf(false) }

                    AppUpdateCheckerDialog(
                        forceShow = triggerPhlebUpdateCheck,
                        onDialogDismiss = { triggerPhlebUpdateCheck = false }
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { fetchBookings() }) {
                            Text("🔄", fontSize = 16.sp)
                        }
                        TextButton(onClick = { triggerPhlebUpdateCheck = true }) {
                            Text("🚀 Update", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), fontSize = 12.sp)
                        }
                        TextButton(onClick = onLogout) {
                            Text("Logout 🚪", fontWeight = FontWeight.Bold, color = Color.Red, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    ) { padding ->
        activeAlertBooking?.let { alert ->
            val alertDocId = alert["id"]?.toString() ?: alert["bookingId"]?.toString() ?: ""
            val alertName = alert["name"]?.toString() ?: "Patient"
            val alertAddress = alert["address"]?.toString() ?: ""
            val alertTests = alert["tests"]?.toString() ?: ""
            val myUid = AuthManager.getPhlebotomistUserId(context).ifBlank { "Phlebotomist" }
            val displayName = if (myPhlebName.isNotBlank() && myPhlebName != "Default Phlebotomist") "$myPhlebName ($myUid)" else myUid

            AlertDialog(
                onDismissRequest = {
                    stopOrderRingtone()
                    activeAlertBooking = null
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🔔 NEW SAMPLE COLLECTION REQUEST!", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF2E7D32))
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Patient: $alertName", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Navy)
                        Text("📍 Address: $alertAddress", fontSize = 12.sp, color = Color.DarkGray)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFE0F2F1),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("🧪 Tests: $alertTests", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF004D40))
                            }
                        }
                        Text("🔔 Order Ringtone is playing... Tap ACCEPT below to confirm!", fontSize = 11.sp, color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            stopOrderRingtone()
                            if (alertDocId.isNotBlank()) {
                                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                    .collection("home_sample_requests")
                                    .document(alertDocId)
                                    .set(
                                        mapOf(
                                            "status" to "ACCEPTED",
                                            "acceptedPhlebName" to displayName,
                                            "updatedAt" to System.currentTimeMillis()
                                        ),
                                        com.google.firebase.firestore.SetOptions.merge()
                                    )
                                Toast.makeText(context, "🛵 Booking Accepted by $displayName! On the way to patient...", Toast.LENGTH_SHORT).show()
                            }
                            activeAlertBooking = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("🟢 ACCEPT BOOKING (STOP RINGTONE)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            stopOrderRingtone()
                            activeAlertBooking = null
                        }
                    ) {
                        Text("Dismiss", color = Color.Gray)
                    }
                }
            )
        }

        collectionPaymentBooking?.let { collectData ->
            val cDocId = collectData["id"]?.toString() ?: collectData["bookingId"]?.toString() ?: ""
            val cName = collectData["name"]?.toString() ?: "Patient"
            val cTests = collectData["tests"]?.toString() ?: ""
            val netFee = (collectData["netAmount"] as? Number)?.toInt()
                ?: (collectData["amount"] as? Number)?.toInt()
                ?: 450
            var showQrModal by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { collectionPaymentBooking = null },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("💉 SAMPLE COLLECTED! CHOOSE PAYMENT", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Navy)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFE8F5E9),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Patient: $cName", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Navy)
                                Text("Tests: $cTests", fontSize = 11.sp, color = Color.DarkGray)
                                Spacer(Modifier.height(4.dp))
                                Text("TOTAL FEE: ₹ $netFee", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFF2E7D32))
                            }
                        }

                        if (showQrModal) {
                            val upiUri = "upi://pay?pa=6383456268@ybl&pn=Surya%20Diagnostics&am=$netFee&cu=INR"
                            val qrBitmap = remember(netFee) { generateQrCode(upiUri) }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Text("📲 SCAN QR CODE TO PAY VIA PHONEPE / GPAY:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF0D47A1))
                                Spacer(Modifier.height(6.dp))
                                qrBitmap?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "UPI Payment QR",
                                        modifier = Modifier.size(170.dp).border(1.dp, Color.Gray, RoundedCornerShape(8.dp))
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Button(
                                    onClick = {
                                        if (cDocId.isNotBlank()) {
                                            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                                .collection("home_sample_requests")
                                                .document(cDocId)
                                                .set(
                                                    mapOf(
                                                        "status" to "COLLECTED",
                                                        "paymentStatus" to "PAID_VIA_UPI",
                                                        "paidAmount" to netFee,
                                                        "dueAmount" to 0,
                                                        "updatedAt" to System.currentTimeMillis()
                                                    ),
                                                    com.google.firebase.firestore.SetOptions.merge()
                                                )
                                            Toast.makeText(context, "🟢 Sample Collected & Paid via PhonePe/UPI!", Toast.LENGTH_SHORT).show()
                                        }
                                        collectionPaymentBooking = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                ) {
                                    Text("✅ CONFIRM UPI PAYMENT RECEIVED (₹ $netFee)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Text("SELECT PATIENT PAYMENT METHOD:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Gray)

                            Button(
                                onClick = {
                                    if (cDocId.isNotBlank()) {
                                        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                            .collection("home_sample_requests")
                                            .document(cDocId)
                                            .set(
                                                mapOf(
                                                    "status" to "COLLECTED",
                                                    "paymentStatus" to "PAID_CASH",
                                                    "paidAmount" to netFee,
                                                    "dueAmount" to 0,
                                                    "updatedAt" to System.currentTimeMillis()
                                                ),
                                                com.google.firebase.firestore.SetOptions.merge()
                                            )
                                        Toast.makeText(context, "💵 Sample Collected & Cash Received (₹ $netFee)!", Toast.LENGTH_SHORT).show()
                                    }
                                    collectionPaymentBooking = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                modifier = Modifier.fillMaxWidth().height(42.dp)
                            ) {
                                Text("💵 CASH PAID ON-SITE (₹ $netFee Collected)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { showQrModal = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                modifier = Modifier.fillMaxWidth().height(42.dp)
                            ) {
                                Text("📲 PhonePe / GPay UPI QR (Show QR Code)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    if (cDocId.isNotBlank()) {
                                        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                            .collection("home_sample_requests")
                                            .document(cDocId)
                                            .set(
                                                mapOf(
                                                    "status" to "COLLECTED",
                                                    "paymentStatus" to "PAY_LATER",
                                                    "paidAmount" to 0,
                                                    "dueAmount" to netFee,
                                                    "updatedAt" to System.currentTimeMillis()
                                                ),
                                                com.google.firebase.firestore.SetOptions.merge()
                                            )
                                        Toast.makeText(context, "⏳ Sample Collected - Marked as PAY LATER!", Toast.LENGTH_SHORT).show()
                                    }
                                    collectionPaymentBooking = null
                                },
                                modifier = Modifier.fillMaxWidth().height(42.dp)
                            ) {
                                Text("⏳ PAY LATER (Deferred Billing at Lab)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { collectionPaymentBooking = null }) {
                        Text("Cancel", color = Color.Gray)
                    }
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(ScreenBackground)
        ) {
            // 1. Rapido Captain ON-DUTY / OFF-DUTY Header Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isOnDuty) Color(0xFF1B5E20) else Color(0xFFB71C1C)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOnDuty) "🟢 ON DUTY (CAPTAIN ONLINE)" else "🔴 OFF DUTY (PAUSED)",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                        Text(
                            text = if (isOnDuty) "Receiving new home collection orders..." else "Tap switch to go online and receive orders",
                            fontSize = 11.sp,
                            color = Color(0xFFE0E0E0)
                        )
                    }
                    Switch(
                        checked = isOnDuty,
                        onCheckedChange = {
                            isOnDuty = it
                            phlebPrefs.edit().putBoolean("is_on_duty", it).apply()
                            val uid = AuthManager.getPhlebotomistUserId(context)
                            if (uid.isNotBlank()) {
                                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                    .collection("phlebotomist_users")
                                    .document(uid)
                                    .set(
                                        mapOf(
                                            "status" to if (it) "ACTIVE" else "OFFLINE",
                                            "lastLocationTime" to System.currentTimeMillis()
                                        ),
                                        com.google.firebase.firestore.SetOptions.merge()
                                    )
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF4CAF50),
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFE53935)
                        )
                    )
                }
            }

            // 2. Today's Trip & Active Order Counter Bar
            val todayCollectedCount = remember(bookings) {
                bookings.count { (it["status"]?.toString() ?: "") == "COLLECTED" }
            }
            val activeOrderCount = remember(bookings) {
                bookings.count { (it["status"]?.toString() ?: "") == "ACCEPTED" }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("✅ Completed Today", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        Text("$todayCollectedCount Samples", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7D32))
                    }
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🛵 Active Orders", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        Text("$activeOrderCount On Way", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1565C0))
                    }
                }
            }

            val hasFineGps = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarseGps = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val isGpsGranted = hasFineGps || hasCoarseGps

            val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
            val isGpsHardwareOn = (locationManager?.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) == true) ||
                                  (locationManager?.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) == true)

            val isGpsFullyActive = isGpsGranted && isGpsHardwareOn

            Surface(
                color = if (isGpsFullyActive) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                modifier = Modifier.fillMaxWidth().clickable {
                    if (!isGpsGranted) {
                        try {
                            locationPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } catch (_: Exception) {}
                        try {
                            val settingsIntent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(settingsIntent)
                            Toast.makeText(context, "📍 Please Enable 'Location' in App Permissions!", Toast.LENGTH_LONG).show()
                        } catch (_: Exception) {}
                    } else if (!isGpsHardwareOn) {
                        try {
                            val gpsIntent = Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                            context.startActivity(gpsIntent)
                            Toast.makeText(context, "📍 Please Turn ON 'Location / GPS' Toggle in Phone Settings!", Toast.LENGTH_LONG).show()
                        } catch (_: Exception) {}
                    }
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            isGpsFullyActive -> "🟢 Live GPS Tracking: ACTIVE & STREAMING"
                            !isGpsGranted -> "⚠️ Location Permission Missing! Tap to ALLOW in App Settings"
                            else -> "⚠️ Phone GPS Hardware OFF! Tap to TURN ON GPS in Phone Settings"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isGpsFullyActive) Color(0xFF2E7D32) else Color(0xFFC62828)
                    )
                    if (!isGpsFullyActive) {
                        Text("📍 Enable GPS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else if (bookings.isEmpty()) {
                    Text(
                        text = "No home collection requests found.",
                        modifier = Modifier.align(Alignment.Center),
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(bookings) { b ->
                        val bookingId = (b["bookingId"] ?: b["id"])?.toString() ?: ""
                        val name = (b["name"])?.toString() ?: "Unknown"
                        val age = (b["age"])?.toString() ?: ""
                        val gender = (b["gender"])?.toString() ?: ""
                        val mobile = (b["mobile"])?.toString() ?: ""
                        val address = (b["address"])?.toString() ?: ""
                        val tests = (b["tests"])?.toString() ?: ""
                        val status = (b["status"])?.toString() ?: "PENDING"
                        val preferredDate = (b["preferredDate"])?.toString() ?: ""
                        val preferredTime = (b["preferredTime"])?.toString() ?: ""
                        val googleMapsUrl = (b["googleMapsUrl"])?.toString() ?: ""
                        val lat = (b["latitude"] as? Number)?.toDouble()
                        val lng = (b["longitude"] as? Number)?.toDouble()

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#$bookingId",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Navy
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = when(status) {
                                            "COLLECTED" -> Color(0xFFE8F5E9)
                                            "ACCEPTED" -> Color(0xFFE3F2FD)
                                            "CANCELLED" -> Color(0xFFFFEBEE)
                                            else -> Color(0xFFFFF8E1)
                                        }
                                    ) {
                                        Text(
                                            text = when(status) {
                                                "COLLECTED" -> "🟢 COLLECTED"
                                                "ACCEPTED" -> "🛵 ACCEPTED / ON WAY"
                                                "CANCELLED" -> "🔴 CANCELLED"
                                                else -> "🟡 PENDING"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when(status) {
                                                "COLLECTED" -> Color(0xFF2E7D32)
                                                "ACCEPTED" -> Color(0xFF1565C0)
                                                "CANCELLED" -> Color(0xFFC62828)
                                                else -> Color(0xFFF57F17)
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                Text(text = "$name ($age Y / $gender)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
                                
                                if (preferredDate.isNotBlank()) {
                                    Text(text = "Slot: $preferredDate ($preferredTime)", fontSize = 11.sp, color = Color.Gray)
                                }

                                Spacer(Modifier.height(4.dp))
                                Text(text = "Address: $address", fontSize = 12.sp, color = Color.DarkGray)

                                Spacer(Modifier.height(8.dp))

                                // Test & Required Sample Collection Tubes Guide Card
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFE0F2F1),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("🧪 ORDERED LAB TESTS:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF004D40))
                                        Text(tests, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF00695C))

                                        Spacer(Modifier.height(6.dp))

                                        Text("📌 PACK THESE SAMPLE TUBES IN KIT:", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF004D40))
                                        val tubes = getRequiredTubesForTests(tests)
                                        tubes.forEach { (tubeText, tubeColor) ->
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = tubeColor.copy(alpha = 0.12f),
                                                border = BorderStroke(1.dp, tubeColor.copy(alpha = 0.5f)),
                                                modifier = Modifier.padding(top = 3.dp)
                                            ) {
                                                Text(
                                                    text = tubeText,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tubeColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Action Buttons Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // 1. Call Button
                                    Button(
                                        onClick = {
                                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$mobile"))
                                            context.startActivity(dialIntent)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("📞 Call", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }

                                    // 2. Google Maps Live GPS Navigation Button
                                    Button(
                                        onClick = {
                                            val mapUri = if (googleMapsUrl.isNotBlank()) {
                                                googleMapsUrl.toUri()
                                            } else if (lat != null && lng != null) {
                                                Uri.parse("google.navigation:q=$lat,$lng")
                                            } else {
                                                Uri.parse("geo:0,0?q=" + Uri.encode("$address, Proddatur"))
                                            }
                                            val mapIntent = Intent(Intent.ACTION_VIEW, mapUri)
                                            context.startActivity(mapIntent)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                                        modifier = Modifier.weight(1.3f)
                                    ) {
                                        Text("🗺️ GPS Maps", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                val docId = b["id"]?.toString() ?: b["bookingId"]?.toString() ?: ""
                                val acceptedPhleb = (b["acceptedPhlebName"])?.toString() ?: ""
                                val isAcceptedByMe = acceptedPhleb.isNotBlank()

                                if (isAcceptedByMe) {
                                    Text(
                                        text = "🛵 Accepted By: $acceptedPhleb (ON THE WAY)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1565C0),
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }

                                if (status == "PENDING" || status == "ASSIGNED") {
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            val myUid = AuthManager.getPhlebotomistUserId(context).ifBlank { "Phlebotomist" }
                                            val targetDocId = if (docId.isNotBlank()) docId else bookingId
                                            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                                .collection("home_sample_requests")
                                                .document(targetDocId)
                                                .set(
                                                    mapOf(
                                                        "status" to "ACCEPTED",
                                                        "acceptedPhlebName" to myUid,
                                                        "updatedAt" to System.currentTimeMillis()
                                                    ),
                                                    com.google.firebase.firestore.SetOptions.merge()
                                                )
                                            Toast.makeText(context, "🛵 Booking Accepted by $myUid! On the way to patient...", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text("🛵 ACCEPT BOOKING (I AM GOING)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                } else if (status == "ACCEPTED") {
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            collectionPaymentBooking = b
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                                        modifier = Modifier.fillMaxWidth().height(44.dp)
                                    ) {
                                        Text("🟢 MARK SAMPLE COLLECTED & CHOOSE PAYMENT", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}
package com.surya.diagnostics.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Locale

object JarvisVoiceAssistant {

    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var continuousRecognizer: SpeechRecognizer? = null
    private var isListeningLoopActive = false
    var isActivatedByHey = false

    fun init(context: Context) {
        if (textToSpeech == null) {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    textToSpeech?.language = Locale.US
                    isTtsReady = true
                }
            }
        }
    }

    fun speak(text: String) {
        if (isTtsReady) {
            textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "SURYA_TTS")
        }
    }

    fun createSpeechIntent(prompt: String = "SURYA AI: Speak 'Hey' once to activate, then speak commands freely"): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        }
    }

    fun startContinuousListening(
        context: Context,
        onCommandRecognized: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return

        isListeningLoopActive = true
        val mainHandler = Handler(Looper.getMainLooper())

        fun listen() {
            if (!isListeningLoopActive) return

            continuousRecognizer?.destroy()
            continuousRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        if (isListeningLoopActive) {
                            mainHandler.postDelayed({ listen() }, 500)
                        }
                    }

                    override fun onError(error: Int) {
                        if (isListeningLoopActive) {
                            mainHandler.postDelayed({ listen() }, 800)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        if (!matches.isNullOrEmpty()) {
                            val spokenText = matches[0]
                            Toast.makeText(context, "🎙️ SURYA Heard: \"$spokenText\"", Toast.LENGTH_SHORT).show()
                            onCommandRecognized(spokenText)
                        }
                        if (isListeningLoopActive) {
                            mainHandler.postDelayed({ listen() }, 800)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            }

            runCatching {
                continuousRecognizer?.startListening(intent)
            }
        }

        listen()
    }

    fun stopContinuousListening() {
        isListeningLoopActive = false
        isActivatedByHey = false
        runCatching { continuousRecognizer?.destroy() }
        continuousRecognizer = null
    }

    fun handleContinuousVoiceCommand(
        context: Context,
        spokenText: String,
        onPatientDetails: (VoicePatientDetails) -> Unit,
        onOrderTests: (List<String>) -> Unit,
        onResultValues: (Map<String, String>) -> Unit,
        onNavigate: (String) -> Unit
    ) {
        val upperSpoken = spokenText.uppercase(Locale.getDefault())

        if (!isActivatedByHey) {
            if (upperSpoken.contains("HEY") || upperSpoken.contains("HI") || upperSpoken.contains("SURYA") || upperSpoken.contains("HELLO")) {
                isActivatedByHey = true
                speak("Yes Boss! SURYA AI Activated. I am listening for your commands.")
                Toast.makeText(context, "🟢 SURYA AI Activated by 'Hey'! Speak commands continuously.", Toast.LENGTH_LONG).show()
                return
            } else {
                return
            }
        }

        val patientDetails = parseVoicePatientDetails(spokenText)
        if (patientDetails.name != null || patientDetails.age != null) {
            onPatientDetails(patientDetails)
            speak("Entered patient details for ${patientDetails.name ?: "patient"}.")
            return
        }

        val tests = parseVoiceCommandForTests(spokenText)
        if (tests.isNotEmpty()) {
            onOrderTests(tests)
            speak("Ordered ${tests.size} tests.")
            return
        }

        val results = parseVoiceCommandForResults(spokenText)
        if (results.isNotEmpty()) {
            onResultValues(results)
            speak("Entered result values.")
            return
        }

        if (upperSpoken.contains("REGISTRATION") || upperSpoken.contains("NEW PATIENT") || upperSpoken.contains("SAMPLE")) {
            speak("Opening Registration Boss.")
            onNavigate("REGISTRATION")
        } else if (upperSpoken.contains("RESULT ENTRY") || upperSpoken.contains("TEST ENTRY")) {
            speak("Opening Result Entry Boss.")
            onNavigate("TEST_ENTRY")
        } else if (upperSpoken.contains("REPORT") || upperSpoken.contains("APPROVAL")) {
            speak("Opening Reports Boss.")
            onNavigate("REPORTS")
        }
    }

    data class VoicePatientDetails(
        val name: String? = null,
        val age: Int? = null,
        val gender: String? = null,
        val mobile: String? = null
    )

    fun parseVoicePatientDetails(voiceText: String): VoicePatientDetails {
        val upper = voiceText.uppercase(Locale.getDefault())

        val ageRegex = Regex("(?:AGE|YEARS|YRS|Y)\\s*(\\d{1,3})|(\\d{1,3})\\s*(?:YEARS|YRS|AGE)")
        val ageMatch = ageRegex.find(upper)
        val ageVal = ageMatch?.groupValues?.get(1)?.toIntOrNull()
            ?: ageMatch?.groupValues?.get(2)?.toIntOrNull()

        val mobileRegex = Regex("\\b\\d{10}\\b")
        val mobileMatch = mobileRegex.find(voiceText)?.value

        val genderVal = when {
            upper.contains("FEMALE") || upper.contains("WOMAN") || upper.contains("MISS") || upper.contains("MRS") -> "Female"
            upper.contains("MALE") || upper.contains("MAN") || upper.contains("MR") || upper.contains("MASTER") -> "Male"
            else -> null
        }

        val nameRegex = Regex("(?:PATIENT|NAME|MR|MRS|MASTER|MISS)\\s+([A-Z]+)", RegexOption.IGNORE_CASE)
        val nameMatch = nameRegex.find(voiceText)?.groupValues?.get(1)

        return VoicePatientDetails(
            name = nameMatch?.trim()?.uppercase(Locale.getDefault()),
            age = ageVal,
            gender = genderVal,
            mobile = mobileMatch
        )
    }

    fun parseVoiceCommandForTests(voiceText: String): List<String> {
        val upper = voiceText.uppercase(Locale.getDefault())
        val foundTests = mutableListOf<String>()

        if (upper.contains("CBC") || upper.contains("CBP") || upper.contains("COMPLETE BLOOD")) foundTests.add("CBC (Complete Blood Count)")
        if (upper.contains("MALARIA") || upper.contains("MP")) foundTests.add("MP (Malaria Parasite - Smear/Card)")
        if (upper.contains("WIDAL") || upper.contains("TYPHOID")) foundTests.add("Widal Test (Typhoid Serology)")
        if (upper.contains("LFT") || upper.contains("LIVER")) foundTests.add("LFT (Liver Function Test)")
        if (upper.contains("SE") || upper.contains("ELECTROLYTE") || upper.contains("SODIUM")) foundTests.add("SE (Serum Electrolytes)")
        if (upper.contains("RFT") || upper.contains("KFT") || upper.contains("RENAL") || upper.contains("CREATININE")) foundTests.add("RFT / KFT (Renal Function Test)")
        if (upper.contains("LIPID") || upper.contains("CHOLESTEROL")) foundTests.add("Lipid Profile")
        if (upper.contains("THYROID") || upper.contains("TSH")) foundTests.add("Thyroid Profile (T3, T4, TSH)")
        if (upper.contains("FBS") || upper.contains("FASTING")) foundTests.add("Fasting Blood Sugar (FBS)")
        if (upper.contains("PPBS") || upper.contains("POST PRANDIAL")) foundTests.add("Post Prandial Blood Sugar (PPBS)")
        if (upper.contains("RBS") || upper.contains("RANDOM")) foundTests.add("Random Blood Sugar (RBS)")
        if (upper.contains("HBA1C") || upper.contains("GLYCATED")) foundTests.add("HbA1c (Glycated Hemoglobin)")
        if (upper.contains("ESR")) foundTests.add("ESR (Erythrocyte Sedimentation Rate)")
        if (upper.contains("CRP")) foundTests.add("CRP (C-Reactive Protein)")
        if (upper.contains("DENGUE")) foundTests.add("Dengue (NS1 Ag & IgG/IgM)")
        if (upper.contains("URINE")) foundTests.add("Urine Routine & Microscopy")
        if (upper.contains("VITAMIN D")) foundTests.add("Vitamin D3 (25-OH Vitamin D)")
        if (upper.contains("VITAMIN B12")) foundTests.add("Vitamin B12")
        if (upper.contains("CALCIUM")) foundTests.add("Serum Calcium")
        if (upper.contains("PHOSPHORUS")) foundTests.add("Serum Phosphorus")

        return foundTests
    }

    fun parseOcrVisionTextBlocks(visionText: com.google.mlkit.vision.text.Text): Map<String, String> {
        val resultsMap = mutableMapOf<String, String>()
        val allLines = visionText.textBlocks.flatMap { it.lines }

        // 1. Group lines by Y-coordinate to form rows
        val rows = mutableListOf<MutableList<com.google.mlkit.vision.text.Text.Line>>()
        val sortedLines = allLines.sortedBy { it.boundingBox?.centerY() ?: 0 }

        for (line in sortedLines) {
            val box = line.boundingBox ?: continue
            val centerY = box.centerY()
            val height = box.bottom - box.top
            val tolerance = height * 0.7

            val matchingRow = rows.firstOrNull { row ->
                val rowBox = row.first().boundingBox
                if (rowBox != null) {
                    Math.abs(rowBox.centerY() - centerY) <= tolerance
                } else false
            }

            if (matchingRow != null) {
                matchingRow.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }

        // 2. Join each row's text sorted by X coordinate
        val rowTexts = rows.map { row ->
            row.sortedBy { it.boundingBox?.left ?: 0 }
                .joinToString(" ") { it.text }
                .uppercase(Locale.getDefault())
        }

        val aliases = mapOf(
            "Hemoglobin (Hb)" to listOf("HGB", "HB", "HEMOGLOBIN"),
            "Total RBC Count" to listOf("RBC", "TOTAL RBC"),
            "Packed Cell Volume (PCV)" to listOf("HCT", "PCV", "PACKED CELL VOLUME"),
            "MCV" to listOf("MCV"),
            "MCH" to listOf("MCH"),
            "MCHC" to listOf("MCHC"),
            "Total WBC Count (TLC)" to listOf("WBC", "TLC", "TOTAL WBC"),
            "Neutrophils" to listOf("GRAN%", "NEUT%", "NEUTROPHILS", "NEUT"),
            "Lymphocytes" to listOf("LYM%", "LYMPHOCYTES", "LYMPH", "LYM"),
            "Eosinophils" to listOf("EOS%", "EOSINOPHILS", "EOS"),
            "Monocytes" to listOf("MID%", "MON%", "MONOCYTES", "MONO", "MID"),
            "Basophils" to listOf("BAS%", "BASOPHILS", "BASO"),
            "Platelet Count" to listOf("PLT", "PLATELET", "PLATELET COUNT"),
            "Creatinine" to listOf("CREA", "CREATININE", "CRE"),
            "Urea" to listOf("UREA", "BUN"),
            "Glucose" to listOf("SUGAR", "GLUCOSE", "RBS", "FBS", "PPBS", "GLU"),
            "Sodium" to listOf("SODIUM", " NA", "NA "),
            "Potassium" to listOf("POTASSIUM", " K", "K "),
            "Bilirubin" to listOf("BILIRUBIN TOTAL", "T BILI", "TBIL")
        )

        val numPattern = Regex("\\b\\d+(?:\\.\\d+)?\\b")

        for ((paramAlias, keywords) in aliases) {
            val matchedRowText = rowTexts.firstOrNull { rowText ->
                keywords.any { keyword ->
                    val parts = rowText.split(Regex("[^A-Z0-9%]+"))
                    parts.contains(keyword) || rowText.replace(" ", "").startsWith(keyword.replace(" ", ""))
                }
            }

            if (matchedRowText != null) {
                var cleanRowText = matchedRowText ?: ""
                // Remove keyword so we don't accidentally match a number inside it
                keywords.forEach { cleanRowText = cleanRowText.replace(it, "") }
                
                // Remove Erba units that contain numbers
                cleanRowText = cleanRowText.replace(Regex("10[\\^*]\\d+"), "")
                
                val match = numPattern.find(cleanRowText)
                if (match != null) {
                    var extractedValue = match.value
                    val floatVal = extractedValue.toFloatOrNull()
                    
                    if (floatVal != null) {
                        if (paramAlias == "Total WBC Count (TLC)" && floatVal < 200f) {
                            extractedValue = (floatVal * 1000).toInt().toString()
                        } else if (paramAlias == "Platelet Count" && floatVal > 5f && floatVal < 1500f) {
                            extractedValue = String.format(Locale.US, "%.2f", floatVal / 100f)
                        } else if (paramAlias == "Total RBC Count" && floatVal > 0f) {
                            extractedValue = String.format(Locale.US, "%.2f", floatVal)
                        }
                    }
                    resultsMap[paramAlias] = extractedValue
                }
            }
        }

        return resultsMap
    }

    fun parseVoiceCommandForResults(voiceText: String): Map<String, String> {
        val upper = voiceText.uppercase(Locale.getDefault())
        val numberPattern = Regex("-?\\d+(?:\\.\\d+)?")
        val numberMatch = numberPattern.find(voiceText)?.value

        val resultsMap = mutableMapOf<String, String>()
        if (numberMatch != null) {
            when {
                upper.contains("HEMOGLOBIN") || upper.contains("HB") -> resultsMap["Hemoglobin"] = numberMatch
                upper.contains("PLATELET") -> resultsMap["Platelet Count"] = numberMatch
                upper.contains("WBC") || upper.contains("TLC") -> resultsMap["Total WBC Count (TLC)"] = numberMatch
                upper.contains("SODIUM") || upper.contains("NA") -> resultsMap["Sodium"] = numberMatch
                upper.contains("POTASSIUM") || upper.contains("K") -> resultsMap["Potassium"] = numberMatch
                upper.contains("CREATININE") -> resultsMap["Creatinine"] = numberMatch
                upper.contains("UREA") -> resultsMap["Urea"] = numberMatch
                upper.contains("SUGAR") || upper.contains("GLUCOSE") || upper.contains("RBS") || upper.contains("FBS") || upper.contains("PPBS") -> resultsMap["Glucose"] = numberMatch
                upper.contains("HBA1C") -> resultsMap["HbA1c"] = numberMatch
                upper.contains("CHOLESTEROL") -> resultsMap["Cholesterol"] = numberMatch
                upper.contains("TRIGLYCERIDE") || upper.contains("TGL") -> resultsMap["Triglycerides"] = numberMatch
                upper.contains("HDL") -> resultsMap["HDL"] = numberMatch
            }
        }
        return resultsMap
    }

    fun stop() {
        stopContinuousListening()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
    }
}

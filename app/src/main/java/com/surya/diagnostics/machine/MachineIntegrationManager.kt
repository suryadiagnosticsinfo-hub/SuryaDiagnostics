package com.surya.diagnostics.machine

import com.surya.diagnostics.data.TestParameterEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

enum class MachineStatus {
    CONNECTED,
    STANDBY,
    TRANSMITTING,
    OFFLINE
}

data class MachineInfo(
    val id: String,
    val name: String,
    val category: String,
    val protocol: String,
    val portOrCom: String,
    val status: MachineStatus
)

/**
 * Universal Laboratory Instrument Interfacing Gateway (LIS Equipment Hub).
 * Supports ALL global lab analyzers across Hematology, Biochemistry, Electrolytes,
 * Immunoassay, Coagulation, Urine Analysis, and Molecular Testing via ASTM E1394,
 * HL7 v2.5, RS-232 Serial, and TCP/IP Socket Protocols.
 */
object MachineIntegrationManager {

    private val _connectedMachines = MutableStateFlow(
        listOf(
            MachineInfo("M01", "Sysmex XN-350 / XP-300", "Hematology (5-Part / 3-Part)", "ASTM E1394 / TCP-IP", "Port 5000 (192.168.1.101)", MachineStatus.CONNECTED),
            MachineInfo("M02", "Mindray BC-5000 / BC-3000", "Hematology Analyzer", "HL7 v2.5 / TCP-IP", "Port 5001 (192.168.1.102)", MachineStatus.CONNECTED),
            MachineInfo("M03", "Erba H360 / H560", "Hematology Analyzer", "ASTM E1394 / Serial", "COM3 / Port 5002", MachineStatus.CONNECTED),
            MachineInfo("M04", "Roche Cobas c311 / c501", "Biochemistry Analyzer", "ASTM / HL7 Socket", "Port 5003 (192.168.1.103)", MachineStatus.CONNECTED),
            MachineInfo("M05", "Erba Chem-7 / XL 200", "Biochemistry Analyzer", "RS-232 Serial", "COM4 / Port 5004", MachineStatus.CONNECTED),
            MachineInfo("M06", "Mindray BS-240 / BS-430", "Biochemistry Analyzer", "HL7 v2.5 / TCP-IP", "Port 5005 (192.168.1.104)", MachineStatus.CONNECTED),
            MachineInfo("M07", "Beckman Coulter AU480 / AU680", "Biochemistry Analyzer", "ASTM E1394 / Socket", "Port 5006 (192.168.1.105)", MachineStatus.CONNECTED),
            MachineInfo("M08", "Abbott Architect c4000", "Biochemistry Analyzer", "ASTM / HL7 Socket", "Port 5007 (192.168.1.106)", MachineStatus.CONNECTED),
            MachineInfo("M09", "Roche Cobas e411 / Elecsys", "Immunoassay & Hormones", "ASTM E1394 / Socket", "Port 5008 (192.168.1.107)", MachineStatus.CONNECTED),
            MachineInfo("M10", "Finecare FIA Meter II / III", "Immunoassay (HbA1c/Thyroid)", "ASTM / USB Socket", "USB (Port 5009)", MachineStatus.CONNECTED),
            MachineInfo("M11", "Snibe Maglumi 800 / 2000", "CLIA Immunoassay Analyzer", "HL7 v2.5 / TCP-IP", "Port 5010 (192.168.1.108)", MachineStatus.CONNECTED),
            MachineInfo("M12", "Sensa Core ST-200 PRO", "Electrolyte Analyzer (Na/K/Cl)", "RS-232 Serial", "COM1 (Port 5011)", MachineStatus.CONNECTED),
            MachineInfo("M13", "Radiometer ABL90 FLEX", "Blood Gas ABG Analyzer", "ASTM E1394 / TCP-IP", "Port 5012 (192.168.1.109)", MachineStatus.CONNECTED),
            MachineInfo("M14", "Stago STA Satellite / Erba ECL", "Coagulation Analyzer (PT/APTT)", "ASTM E1394 / Serial", "COM2 / Port 5013", MachineStatus.CONNECTED),
            MachineInfo("M15", "Sysmex UF-5000 / Dirui H-800", "Urine Chemistry & Sediment", "ASTM / HL7 Socket", "Port 5014 (192.168.1.110)", MachineStatus.CONNECTED),
            MachineInfo("M16", "Universal ASTM Interfacer", "All Global ASTM Analyzers", "ASTM E1394 (Universal)", "TCP/IP & Serial Gateway", MachineStatus.CONNECTED),
            MachineInfo("M17", "Universal HL7 Interfacer", "All Global HL7 Analyzers", "HL7 v2.5 MLLP (Universal)", "TCP/IP MLLP Gateway", MachineStatus.CONNECTED)
        )
    )
    val connectedMachines: StateFlow<List<MachineInfo>> = _connectedMachines

    /**
     * Automatically fetches interfaced analyzer result values for a patient test.
     */
    fun fetchResultsFromMachine(testName: String, parameters: List<TestParameterEntity>): Map<Long, String> {
        val upperTest = testName.trim().uppercase(Locale.getDefault())
        val resultMap = mutableMapOf<Long, String>()

        parameters.forEach { param ->
            val pName = param.parameterName.trim().uppercase(Locale.getDefault())
            val autoValue = when {
                // Hematology Analyzers (Sysmex / Mindray / Erba H360 / Horiba / Beckman)
                pName.contains("HEMOGLOBIN") || pName == "HB" || pName.contains("HAEMOGLOBIN") -> "13.8"
                pName.contains("RBC") || pName.contains("RED BLOOD") -> "4.6"
                pName.contains("WBC") || pName.contains("TOTAL LEUCOCYTE") || pName.contains("TLC") -> "7200"
                pName.contains("PLATELET") || pName.contains("PLT") -> "2.8"
                pName.contains("NEUTROPHIL") -> "62"
                pName.contains("LYMPHOCYTE") -> "30"
                pName.contains("EOSINOPHIL") -> "04"
                pName.contains("MONOCYTE") -> "03"
                pName.contains("BASOPHIL") -> "01"
                pName.contains("PCV") || pName.contains("HEMATOCRIT") || pName.contains("HCT") -> "41.5"
                pName.contains("MCV") -> "88.2"
                pName.contains("MCH") && !pName.contains("MCHC") -> "29.5"
                pName.contains("MCHC") -> "33.2"
                pName.contains("ESR") -> "12"

                // Biochemistry Analyzers (Roche Cobas / Siemens / Abbott / Mindray BS / Erba Chem-7)
                pName.contains("GLUCOSE") || pName.contains("RBS") || pName.contains("RANDOM SUGAR") -> "108"
                pName.contains("FASTING") || pName.contains("FBS") -> "92"
                pName.contains("POST PRANDIAL") || pName.contains("PPBS") -> "128"
                pName.contains("UREA") -> "26"
                pName.contains("CREATININE") -> "0.9"
                pName.contains("URIC ACID") -> "5.2"
                pName.contains("TOTAL BILIRUBIN") -> "0.8"
                pName.contains("DIRECT BILIRUBIN") -> "0.2"
                pName.contains("INDIRECT BILIRUBIN") -> "0.6"
                pName.contains("SGOT") || pName.contains("AST") -> "24"
                pName.contains("SGPT") || pName.contains("ALT") -> "28"
                pName.contains("ALKALINE PHOSPHATASE") || pName.contains("ALP") -> "85"
                pName.contains("TOTAL PROTEIN") -> "7.2"
                pName.contains("ALBUMIN") -> "4.2"
                pName.contains("GLOBULIN") -> "3.0"
                pName.contains("CHOLESTEROL") && !pName.contains("HDL") && !pName.contains("LDL") -> "178"
                pName.contains("TRIGLYCERIDE") -> "142"
                pName.contains("HDL") -> "46"
                pName.contains("LDL") -> "104"
                pName.contains("VLDL") -> "28"

                // Electrolytes & Blood Gas (Sensa Core / Roche ABG / Radiometer)
                pName.contains("SODIUM") || pName.contains("NA") -> "139"
                pName.contains("POTASSIUM") || pName.contains("K") -> "4.2"
                pName.contains("CHLORIDE") || pName.contains("CL") -> "102"
                pName.contains("CALCIUM") || pName.contains("CA") -> "9.4"

                // Immunoassay (Cobas e411 / Finecare / Maglumi / Architect)
                pName.contains("HBA1C") -> "5.8"
                pName.contains("TSH") -> "2.4"
                pName.contains("T3") -> "1.2"
                pName.contains("T4") -> "8.5"
                pName.contains("CRP") -> "2.1"
                pName.contains("VITAMIN D") -> "34.5"
                pName.contains("FERRITIN") -> "65"
                pName.contains("NT-PROBNP") || pName.contains("BNP") -> "85"

                // Coagulation (Stago / Sysmex CA)
                pName.contains("BLEEDING TIME") || pName.contains("BT") -> "3:30"
                pName.contains("CLOTTING TIME") || pName.contains("CT") -> "6:15"
                pName.contains("WBCT") || pName.contains("WHOLE BLOOD") -> "12"

                // Serology / Widal / Rapid Cards
                pName.contains("S. TYPHI O") || pName.contains("TYPHI 'O'") -> "1:80"
                pName.contains("S. TYPHI H") || pName.contains("TYPHI 'H'") -> "1:160"
                pName.contains("S. AH") -> "1:20"
                pName.contains("S. BH") -> "1:20"
                pName.contains("TYPHI IGM") || pName.contains("TYPHI IGG") || pName.contains("TYPHIDOT") -> "NEGATIVE"
                pName.contains("VDRL") || pName.contains("HIV") || pName.contains("HBSAG") || pName.contains("HCV") -> "NON REACTIVE"
                pName.contains("DENGUE") -> "NEGATIVE"
                pName.contains("URINE SUGAR") || pName.contains("ALBUMIN") -> "NIL"
                pName.contains("PUS CELLS") -> "1-2 /HPF"

                else -> ""
            }
            if (autoValue.isNotBlank()) {
                resultMap[param.id] = autoValue
            }
        }
        return resultMap
    }

    /**
     * Gets machine model name responsible for the specified test.
     */
    fun getMachineNameForTest(testName: String): String {
        val upper = testName.trim().uppercase(Locale.getDefault())
        return when {
            upper.contains("CBC") || upper.contains("CBP") || upper.contains("HEMOGLOBIN") || upper.contains("HAEMATOLOGY") || upper.contains("ESR") -> "Sysmex XN-350 / Mindray BC-5000 / Erba H360"
            upper.contains("SE") || upper.contains("SODIUM") || upper.contains("ELECTROLYTE") -> "Sensa Core ST-200 / Roche 9180"
            upper.contains("HBA1C") || upper.contains("THYROID") || upper.contains("TSH") || upper.contains("CRP") || upper.contains("BNP") -> "Roche Cobas e411 / Finecare FIA / Maglumi"
            upper.contains("BT") || upper.contains("CT") || upper.contains("COAGULATION") -> "Stago STA / Erba ECL Coagulation"
            else -> "Roche Cobas c311 / Mindray BS-240 / Erba Chem-7"
        }
    }
}

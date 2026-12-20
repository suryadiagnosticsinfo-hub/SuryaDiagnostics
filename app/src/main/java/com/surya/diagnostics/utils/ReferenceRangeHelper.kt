package com.surya.diagnostics.utils

import java.util.Locale

object ReferenceRangeHelper {

    /**
     * Parses the age string into an integer (years).
     * Assuming format like "32", "32 Y", or "5 M".
     */
    private fun parseAgeInYears(ageStr: String): Double {
        val cleanAge = ageStr.uppercase(Locale.ROOT).trim()
        val numericPart = cleanAge.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 30.0

        return if (cleanAge.contains("M") && !cleanAge.contains("Y")) {
            numericPart / 12.0 // Convert months to years
        } else if (cleanAge.contains("D") && !cleanAge.contains("Y") && !cleanAge.contains("M")) {
            numericPart / 365.0 // Convert days to years
        } else {
            numericPart // Years
        }
    }

    /**
     * Returns the dynamic reference range based on the parameter name, patient age, and gender.
     */
    fun getDynamicRange(parameterName: String, ageStr: String, gender: String): String {
        val ageInYears = parseAgeInYears(ageStr)
        val isMale = gender.equals("Male", ignoreCase = true) || gender.equals("M", ignoreCase = true)
        val isFemale = gender.equals("Female", ignoreCase = true) || gender.equals("F", ignoreCase = true)
        val isChild = ageInYears <= 12.0
        val isInfant = ageInYears <= 1.0

        val cleanParam = parameterName.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")

        return when {
            // HEMOGLOBIN
            cleanParam.contains("HEMOGLOBIN") || cleanParam == "HB" || cleanParam == "HGB" -> {
                when {
                    isInfant -> "11.0 - 14.0"
                    isChild -> "11.5 - 15.5"
                    isMale -> "13.0 - 17.0"
                    isFemale -> "12.0 - 15.0"
                    else -> "12.0 - 16.0" // Default
                }
            }

            // TOTAL RBC COUNT
            cleanParam.contains("RBC") || cleanParam.contains("REDBLOOD") -> {
                when {
                    isChild -> "4.0 - 5.5"
                    isMale -> "4.5 - 5.5"
                    isFemale -> "4.0 - 5.0"
                    else -> "4.5 - 5.5"
                }
            }

            // PCV (Packed Cell Volume)
            cleanParam.contains("PCV") || cleanParam.contains("HEMATOCRIT") -> {
                when {
                    isChild -> "35 - 45"
                    isMale -> "40 - 50"
                    isFemale -> "36 - 46"
                    else -> "40 - 50"
                }
            }

            // CREATININE
            cleanParam.contains("CREATININE") -> {
                when {
                    isChild -> "0.3 - 0.7"
                    isMale -> "0.7 - 1.3"
                    isFemale -> "0.6 - 1.1"
                    else -> "0.6 - 1.2"
                }
            }

            // URIC ACID
            cleanParam.contains("URICACID") -> {
                when {
                    isChild -> "2.0 - 5.5"
                    isMale -> "3.4 - 7.0"
                    isFemale -> "2.4 - 6.0"
                    else -> "3.0 - 7.0"
                }
            }

            // ESR
            cleanParam.contains("ESR") || cleanParam.contains("ERYTHROCYTE") -> {
                 when {
                    isMale && ageInYears > 50 -> "0 - 20"
                    isMale -> "0 - 15"
                    isFemale && ageInYears > 50 -> "0 - 30"
                    isFemale -> "0 - 20"
                    else -> "0 - 20"
                }
            }

            // Default Fallback: If no dynamic rule exists, return an empty string to signify it should use the static fallback.
            else -> ""
        }
    }
}

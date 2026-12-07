package com.medica360.app.data

import kotlinx.serialization.Serializable

data class PatientContext(
    val weightKg: Double? = null,
    val isEstimatedWeight: Boolean = false,
    val crCl: Double? = null,
    val renalPresetLabel: String? = null, // e.g., "Mod CKD", "Severe CKD", "Dialysis"
    val childPugh: String? = null, // "A", "B", "C", or null
    val isPregnant: Boolean = false,
    val isBreastfeeding: Boolean = false,
    val isElderly: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val hasAny: Boolean
        get() = weightKg != null || crCl != null || !childPugh.isNullOrBlank() || isPregnant || isBreastfeeding || isElderly
}

@Serializable
data class IndicationDose(
    val indication: String,
    val adultDose: String,
    val route: String = "PO",
    val duration: String = "",
    val maxDaily: String = ""
)

@Serializable
data class SyrupStrength(
    val label: String,
    val mgPerMl: Double
)

@Serializable
data class PediatricDosing(
    val ruleText: String,
    val mgPerKgPerDayMin: Double = 0.0,
    val mgPerKgPerDayMax: Double = 0.0,
    val dosesPerDay: Int = 2,
    val maxSingleDoseMg: Double = 0.0,
    val maxDailyDoseMg: Double = 0.0,
    val syrups: List<SyrupStrength> = emptyList()
)

@Serializable
data class InfusionDilution(
    val label: String,
    val drugAmountMg: Double,
    val volumeMl: Double,
    val concMcgPerMl: Double
)

@Serializable
data class InfusionConfig(
    val whenToGive: String,
    val whereToGive: String,
    val ampouleInfo: String,
    val doseUnit: String, // "mcg/kg/min", "mcg/min", "mg/min", "units/kg/hr", "g/hr", "mEq/hr"
    val doseMin: Double,
    val doseMax: Double,
    val defaultDose: Double,
    val dilutions: List<InfusionDilution>,
    val monitoring: List<String> = emptyList()
)

@Serializable
data class RenalBand(
    val band: String,
    val minCrCl: Double,
    val maxCrCl: Double,
    val status: String, // "SAFE", "CAUTION", "AVOID"
    val guidance: String
)

@Serializable
data class HepaticBand(
    val childPugh: String, // "A", "B", "C"
    val status: String, // "SAFE", "CAUTION", "AVOID"
    val guidance: String
)

@Serializable
data class SafeSwap(
    val context: String,
    val insteadGive: String,
    val targetDrugId: String = "",
    val reason: String = ""
)

@Serializable
data class Drug(
    val id: String,
    val name: String,
    val drugClass: String,
    val category: String,
    val indianBrands: List<String> = emptyList(),
    val indianStrengths: List<String> = emptyList(),
    val isInfusion: Boolean = false,
    val mostCommonIndication: String = "",
    val mostCommonMiss: String = "",
    val shouldNotPrescribeWhen: List<String> = emptyList(),
    val indications: List<IndicationDose> = emptyList(),
    val pediatric: PediatricDosing? = null,
    val infusion: InfusionConfig? = null,
    val renalBands: List<RenalBand> = emptyList(),
    val hepaticBands: List<HepaticBand> = emptyList(),
    val pregnancyStatus: String = "CAUTION",
    val pregnancyNote: String = "",
    val lactationStatus: String = "CAUTION",
    val lactationNote: String = "",
    val geriatricNote: String = "",
    val safeSwaps: List<SafeSwap> = emptyList(),
    val ivToOralStepDown: String = "",
    val awareCategory: String = "",
    val counselingPearl: String = "",
    val bedsidePearls: List<String> = emptyList(),
    val source: String = "ICMR / FDA Label",
    val isVerified: Boolean = true,
    val isOnlineFetched: Boolean = false
)

@Serializable
data class PediatricProtocolCalc(
    val drugLabel: String,
    val mgPerKgPerDose: Double,
    val frequencyLabel: String,
    val maxSingleDoseMg: Double
)

@Serializable
data class Protocol(
    val id: String,
    val name: String,
    val category: String,
    val source: String,
    val first5Minutes: List<String> = emptyList(),
    val doNotGive: List<String> = emptyList(),
    val targets: List<String> = emptyList(),
    val firstLineAdult: String,
    val alternativeTreatment: String = "",
    val firstLinePediatric: String = "",
    val pediatricCalc: PediatricProtocolCalc? = null,
    val pregnancyRegimen: String = "",
    val severeRegimen: String = "",
    val supportiveCare: List<String> = emptyList(),
    val dischargeRedFlags: String = "",
    val linkedDrugIds: List<String> = emptyList(),
    val isNtepTb: Boolean = false,
    val isParacetamolOverdose: Boolean = false,
    val isVerified: Boolean = true,
    val isOnlineFetched: Boolean = false
)

@Serializable
data class DrugInteraction(
    val drugA: String,
    val drugB: String,
    val severity: String, // "CONTRAINDICATED", "MAJOR", "MODERATE"
    val effect: String,
    val action: String
)

@Serializable
data class FluidProtocol(
    val condition: String,
    val fluidOfChoice: String,
    val avoidFluid: String,
    val bolusAndRate: String,
    val monitoring: String
)

@Serializable
data class VaccineEntry(
    val ageGroup: String,
    val category: String, // "NIS", "ADULT", "PEP"
    val vaccineName: String,
    val doseAndRoute: String,
    val site: String,
    val notes: String
)

@Serializable
data class BackupPayload(
    val version: String = "1.1.0",
    val savedDrugs: List<Drug> = emptyList(),
    val customProtocols: List<Protocol> = emptyList(),
    val favorites: List<String> = emptyList(),
    val personalNotes: Map<String, String> = emptyMap()
)

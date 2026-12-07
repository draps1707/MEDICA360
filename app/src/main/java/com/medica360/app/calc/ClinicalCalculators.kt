package com.medica360.app.calc

import com.medica360.app.data.InfusionConfig
import com.medica360.app.data.InfusionDilution
import com.medica360.app.data.PediatricDosing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PediatricCalcResult(
    val dailyMinMg: Double,
    val dailyMaxMg: Double,
    val singleMinMg: Double,
    val singleMaxMg: Double,
    val cappedAtAdultMax: Boolean,
    val syrupVolumes: List<Pair<String, String>>
)

data class InfusionRateResult(
    val mlPerHour: Double,
    val microDropsPerMin: Double,
    val macro15DropsPerMin: Double,
    val macro20DropsPerMin: Double,
    val doseSummary: String
)

data class FluidRateResult(
    val mlPerDay: Double,
    val bottles500MlPerDay: Double,
    val mlPerHour: Double,
    val microDropsPerMin: Double,
    val macro15DropsPerMin: Double,
    val macro20DropsPerMin: Double
)

data class ScoreResult(
    val scoreText: String,
    val riskLevel: String, // "LOW", "MODERATE", "HIGH", "INFO"
    val interpretation: String,
    val nextAction: String,
    val applyCrCl: Double? = null,
    val applyChildPugh: String? = null
)

data class PediatricResusResult(
    val ettUncuffed: String,
    val ettCuffed: String,
    val ettDepthCm: String,
    val fluidBolusMl: String,
    val adrenalineIvMg: String,
    val adrenalineImAnaphylaxisMl: String,
    val defibFirstJ: String,
    val defibSecondJ: String,
    val lorazepamSeizureMg: String
)

data class NacBagsResult(
    val bag1: String,
    val bag2: String,
    val bag3: String,
    val weightNote: String
)

object ClinicalCalculators {

    fun fmt(value: Double, decimals: Int = 1): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        val formatted = String.format(Locale.US, "%.${decimals}f", value)
        return if (decimals > 0 && formatted.contains('.')) {
            formatted.trimEnd('0').trimEnd('.')
        } else {
            formatted
        }
    }

    // --- 1. Pediatric Weight-Based Dosing with Hard Adult Max Cap ---
    fun calculatePediatricDose(weightKg: Double, ped: PediatricDosing): PediatricCalcResult {
        val w = max(0.5, weightKg)
        val rawDailyMin = ped.mgPerKgPerDayMin * w
        val rawDailyMax = if (ped.mgPerKgPerDayMax > 0) ped.mgPerKgPerDayMax * w else rawDailyMin
        val doses = max(1, ped.dosesPerDay)

        var capped = false
        val dailyMin = if (ped.maxDailyDoseMg > 0 && rawDailyMin > ped.maxDailyDoseMg) {
            capped = true; ped.maxDailyDoseMg
        } else rawDailyMin

        val dailyMax = if (ped.maxDailyDoseMg > 0 && rawDailyMax > ped.maxDailyDoseMg) {
            capped = true; ped.maxDailyDoseMg
        } else rawDailyMax

        var singleMin = dailyMin / doses
        var singleMax = dailyMax / doses

        if (ped.maxSingleDoseMg > 0) {
            if (singleMin > ped.maxSingleDoseMg) {
                singleMin = ped.maxSingleDoseMg
                capped = true
            }
            if (singleMax > ped.maxSingleDoseMg) {
                singleMax = ped.maxSingleDoseMg
                capped = true
            }
        }

        val syrupVolumes = ped.syrups.map { syrup ->
            val mlMin = singleMin / syrup.mgPerMl
            val mlMax = singleMax / syrup.mgPerMl
            val text = if (kotlin.math.abs(mlMax - mlMin) < 0.05) {
                "${fmt(mlMin, 1)} mL / dose"
            } else {
                "${fmt(mlMin, 1)}–${fmt(mlMax, 1)} mL / dose"
            }
            syrup.label to text
        }

        return PediatricCalcResult(dailyMin, dailyMax, singleMin, singleMax, capped, syrupVolumes)
    }

    // --- 2. ICU Infusion Rate (mL/hr + Microdrops + Macrodrops) ---
    fun calculateInfusionRate(
        config: InfusionConfig,
        dilution: InfusionDilution,
        weightKg: Double,
        targetDose: Double
    ): InfusionRateResult {
        val w = max(1.0, weightKg)
        val mlPerHr = when (config.doseUnit) {
            "mcg/kg/min" -> (targetDose * w * 60.0) / dilution.concMcgPerMl
            "mcg/min" -> (targetDose * 60.0) / dilution.concMcgPerMl
            "mg/min" -> (targetDose * 1000.0 * 60.0) / dilution.concMcgPerMl
            "units/kg/hr" -> {
                val unitsPerMl = dilution.drugAmountMg / dilution.volumeMl
                (targetDose * w) / unitsPerMl
            }
            "g/hr" -> {
                val gPerMl = (dilution.drugAmountMg / 1000.0) / dilution.volumeMl
                targetDose / gPerMl
            }
            "mEq/hr" -> {
                val mEqPerMl = dilution.drugAmountMg / dilution.volumeMl
                targetDose / mEqPerMl
            }
            else -> 0.0
        }

        val microDrops = mlPerHr
        val macro15 = (mlPerHr * 15.0) / 60.0
        val macro20 = (mlPerHr * 20.0) / 60.0
        return InfusionRateResult(mlPerHr, microDrops, macro15, macro20, "${fmt(targetDose, 2)} ${config.doseUnit} (${fmt(w, 1)} kg)")
    }

    // --- 3. IV Fluid Rate Calculator ---
    fun calculateFluidRatesFromDailyMl(mlPerDay: Double): FluidRateResult {
        val daily = max(0.0, mlPerDay)
        val mlHr = daily / 24.0
        return FluidRateResult(daily, daily / 500.0, mlHr, mlHr, (mlHr * 15.0) / 60.0, (mlHr * 20.0) / 60.0)
    }

    fun hollidaySegarDailyMl(weightKg: Double): Double {
        val w = max(0.0, weightKg)
        return when {
            w <= 10.0 -> w * 100.0
            w <= 20.0 -> 1000.0 + (w - 10.0) * 50.0
            else -> 1500.0 + (w - 20.0) * 20.0
        }
    }

    fun parklandBurnsFirst24HrMl(weightKg: Double, tbsaPercent: Double): Pair<Double, Double> {
        val total = 4.0 * max(0.0, weightKg) * min(100.0, max(0.0, tbsaPercent))
        return total to ((total / 2.0) / 8.0)
    }

    // --- 4. NTEP India Adult TB Weight-Band Counter ---
    fun ntepTbWeightBandTablets(weightKg: Double): Pair<String, String> {
        return when {
            weightKg < 25.0 -> "Pediatric NTEP Band (<25 kg)" to "Use Pediatric Dispersible FDCs (4–7 kg: 1 tab; 8–11 kg: 2 tabs; 12–15 kg: 3 tabs; 16–24 kg: 4 tabs)."
            weightKg < 35.0 -> "25–34 kg Band: 2 Tablets OD" to "Intensive (2 mo): 2 tabs 4-FDC (HRZE) OD  |  Continuation (4 mo): 2 tabs 3-FDC (HRE) OD"
            weightKg < 50.0 -> "35–49 kg Band: 3 Tablets OD" to "Intensive (2 mo): 3 tabs 4-FDC (HRZE) OD  |  Continuation (4 mo): 3 tabs 3-FDC (HRE) OD"
            weightKg < 65.0 -> "50–64 kg Band: 4 Tablets OD" to "Intensive (2 mo): 4 tabs 4-FDC (HRZE) OD  |  Continuation (4 mo): 4 tabs 3-FDC (HRE) OD"
            weightKg < 75.0 -> "65–74 kg Band: 5 Tablets OD" to "Intensive (2 mo): 5 tabs 4-FDC (HRZE) OD  |  Continuation (4 mo): 5 tabs 3-FDC (HRE) OD"
            else -> "≥75 kg Band: 6 Tablets OD" to "Intensive (2 mo): 6 tabs 4-FDC (HRZE) OD  |  Continuation (4 mo): 6 tabs 3-FDC (HRE) OD"
        }
    }

    // --- 5. Paracetamol Overdose 3-Bag IV NAC Calculator (Max weight cap 110 kg) ---
    fun paracetamolNacBags(weightKg: Double): NacBagsResult {
        val w = min(110.0, max(1.0, weightKg))
        val b1Mg = 150.0 * w
        val b2Mg = 50.0 * w
        val b3Mg = 100.0 * w
        val vol1 = if (w < 40.0) "${fmt(3.0 * w, 0)} mL D5W" else "200 mL D5W"
        val vol2 = if (w < 40.0) "${fmt(7.0 * w, 0)} mL D5W" else "500 mL D5W"
        val vol3 = if (w < 40.0) "${fmt(14.0 * w, 0)} mL D5W" else "1000 mL D5W"
        return NacBagsResult(
            bag1 = "Bag 1 (1 hr): ${fmt(b1Mg, 0)} mg (${fmt(b1Mg / 200.0, 1)} mL of 200 mg/mL) in $vol1",
            bag2 = "Bag 2 (4 hrs): ${fmt(b2Mg, 0)} mg (${fmt(b2Mg / 200.0, 1)} mL) in $vol2",
            bag3 = "Bag 3 (16 hrs): ${fmt(b3Mg, 0)} mg (${fmt(b3Mg / 200.0, 1)} mL) in $vol3",
            weightNote = if (weightKg > 110.0) "Capped at 110 kg max NAC dosing weight." else if (weightKg < 40.0) "Pediatric reduced diluent volumes used to prevent hyponatremia." else "Standard adult 3-bag volumes."
        )
    }

    // --- 6. Rabies RIG Calculator (India Category III) ---
    fun rabiesRigCalc(weightKg: Double): Pair<String, String> {
        val w = max(1.0, weightKg)
        val hrigIu = 20.0 * w
        val erigIu = 40.0 * w
        return "Human RIG (20 IU/kg): ${fmt(hrigIu, 0)} IU (${fmt(hrigIu / 150.0, 1)} mL of 150 IU/mL)" to
            "Equine RIG (40 IU/kg): ${fmt(erigIu, 0)} IU (${fmt(erigIu / 300.0, 1)} mL of 300 IU/mL)"
    }

    // --- 7. Pediatric Emergency Resuscitation Quick-Card (Broselow-Style) ---
    fun pediatricResusTape(weightKg: Double, ageYears: Double): PediatricResusResult {
        val w = max(2.0, weightKg)
        val uncuffed = if (ageYears < 1.0) 3.5 else (ageYears / 4.0) + 4.0
        val cuffed = if (ageYears < 1.0) 3.0 else (ageYears / 4.0) + 3.5
        val roundedUncuffed = ((uncuffed * 2.0).roundToInt()) / 2.0
        val roundedCuffed = ((cuffed * 2.0).roundToInt()) / 2.0
        val depth = roundedCuffed * 3.0
        val bolus = min(1000.0, 20.0 * w)
        val adrIv = min(1.0, 0.01 * w)
        val adrIm = min(0.5, 0.01 * w)
        val defib1 = min(200.0, 2.0 * w)
        val defib2 = min(360.0, 4.0 * w)
        val loraz = min(4.0, 0.1 * w)

        return PediatricResusResult(
            ettUncuffed = "${fmt(roundedUncuffed, 1)} mm",
            ettCuffed = "${fmt(roundedCuffed, 1)} mm (preferred)",
            ettDepthCm = "${fmt(depth, 1)} cm at lip",
            fluidBolusMl = "${fmt(bolus, 0)} mL NS/RL (20 mL/kg)",
            adrenalineIvMg = "${fmt(adrIv, 2)} mg IV (${fmt(adrIv * 10.0, 1)} mL of 1:10,000)",
            adrenalineImAnaphylaxisMl = "${fmt(adrIm, 2)} mL IM of 1:1000",
            defibFirstJ = "${fmt(defib1, 0)} J (2 J/kg)",
            defibSecondJ = "${fmt(defib2, 0)} J (4 J/kg)",
            lorazepamSeizureMg = "${fmt(loraz, 2)} mg IV (max 4 mg)"
        )
    }

    // --- 8. ABG 3-Step Quick Interpreter ---
    fun interpretAbg(ph: Double, pco2: Double, hco3: Double): ScoreResult {
        val primary = when {
            ph < 7.35 && hco3 < 22.0 && pco2 > 45.0 -> "Mixed Metabolic + Respiratory Acidosis"
            ph > 7.45 && hco3 > 26.0 && pco2 < 35.0 -> "Mixed Metabolic + Respiratory Alkalosis"
            ph < 7.35 && hco3 < 22.0 -> "Primary Metabolic Acidosis"
            ph < 7.35 && pco2 > 45.0 -> "Primary Respiratory Acidosis"
            ph > 7.45 && hco3 > 26.0 -> "Primary Metabolic Alkalosis"
            ph > 7.45 && pco2 < 35.0 -> "Primary Respiratory Alkalosis"
            ph in 7.35..7.45 && (pco2 < 35.0 || pco2 > 45.0 || hco3 < 22.0 || hco3 > 26.0) -> "Compensated or Mixed Acid-Base Disorder"
            else -> "Normal ABG"
        }

        val compNote = when {
            primary.contains("Primary Metabolic Acidosis") -> {
                val expectedPco2 = 1.5 * hco3 + 8.0
                val status = when {
                    pco2 < expectedPco2 - 2.0 -> "Additional Respiratory Alkalosis (pCO₂ lower than Winter's ${fmt(expectedPco2, 1)} ± 2)"
                    pco2 > expectedPco2 + 2.0 -> "Additional Respiratory Acidosis / Fatigue! (pCO₂ higher than Winter's ${fmt(expectedPco2, 1)} ± 2)"
                    else -> "Appropriate respiratory compensation (Winter's expected pCO₂: ${fmt(expectedPco2, 1)} ± 2 mmHg)"
                }
                "$status. Next: calculate Anion Gap (Na − [Cl + HCO₃])."
            }
            primary.contains("Primary Metabolic Alkalosis") -> {
                val exp = 0.7 * (hco3 - 24.0) + 40.0
                "Expected compensatory pCO₂ ≈ ${fmt(exp, 1)} ± 5 mmHg. Check volume status, K⁺, and diuretic/vomiting history."
            }
            primary.contains("Primary Respiratory Acidosis") -> {
                "Acute: HCO₃ rises ~1 per 10 mmHg pCO₂ rise; Chronic: rises ~3.5–4 per 10 mmHg. Assess airway, COPD, sedation, or exhaustion!"
            }
            primary.contains("Primary Respiratory Alkalosis") -> {
                "Rule out hypoxia, PE, sepsis, anxiety, salicylates, or early pregnancy."
            }
            primary.contains("Mixed") -> "Severe mixed disturbance — check Anion Gap, lactate, and ventilatory status immediately."
            else -> "pH 7.35–7.45 · pCO₂ 35–45 · HCO₃ 22–26."
        }

        val risk = when {
            ph < 7.20 || ph > 7.55 || primary.contains("Mixed") -> "HIGH"
            ph < 7.35 || ph > 7.45 -> "MODERATE"
            else -> "LOW"
        }
        return ScoreResult("pH ${fmt(ph, 2)} | pCO₂ ${fmt(pco2, 0)} | HCO₃ ${fmt(hco3, 1)}", risk, primary, compNote)
    }

    // --- 9. OBG: EDD & Gestational Age, APGAR, Bishop ---
    fun eddFromLmp(lmpIso: String): ScoreResult {
        return try {
            val lmp = LocalDate.parse(lmpIso.trim())
            val edd = lmp.plusDays(280)
            val today = LocalDate.now()
            val days = ChronoUnit.DAYS.between(lmp, today)
            val weeks = days / 7
            val remDays = days % 7
            val fmtOut = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US)
            val gaText = if (days in 0..310) "${weeks}w ${remDays}d" else "Check LMP date"
            val trimester = when {
                weeks < 14 -> "1st Trimester (avoid Doxycycline, ACEi/ARB, NSAIDs, Valproate)"
                weeks < 28 -> "2nd Trimester (safe window for Nitrofurantoin; Td/Influenza)"
                weeks <= 42 -> "3rd Trimester (avoid NSAIDs ≥20w & Nitrofurantoin ≥38w; Tdap 27–36w)"
                else -> "Verify LMP date"
            }
            ScoreResult("EDD: ${edd.format(fmtOut)} | GA: $gaText", "INFO", trimester, "Naegele's rule (LMP + 280 days). Confirm with 1st-trimester CRL scan.")
        } catch (_: Exception) {
            ScoreResult("Invalid Date", "MODERATE", "Use YYYY-MM-DD (e.g., 2026-06-15)", "Enter valid LMP date.")
        }
    }

    fun apgarScore(appearance: Int, pulse: Int, grimace: Int, activity: Int, respiration: Int): ScoreResult {
        val total = appearance + pulse + grimace + activity + respiration
        val (risk, interp, action) = when {
            total >= 7 -> Triple("LOW", "Reassuring Newborn ($total/10)", "Routine newborn care, skin-to-skin warmth, early breastfeeding.")
            total >= 4 -> Triple("MODERATE", "Moderately Depressed ($total/10)", "Stimulate, clear airway, provide PPV / oxygen; reassess at 5 min.")
            else -> Triple("HIGH", "Severely Depressed ($total/10)", "Immediate Neonatal Resuscitation (NRP): PPV, check HR <60 → chest compressions + Epinephrine.")
        }
        return ScoreResult("APGAR $total / 10", risk, interp, action)
    }

    fun bishopScore(dilation: Int, effacement: Int, station: Int, consistency: Int, position: Int): ScoreResult {
        val total = dilation + effacement + station + consistency + position
        val (risk, interp, action) = when {
            total >= 8 -> Triple("LOW", "Favorable Cervix ($total/13)", "High likelihood of successful vaginal delivery; Oxytocin induction feasible.")
            total >= 6 -> Triple("MODERATE", "Intermediate Cervix ($total/13)", "Consider cervical ripening or Oxytocin depending on parity.")
            else -> Triple("HIGH", "Unfavorable Cervix ($total/13)", "Cervical ripening needed first (PGE2 Dinoprostone gel, Misoprostol 25 mcg PV, or Foley balloon).")
        }
        return ScoreResult("Bishop $total / 13", risk, interp, action)
    }

    // --- 10. Glasgow-Blatchford (UGI Bleed) & Free Water Deficit ---
    fun glasgowBlatchford(bunPts: Int, hbPts: Int, sbpPts: Int, hr100: Boolean, melena: Boolean, syncope: Boolean, liver: Boolean, heartFail: Boolean): ScoreResult {
        var pts = bunPts + hbPts + sbpPts
        if (hr100) pts += 1
        if (melena) pts += 1
        if (syncope) pts += 2
        if (liver) pts += 2
        if (heartFail) pts += 2
        val (risk, interp, action) = when {
            pts == 0 -> Triple("LOW", "Very Low Risk (0)", "Safe for outpatient endoscopy follow-up if reliable.")
            pts <= 5 -> Triple("MODERATE", "Moderate Risk ($pts)", "Admit, start IV Pantoprazole, crossmatch blood, endoscopy within 24h.")
            else -> Triple("HIGH", "High Risk (≥6 — High need for intervention)", "Resuscitate (2 large-bore IVs, restrict PRBC trigger Hb <7), IV Pantoprazole + Octreotide/Terlipressin + Ceftriaxone if cirrhosis, urgent endoscopy <12–24h.")
        }
        return ScoreResult("GBS $pts / 23", risk, interp, action)
    }

    fun freeWaterDeficit(weightKg: Double, serumNa: Double, factor: Double): ScoreResult {
        val na = max(140.0, serumNa)
        val deficitL = factor * weightKg * ((na / 140.0) - 1.0)
        return ScoreResult(
            "${fmt(deficitL, 2)} Liters (${fmt(deficitL * 1000.0, 0)} mL)",
            if (na >= 155) "HIGH" else "MODERATE",
            "TBW factor $factor · Measured Na⁺ ${fmt(na, 0)} mEq/L",
            "Replace gradually over 48–72 hours (D5W or oral free water). NEVER drop Na⁺ faster than 10 mEq/L in 24 hrs (cerebral edema risk!)."
        )
    }

    // --- Core v1.0.0 Scores (Preserved 100%) ---
    fun ckdEpi2021(ageYears: Double, serumCrMgDl: Double, isFemale: Boolean): ScoreResult {
        val cr = max(0.1, serumCrMgDl)
        val kappa = if (isFemale) 0.7 else 0.9
        val alpha = if (isFemale) -0.241 else -0.302
        val sexFactor = if (isFemale) 1.012 else 1.0
        val egfr = 142.0 * min(cr / kappa, 1.0).pow(alpha) * max(cr / kappa, 1.0).pow(-1.200) * (0.9938.pow(ageYears)) * sexFactor
        val (risk, stage, action) = when {
            egfr >= 90 -> Triple("LOW", "G1 — Normal / High (≥90)", "No renal drug dose reduction needed unless albuminuria present.")
            egfr >= 60 -> Triple("LOW", "G2 — Mildly decreased (60–89)", "Standard dosing for most drugs; monitor if nephrotoxins added.")
            egfr >= 45 -> Triple("MODERATE", "G3a — Mild-moderate CKD (45–59)", "Check renal bands for Metformin, DOACs, and antibiotics.")
            egfr >= 30 -> Triple("MODERATE", "G3b — Moderate-severe CKD (30–44)", "Adjust renally cleared drugs; avoid NSAIDs; cap Metformin ≤1000 mg/day.")
            egfr >= 15 -> Triple("HIGH", "G4 — Severe CKD (15–29)", "Strict renal dosing required. Avoid Metformin, Nitrofurantoin, NSAIDs, Mg-antacids.")
            else -> Triple("HIGH", "G5 — Kidney Failure (<15)", "Dialysis-level dosing required; check post-HD supplemental doses.")
        }
        return ScoreResult("${fmt(egfr, 1)} mL/min/1.73m²", risk, stage, action, applyCrCl = egfr)
    }

    fun cockcroftGault(ageYears: Double, weightKg: Double, serumCrMgDl: Double, isFemale: Boolean): ScoreResult {
        val cr = max(0.1, serumCrMgDl)
        var crCl = ((140.0 - ageYears) * weightKg) / (72.0 * cr)
        if (isFemale) crCl *= 0.85
        val (risk, interp, action) = when {
            crCl >= 50 -> Triple("LOW", "CrCl ≥50 mL/min", "Standard adult dosing for most medications.")
            crCl >= 30 -> Triple("MODERATE", "CrCl 30–49 mL/min", "Apply 30–50 renal adjustment band on drug cards.")
            crCl >= 10 -> Triple("HIGH", "CrCl 10–29 mL/min", "Apply 10–30 renal band; avoid Nitrofurantoin & Metformin.")
            else -> Triple("HIGH", "CrCl <10 mL/min", "Apply <10 / HD band; review nephrotoxins immediately.")
        }
        return ScoreResult("${fmt(crCl, 1)} mL/min", risk, interp, action, applyCrCl = crCl)
    }

    fun childPugh(bilirubinPts: Int, albuminPts: Int, inrPts: Int, ascitesPts: Int, encephPts: Int): ScoreResult {
        val total = bilirubinPts + albuminPts + inrPts + ascitesPts + encephPts
        val (cls, risk, action) = when {
            total <= 6 -> Triple("A", "LOW", "Well-compensated cirrhosis. Most drugs safe at standard doses; avoid NSAIDs.")
            total <= 9 -> Triple("B", "MODERATE", "Significant compromise. Reduce hepatically cleared drugs; cap Paracetamol ≤2 g/day.")
            else -> Triple("C", "HIGH", "Decompensated cirrhosis. Avoid hepatotoxins, NSAIDs, sedatives; check Hepatic C band.")
        }
        return ScoreResult("$total pts — Class $cls", risk, "Child-Pugh Class $cls ($total / 15 points)", action, applyChildPugh = cls)
    }

    fun meldNa(bilirubin: Double, inr: Double, creatinine: Double, sodium: Double, onDialysis: Boolean): ScoreResult {
        val bili = max(1.0, bilirubin)
        val inrClamped = max(1.0, inr)
        val cr = if (onDialysis) 4.0 else min(4.0, max(1.0, creatinine))
        val na = min(137.0, max(125.0, sodium))
        val meldRaw = 3.78 * ln(bili) + 11.2 * ln(inrClamped) + 9.57 * ln(cr) + 6.43
        val meld = min(40.0, max(6.0, meldRaw.roundToInt().toDouble()))
        val meldNaVal = if (meld > 11.0) min(40.0, (meld + 1.32 * (137.0 - na) - (0.033 * meld * (137.0 - na))).roundToInt().toDouble()) else meld
        val (risk, mort) = when {
            meldNaVal < 10 -> "LOW" to "~1.9% 90-day mortality"
            meldNaVal < 20 -> "MODERATE" to "~6% 90-day mortality"
            meldNaVal < 30 -> "HIGH" to "~19.6% 90-day mortality — consider transplant referral"
            else -> "HIGH" to ">50% 90-day mortality — urgent hepatology / transplant evaluation"
        }
        return ScoreResult("MELD-Na ${fmt(meldNaVal, 0)}", risk, mort, "Avoid nephrotoxins, NSAIDs, and excessive diuresis; screen for SBP & varices.")
    }

    fun cha2ds2Vasc(chf: Boolean, htn: Boolean, age75: Boolean, dm: Boolean, strokeTia: Boolean, vascular: Boolean, age65to74: Boolean, female: Boolean): ScoreResult {
        var pts = 0
        if (chf) pts += 1; if (htn) pts += 1; if (age75) pts += 2 else if (age65to74) pts += 1
        if (dm) pts += 1; if (strokeTia) pts += 2; if (vascular) pts += 1; if (female) pts += 1
        val eff = if (female) pts - 1 else pts
        val (risk, interp, action) = when {
            eff == 0 -> Triple("LOW", "Low thromboembolic risk", "Anticoagulation generally not required (no aspirin for AF stroke prevention).")
            eff == 1 -> Triple("MODERATE", "Intermediate stroke risk", "Consider oral anticoagulation (DOAC preferred over Warfarin) after checking HAS-BLED.")
            else -> Triple("HIGH", "High stroke risk — Anticoagulate", "Oral anticoagulation strongly recommended (Apixaban / Rivaroxaban / Dabigatran or Warfarin — check CrCl first).")
        }
        return ScoreResult("$pts / 9", risk, interp, action)
    }

    fun hasBled(htn: Boolean, abnormalRenal: Boolean, abnormalLiver: Boolean, stroke: Boolean, bleeding: Boolean, labileInr: Boolean, elderly65: Boolean, drugs: Boolean, alcohol: Boolean): ScoreResult {
        val pts = listOf(htn, abnormalRenal, abnormalLiver, stroke, bleeding, labileInr, elderly65, drugs, alcohol).count { it }
        val (risk, interp, action) = when {
            pts <= 1 -> Triple("LOW", "Low bleeding risk (~1%/yr)", "Safe to initiate anticoagulation if indicated.")
            pts == 2 -> Triple("MODERATE", "Moderate bleeding risk (~1.9%/yr)", "Proceed with anticoagulation; optimize BP and review NSAIDs.")
            else -> Triple("HIGH", "High bleeding risk (≥3)", "Does NOT contraindicate anticoagulation — fix modifiable risks (BP, NSAIDs, alcohol) and monitor closely.")
        }
        return ScoreResult("$pts / 9", risk, interp, action)
    }

    fun curb65(confusion: Boolean, ureaOver7: Boolean, rr30: Boolean, lowBp: Boolean, age65: Boolean): ScoreResult {
        val pts = listOf(confusion, ureaOver7, rr30, lowBp, age65).count { it }
        val (risk, interp, action) = when {
            pts <= 1 -> Triple("LOW", "Low mortality (<3%)", "OPD management: Amox-Clav + Azithromycin (or Doxycycline) per ICMR CAP.")
            pts == 2 -> Triple("MODERATE", "Moderate mortality (~9%)", "Admit to medical ward: IV Ceftriaxone 1–2 g OD + Azithromycin 500 mg OD.")
            else -> Triple("HIGH", "Severe CAP (15–40% mortality)", "Urgent ICU: IV Beta-lactam + IV Azithromycin; monitor SpO₂ & lactate.")
        }
        return ScoreResult("$pts / 5", risk, interp, action)
    }

    fun wellsDvt(cancer: Boolean, paralysis: Boolean, bedridden3d: Boolean, tenderness: Boolean, entireLegSwollen: Boolean, calf3cm: Boolean, pittingEdema: Boolean, collateralVeins: Boolean, priorDvt: Boolean, altDiagLikely: Boolean): ScoreResult {
        var pts = listOf(cancer, paralysis, bedridden3d, tenderness, entireLegSwollen, calf3cm, pittingEdema, collateralVeins, priorDvt).count { it }
        if (altDiagLikely) pts -= 2
        val (risk, interp, action) = if (pts >= 2) Triple("HIGH", "DVT Likely (≥2)", "Perform compression venous Doppler ultrasound directly.")
        else Triple("LOW", "DVT Unlikely (<2)", "Check D-dimer: negative rules out DVT; positive → Doppler ultrasound.")
        return ScoreResult("$pts pts", risk, interp, action)
    }

    fun wellsPe(dvtSigns: Boolean, peMostLikely: Boolean, hrOver100: Boolean, immobOrSurg: Boolean, priorDvtPe: Boolean, hemoptysis: Boolean, malignancy: Boolean): ScoreResult {
        var pts = 0.0
        if (dvtSigns) pts += 3.0; if (peMostLikely) pts += 3.0; if (hrOver100) pts += 1.5
        if (immobOrSurg) pts += 1.5; if (priorDvtPe) pts += 1.5; if (hemoptysis) pts += 1.0; if (malignancy) pts += 1.0
        val (risk, interp, action) = if (pts > 4.0) Triple("HIGH", "PE Likely (>4)", "Proceed directly to CTPA; start empiric anticoagulation if delayed and no bleeding risk.")
        else Triple("LOW", "PE Unlikely (≤4)", "Check D-dimer (negative rules out PE).")
        return ScoreResult("${fmt(pts, 1)} pts", risk, interp, action)
    }

    fun heartScore(historyPts: Int, ecgPts: Int, agePts: Int, riskFactorPts: Int, troponinPts: Int): ScoreResult {
        val total = historyPts + ecgPts + agePts + riskFactorPts + troponinPts
        val (risk, interp, action) = when {
            total <= 3 -> Triple("LOW", "Low risk (~1.7% 6-wk MACE)", "Consider early discharge with outpatient follow-up if serial troponins & ECG normal.")
            total <= 6 -> Triple("MODERATE", "Moderate risk (~12–17% MACE)", "Admit for observation, serial troponins, and cardiology review.")
            else -> Triple("HIGH", "High risk (~50–65% MACE)", "Immediate ACS protocol (Aspirin + P2Y12 + Heparin) and urgent cardiology.")
        }
        return ScoreResult("$total / 10", risk, interp, action)
    }

    fun centorMcIsaac(exudate: Boolean, tenderNodes: Boolean, fever: Boolean, noCough: Boolean, ageGroup: Int): ScoreResult {
        var pts = listOf(exudate, tenderNodes, fever, noCough).count { it }
        pts += when (ageGroup) { 0 -> 1; 2 -> -1; else -> 0 }
        val (risk, interp, action) = when {
            pts <= 1 -> Triple("LOW", "Low risk (<10% GAS)", "No antibiotic needed — symptomatic relief.")
            pts <= 3 -> Triple("MODERATE", "Intermediate risk (15–35% GAS)", "Throat swab / RADT if available; consider clinical antibiotic if high rheumatic risk.")
            else -> Triple("HIGH", "High risk (>50% GAS)", "Treat empirically: Amoxicillin 500 mg BD × 10d (or Benzathine Penicillin G IM; Azithromycin if allergic).")
        }
        return ScoreResult("$pts pts", risk, interp, action)
    }

    fun qSofaAndMap(alteredMental: Boolean, rr22: Boolean, sbp: Double, dbp: Double): ScoreResult {
        val map = (sbp + 2.0 * dbp) / 3.0
        val pts = listOf(alteredMental, rr22, sbp <= 100.0).count { it }
        val (risk, interp, action) = if (pts >= 2 || map < 65.0) {
            Triple("HIGH", "qSOFA $pts/3 · MAP ${fmt(map, 0)} mmHg — High Sepsis Risk", "Hour-1 Sepsis Bundle: cultures, broad-spectrum IV antibiotics, 30 mL/kg crystalloid, Noradrenaline if MAP <65.")
        } else {
            Triple("LOW", "qSOFA $pts/3 · MAP ${fmt(map, 0)} mmHg", "Continue monitoring vitals and lactate if infection suspected.")
        }
        return ScoreResult("qSOFA $pts/3 | MAP ${fmt(map, 0)}", risk, interp, action)
    }

    fun gcs(eye: Int, verbal: Int, motor: Int): ScoreResult {
        val total = eye + verbal + motor
        val (risk, interp, action) = when {
            total <= 8 -> Triple("HIGH", "Severe Coma (GCS ≤8)", "Airway at risk — prepare for intubation; check blood glucose immediately.")
            total <= 12 -> Triple("MODERATE", "Moderate Impairment (9–12)", "Close neuro-monitoring, head elevation 30°, urgent CT brain.")
            else -> Triple("LOW", "Mild / Alert (13–15)", "Serial neuro checks; document E${eye}V${verbal}M${motor}.")
        }
        return ScoreResult("$total / 15 (E${eye}V${verbal}M${motor})", risk, interp, action)
    }

    fun correctedCalcium(measuredCa: Double, albumin: Double): ScoreResult {
        val corr = measuredCa + 0.8 * (4.0 - albumin)
        return ScoreResult("${fmt(corr, 2)} mg/dL", if (corr < 8.5 || corr > 10.5) "MODERATE" else "LOW", "Normal: 8.5–10.5 mg/dL", "Check ionized calcium if acid-base disturbance present.")
    }

    fun correctedSodium(measuredNa: Double, glucoseMgDl: Double): ScoreResult {
        val factor = if (glucoseMgDl > 400.0) 2.4 else 1.6
        val corr = measuredNa + factor * ((glucoseMgDl - 100.0) / 100.0)
        return ScoreResult("${fmt(corr, 1)} mEq/L", if (corr < 135 || corr > 145) "MODERATE" else "LOW", "Corrected for Glucose ${fmt(glucoseMgDl, 0)} mg/dL (factor $factor)", "Use corrected Na⁺ to guide DKA / HHS fluid choice.")
    }

    fun anionGap(na: Double, cl: Double, hco3: Double, albumin: Double = 4.0): ScoreResult {
        val ag = na - (cl + hco3)
        val corrAg = ag + 2.5 * (4.0 - albumin)
        return ScoreResult("AG ${fmt(ag, 1)} (Alb-corr ${fmt(corrAg, 1)})", if (corrAg > 12.0) "HIGH" else "LOW", if (corrAg > 12.0) "High Anion Gap Metabolic Acidosis (HAGMA)" else "Normal Anion Gap (8–12 mEq/L)", if (corrAg > 12.0) "Check GOLDMARK: Lactate, Ketones (DKA), Uremia, Salicylates, Methanol/Ethylene glycol." else "If acidemic, consider diarrhea or RTA (NAGMA).")
    }

    fun qtc(qtMs: Double, hrBpm: Double): ScoreResult {
        val rrSec = 60.0 / max(20.0, hrBpm)
        val bazett = qtMs / sqrt(rrSec)
        val fridericia = qtMs / rrSec.pow(1.0 / 3.0)
        val (risk, interp, action) = when {
            bazett >= 500 -> Triple("HIGH", "Severely Prolonged QTc (≥500 ms)", "High Torsades risk! Stop QT-prolonging drugs; correct K⁺ >4.0 & Mg²⁺ >2.0.")
            bazett >= 460 -> Triple("MODERATE", "Borderline / Prolonged QTc", "Avoid stacking QT-prolonging medications; recheck electrolytes.")
            else -> Triple("LOW", "Normal QTc", "Fridericia (${fmt(fridericia, 0)} ms) is more accurate at HR >100 or <60 bpm.")
        }
        return ScoreResult("Bazett ${fmt(bazett, 0)} ms | Frid ${fmt(fridericia, 0)} ms", risk, interp, action)
    }

    fun bmiAndBsa(weightKg: Double, heightCm: Double): ScoreResult {
        val hM = max(0.3, heightCm / 100.0)
        val bmi = weightKg / (hM * hM)
        val bsa = sqrt((heightCm * weightKg) / 3600.0)
        val cat = when {
            bmi < 18.5 -> "Underweight"
            bmi < 23.0 -> "Normal (Asian-Indian cutoff <23)"
            bmi < 25.0 -> "Overweight (Asian-Indian 23–24.9)"
            else -> "Obese (Asian-Indian ≥25)"
        }
        return ScoreResult("BMI ${fmt(bmi, 1)} | BSA ${fmt(bsa, 2)} m²", "INFO", cat, "BSA used for chemotherapy & certain pediatric drug calculations.")
    }

    fun convertSteroid(fromIndex: Int, doseMg: Double): List<Pair<String, String>> {
        val factors = listOf(20.0, 5.0, 4.0, 0.75)
        val names = listOf("Hydrocortisone", "Prednisolone", "Methylprednisolone", "Dexamethasone")
        val baseUnits = doseMg / factors[fromIndex.coerceIn(0, 3)]
        return names.mapIndexed { idx, name -> name to "${fmt(baseUnits * factors[idx], 2)} mg" }
    }

    fun convertDiuretic(fromIndex: Int, doseMg: Double): List<Pair<String, String>> {
        val factors = listOf(40.0, 20.0, 20.0, 1.0)
        val names = listOf("Furosemide (Oral)", "Furosemide (IV)", "Torsemide (Oral/IV)", "Bumetanide (Oral/IV)")
        val baseUnits = doseMg / factors[fromIndex.coerceIn(0, 3)]
        return names.mapIndexed { idx, name -> name to "${fmt(baseUnits * factors[idx], 1)} mg" }
    }

    // Pediatric Age -> Estimated Weight (PALS / APLS Standard Formulas)
    fun estimateWeightFromMonths(months: Double): Double {
        val m = max(0.0, min(12.0, months))
        return (m + 9.0) / 2.0
    }

    fun estimateWeightFromYears(years: Double): Double {
        val y = max(1.0, min(14.0, years))
        return if (y <= 5.0) (y * 2.0) + 8.0 else (y * 3.0) + 7.0
    }

    // --- v2.0.0 Additional Bedside Calculators ---
    fun osmolarGap(measuredOsm: Double, na: Double, glucoseMgDl: Double, bunMgDl: Double): ScoreResult {
        val calcOsm = 2.0 * na + (glucoseMgDl / 18.0) + (bunMgDl / 2.8)
        val gap = measuredOsm - calcOsm
        val (risk, interp, action) = when {
            gap > 20.0 -> Triple("HIGH", "Markedly Elevated Osmolar Gap (>20)", "Strongly suspect Toxic Alcohol (Methanol / Ethylene Glycol) — start Fomepizole/Ethanol + NaHCO₃ + Dialysis!")
            gap > 10.0 -> Triple("MODERATE", "Elevated Osmolar Gap (>10)", "Consider toxic alcohols, ethanol, mannitol, or severe lactic/ketoacidosis.")
            else -> Triple("LOW", "Normal Osmolar Gap (≤10)", "Calculated Osm: ${fmt(calcOsm, 1)} mOsm/kg.")
        }
        return ScoreResult("Gap ${fmt(gap, 1)} (Calc ${fmt(calcOsm, 0)})", risk, interp, action)
    }

    fun fenaAndFeurea(uNa: Double, sNa: Double, uCr: Double, sCr: Double, uUrea: Double = 0.0, sUrea: Double = 0.0): ScoreResult {
        val fena = if (sNa > 0 && uCr > 0) ((uNa * sCr) / (sNa * uCr)) * 100.0 else 0.0
        val feurea = if (sUrea > 0 && uCr > 0 && uUrea > 0) ((uUrea * sCr) / (sUrea * uCr)) * 100.0 else null
        val (risk, interp, action) = when {
            fena < 1.0 -> Triple("LOW", "FENa <1% — Suggests Pre-Renal AKI (or HRS / Contrast / GN)", "Assess fluid responsiveness; give balanced crystalloid if dry. Note: Diuretics falsely raise FENa (use FEurea <35%!).")
            fena > 2.0 -> Triple("HIGH", "FENa >2% — Suggests Intrinsic ATN (or Diuretic Effect)", "Avoid nephrotoxins, check urine muddy brown casts, adjust renal drug doses.")
            else -> Triple("MODERATE", "Indeterminate FENa (1–2%)", "Correlate with urine microscopy and clinical volume status.")
        }
        val feText = if (feurea != null) "FENa ${fmt(fena, 2)}% | FEurea ${fmt(feurea, 1)}%" else "FENa ${fmt(fena, 2)}%"
        return ScoreResult(feText, risk, interp, action)
    }

    fun correctedPhenytoin(measuredLevel: Double, albumin: Double, isEsrd: Boolean): ScoreResult {
        val coeff = if (isEsrd) 0.1 else 0.2
        val denom = (coeff * albumin) + 0.1
        val corr = if (denom > 0) measuredLevel / denom else measuredLevel
        val (risk, interp) = when {
            corr > 20.0 -> "HIGH" to "Toxic Range (>20 mcg/mL) — watch nystagmus, ataxia, lethargy!"
            corr < 10.0 -> "MODERATE" to "Subtherapeutic (<10 mcg/mL)"
            else -> "LOW" to "Therapeutic Range (10–20 mcg/mL)"
        }
        return ScoreResult("Corrected ${fmt(corr, 1)} mcg/mL", risk, interp, "Adjusted for Albumin ${fmt(albumin, 1)} g/dL${if (isEsrd) " (ESRD/CrCl <10)" else ""}.")
    }

    fun bisapScore(bunOver25: Boolean, impairedMental: Boolean, sirs2: Boolean, ageOver60: Boolean, pleuralEffusion: Boolean): ScoreResult {
        val pts = listOf(bunOver25, impairedMental, sirs2, ageOver60, pleuralEffusion).count { it }
        val (risk, interp, action) = when {
            pts <= 1 -> Triple("LOW", "Low Mortality (<1%)", "Ward management with moderate Ringer's Lactate (1.5 mL/kg/hr) & early oral feeding.")
            pts == 2 -> Triple("MODERATE", "Moderate Risk (~2% mortality)", "Close HDU monitoring of vitals, urine output, and organ function.")
            else -> Triple("HIGH", "Severe Pancreatitis Risk (≥3 — 5–22% mortality)", "ICU monitoring, aggressive organ support, check CT at 48–72h if not improving.")
        }
        return ScoreResult("BISAP $pts / 5", risk, interp, action)
    }

    fun percRule(age50: Boolean, hr100: Boolean, spo2Under95: Boolean, legSwelling: Boolean, hemoptysis: Boolean, surgery4w: Boolean, priorVte: Boolean, estrogen: Boolean): ScoreResult {
        val anyPos = listOf(age50, hr100, spo2Under95, legSwelling, hemoptysis, surgery4w, priorVte, estrogen).any { it }
        return if (!anyPos) {
            ScoreResult("PERC Negative (0/8)", "LOW", "PE Ruled Out (<2% risk) IF low pre-test gestalt!", "No D-dimer or CTPA needed when clinical gestalt is low (<15%).")
        } else {
            ScoreResult("PERC Positive", "MODERATE", "Cannot rule out PE by PERC alone", "Proceed to Wells PE score + D-dimer / CTPA.")
        }
    }

    fun pediatricDehydrationPlan(weightKg: Double, isInfantUnder12Mo: Boolean): Pair<String, String> {
        val w = max(1.0, weightKg)
        val planB = 75.0 * w
        val planC1 = 30.0 * w
        val planC2 = 70.0 * w
        val bStr = "WHO Plan B (Some Dehydration): ${fmt(planB, 0)} mL ORS over 4 hours (${fmt(planB / 4.0, 0)} mL/hr)."
        val cStr = if (isInfantUnder12Mo) {
            "WHO Plan C (<12 mo): ${fmt(planC1, 0)} mL IV RL over 1 hr, then ${fmt(planC2, 0)} mL IV RL over 5 hrs (total ${fmt(planC1 + planC2, 0)} mL)."
        } else {
            "WHO Plan C (≥1 yr): ${fmt(planC1, 0)} mL IV RL over 30 min, then ${fmt(planC2, 0)} mL IV RL over 2.5 hrs (total ${fmt(planC1 + planC2, 0)} mL)."
        }
        return bStr to cStr
    }

    fun rsiDrugDoses(weightKg: Double): List<Pair<String, String>> {
        val w = max(1.0, weightKg)
        return listOf(
            "Ketamine (Induction — Best in Shock/Asthma)" to "${fmt(1.5 * w, 0)} mg IV (1.5 mg/kg)",
            "Etomidate (Induction — Hemodynamically Neutral)" to "${fmt(0.3 * w, 0)} mg IV (0.3 mg/kg)",
            "Propofol (Induction — Avoid in Hypotension!)" to "${fmt(1.5 * w, 0)} mg IV (1.5 mg/kg)",
            "Succinylcholine (Paralytic — NO HyperK⁺/Burns >48h!)" to "${fmt(1.5 * w, 0)} mg IV (1.5 mg/kg)",
            "Rocuronium (Paralytic — Safe in HyperK⁺)" to "${fmt(1.2 * w, 0)} mg IV (1.2 mg/kg)"
        )
    }

    fun hba1cToEagMgDl(hba1cPercent: Double): Double = 28.7 * hba1cPercent - 46.7
    fun ureaToBun(ureaMgDl: Double): Double = ureaMgDl / 2.1428
    fun crMgDlToUmol(crMgDl: Double): Double = crMgDl * 88.4
}

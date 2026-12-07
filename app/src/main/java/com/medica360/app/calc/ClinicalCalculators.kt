package com.medica360.app.calc

import com.medica360.app.data.InfusionConfig
import com.medica360.app.data.InfusionDilution
import com.medica360.app.data.PediatricDosing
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
    val syrupVolumes: List<Pair<String, String>> // (Syrup label, "X.X - Y.Y mL/dose")
)

data class InfusionRateResult(
    val mlPerHour: Double,
    val microDropsPerMin: Double, // 60 gtt/mL (equals mL/hr)
    val macro15DropsPerMin: Double, // 15 gtt/mL
    val macro20DropsPerMin: Double, // 20 gtt/mL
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

object ClinicalCalculators {

    fun fmt(value: Double, decimals: Int = 1): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        val formatted = String.format(java.util.Locale.US, "%.${decimals}f", value)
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

        return PediatricCalcResult(
            dailyMinMg = dailyMin,
            dailyMaxMg = dailyMax,
            singleMinMg = singleMin,
            singleMaxMg = singleMax,
            cappedAtAdultMax = capped,
            syrupVolumes = syrupVolumes
        )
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
                // For insulin: drugAmountMg stores total units, volumeMl stores mL
                val unitsPerMl = dilution.drugAmountMg / dilution.volumeMl
                (targetDose * w) / unitsPerMl
            }
            "g/hr" -> {
                // For MgSO4: drugAmountMg stores total mg, so g/mL = (drugAmountMg/1000)/volumeMl
                val gPerMl = (dilution.drugAmountMg / 1000.0) / dilution.volumeMl
                targetDose / gPerMl
            }
            "mEq/hr" -> {
                // For KCl: drugAmountMg stores total mEq in bag
                val mEqPerMl = dilution.drugAmountMg / dilution.volumeMl
                targetDose / mEqPerMl
            }
            else -> 0.0
        }

        val microDrops = mlPerHr // 60 gtt/mL => (mL/hr * 60) / 60 = mL/hr
        val macro15 = (mlPerHr * 15.0) / 60.0
        val macro20 = (mlPerHr * 20.0) / 60.0

        val summary = "${fmt(targetDose, 2)} ${config.doseUnit} (${fmt(w, 1)} kg)"
        return InfusionRateResult(
            mlPerHour = mlPerHr,
            microDropsPerMin = microDrops,
            macro15DropsPerMin = macro15,
            macro20DropsPerMin = macro20,
            doseSummary = summary
        )
    }

    // --- 3. IV Fluid Rate Calculator (Per Day, 500 mL Bottles, Per Hour, Microdrops, Drops) ---
    fun calculateFluidRatesFromDailyMl(mlPerDay: Double): FluidRateResult {
        val daily = max(0.0, mlPerDay)
        val mlHr = daily / 24.0
        return FluidRateResult(
            mlPerDay = daily,
            bottles500MlPerDay = daily / 500.0,
            mlPerHour = mlHr,
            microDropsPerMin = mlHr,
            macro15DropsPerMin = (mlHr * 15.0) / 60.0,
            macro20DropsPerMin = (mlHr * 20.0) / 60.0
        )
    }

    // Pediatric Holliday-Segar (4-2-1 rule / 100-50-20 per day)
    fun hollidaySegarDailyMl(weightKg: Double): Double {
        val w = max(0.0, weightKg)
        return when {
            w <= 10.0 -> w * 100.0
            w <= 20.0 -> 1000.0 + (w - 10.0) * 50.0
            else -> 1500.0 + (w - 20.0) * 20.0
        }
    }

    // Parkland Formula for Burns: 4 mL x kg x %TBSA (half in first 8h, half in next 16h)
    fun parklandBurnsFirst24HrMl(weightKg: Double, tbsaPercent: Double): Pair<Double, Double> {
        val total = 4.0 * max(0.0, weightKg) * min(100.0, max(0.0, tbsaPercent))
        val first8HrRate = (total / 2.0) / 8.0
        return total to first8HrRate
    }

    // --- 4. NTEP India Adult TB Weight-Band Counter (4-FDC HRZE / 3-FDC HRE) ---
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

    // --- 5. Rabies RIG Calculator (India Category III) ---
    fun rabiesRigCalc(weightKg: Double): Pair<String, String> {
        val w = max(1.0, weightKg)
        val hrigIu = 20.0 * w
        val hrigMl = hrigIu / 150.0 // Standard 150 IU/mL vial
        val erigIu = 40.0 * w
        val erigMl = erigIu / 300.0 // Standard 300 IU/mL vial
        return "Human RIG (20 IU/kg): ${fmt(hrigIu, 0)} IU (${fmt(hrigMl, 1)} mL of 150 IU/mL)" to
            "Equine RIG (40 IU/kg): ${fmt(erigIu, 0)} IU (${fmt(erigMl, 1)} mL of 300 IU/mL)"
    }

    // --- 6. Clinical Scores ---

    // CKD-EPI 2021 (Race-Free)
    fun ckdEpi2021(ageYears: Double, serumCrMgDl: Double, isFemale: Boolean): ScoreResult {
        val cr = max(0.1, serumCrMgDl)
        val kappa = if (isFemale) 0.7 else 0.9
        val alpha = if (isFemale) -0.241 else -0.302
        val sexFactor = if (isFemale) 1.012 else 1.0
        val minPart = min(cr / kappa, 1.0).pow(alpha)
        val maxPart = max(cr / kappa, 1.0).pow(-1.200)
        val egfr = 142.0 * minPart * maxPart * (0.9938.pow(ageYears)) * sexFactor

        val (risk, stage, action) = when {
            egfr >= 90 -> Triple("LOW", "G1 — Normal / High (≥90)", "No renal drug dose reduction needed unless albuminuria present.")
            egfr >= 60 -> Triple("LOW", "G2 — Mildly decreased (60–89)", "Standard dosing for most drugs; monitor if nephrotoxins added.")
            egfr >= 45 -> Triple("MODERATE", "G3a — Mild-moderate CKD (45–59)", "Check renal bands for Metformin, DOACs, and antibiotics.")
            egfr >= 30 -> Triple("MODERATE", "G3b — Moderate-severe CKD (30–44)", "Adjust renally cleared drugs; avoid NSAIDs; cap Metformin ≤1000 mg/day.")
            egfr >= 15 -> Triple("HIGH", "G4 — Severe CKD (15–29)", "Strict renal dosing required. Avoid Metformin, Nitrofurantoin, NSAIDs, Mg-antacids.")
            else -> Triple("HIGH", "G5 — Kidney Failure (<15)", "Dialysis-level dosing required; check post-HD supplemental doses.")
        }
        return ScoreResult(
            scoreText = "${fmt(egfr, 1)} mL/min/1.73m²",
            riskLevel = risk,
            interpretation = stage,
            nextAction = action,
            applyCrCl = egfr
        )
    }

    // Cockcroft-Gault CrCl (Preferred for drug dosing)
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
        return ScoreResult(
            scoreText = "${fmt(crCl, 1)} mL/min",
            riskLevel = risk,
            interpretation = interp,
            nextAction = action,
            applyCrCl = crCl
        )
    }

    // Child-Pugh Score (5–15)
    fun childPugh(
        bilirubinPts: Int, // 1, 2, 3
        albuminPts: Int,   // 1, 2, 3
        inrPts: Int,       // 1, 2, 3
        ascitesPts: Int,   // 1, 2, 3
        encephPts: Int     // 1, 2, 3
    ): ScoreResult {
        val total = bilirubinPts + albuminPts + inrPts + ascitesPts + encephPts
        val (cls, risk, action) = when {
            total <= 6 -> Triple("A", "LOW", "Well-compensated cirrhosis. Most drugs safe at standard doses; avoid NSAIDs.")
            total <= 9 -> Triple("B", "MODERATE", "Significant functional compromise. Reduce hepatically cleared drugs (e.g., 25–50%); cap Paracetamol ≤2 g/day.")
            else -> Triple("C", "HIGH", "Decompensated cirrhosis. Avoid hepatotoxins, NSAIDs, sedatives, and high first-pass drugs; check Hepatic C band.")
        }
        return ScoreResult(
            scoreText = "$total pts — Class $cls",
            riskLevel = risk,
            interpretation = "Child-Pugh Class $cls ($total / 15 points)",
            nextAction = action,
            applyChildPugh = cls
        )
    }

    // MELD-Na Score
    fun meldNa(bilirubin: Double, inr: Double, creatinine: Double, sodium: Double, onDialysis: Boolean): ScoreResult {
        val bili = max(1.0, bilirubin)
        val inrClamped = max(1.0, inr)
        val cr = if (onDialysis) 4.0 else min(4.0, max(1.0, creatinine))
        val na = min(137.0, max(125.0, sodium))
        val meldRaw = 3.78 * ln(bili) + 11.2 * ln(inrClamped) + 9.57 * ln(cr) + 6.43
        val meld = min(40.0, max(6.0, meldRaw.roundToInt().toDouble()))
        val meldNaVal = if (meld > 11.0) {
            min(40.0, (meld + 1.32 * (137.0 - na) - (0.033 * meld * (137.0 - na))).roundToInt().toDouble())
        } else meld

        val (risk, mort) = when {
            meldNaVal < 10 -> "LOW" to "~1.9% 90-day mortality"
            meldNaVal < 20 -> "MODERATE" to "~6% 90-day mortality"
            meldNaVal < 30 -> "HIGH" to "~19.6% 90-day mortality — consider transplant referral"
            else -> "HIGH" to ">50% 90-day mortality — urgent hepatology / transplant evaluation"
        }
        return ScoreResult(
            scoreText = "MELD-Na ${fmt(meldNaVal, 0)}",
            riskLevel = risk,
            interpretation = mort,
            nextAction = "Avoid nephrotoxins, NSAIDs, and excessive diuresis; screen for SBP & varices."
        )
    }

    // CHA2DS2-VASc Score (Atrial Fibrillation)
    fun cha2ds2Vasc(
        chf: Boolean, htn: Boolean, age75: Boolean, dm: Boolean,
        strokeTia: Boolean, vascular: Boolean, age65to74: Boolean, female: Boolean
    ): ScoreResult {
        var pts = 0
        if (chf) pts += 1
        if (htn) pts += 1
        if (age75) pts += 2 else if (age65to74) pts += 1
        if (dm) pts += 1
        if (strokeTia) pts += 2
        if (vascular) pts += 1
        if (female) pts += 1

        val effectiveMaleRisk = if (female) pts - 1 else pts
        val (risk, interp, action) = when {
            effectiveMaleRisk == 0 -> Triple("LOW", "Low thromboembolic risk", "Anticoagulation generally not required (no aspirin for AF stroke prevention).")
            effectiveMaleRisk == 1 -> Triple("MODERATE", "Intermediate stroke risk", "Consider oral anticoagulation (DOAC preferred over Warfarin) after checking HAS-BLED.")
            else -> Triple("HIGH", "High stroke risk — Anticoagulate", "Oral anticoagulation strongly recommended (Apixaban / Rivaroxaban / Dabigatran or Warfarin — check CrCl first).")
        }
        return ScoreResult("$pts / 9", risk, interp, action)
    }

    // HAS-BLED Score
    fun hasBled(
        htn: Boolean, abnormalRenal: Boolean, abnormalLiver: Boolean, stroke: Boolean,
        bleeding: Boolean, labileInr: Boolean, elderly65: Boolean, drugs: Boolean, alcohol: Boolean
    ): ScoreResult {
        val pts = listOf(htn, abnormalRenal, abnormalLiver, stroke, bleeding, labileInr, elderly65, drugs, alcohol).count { it }
        val (risk, interp, action) = when {
            pts <= 1 -> Triple("LOW", "Low bleeding risk (~1%/yr)", "Safe to initiate anticoagulation if indicated.")
            pts == 2 -> Triple("MODERATE", "Moderate bleeding risk (~1.9%/yr)", "Proceed with anticoagulation; optimize BP and review NSAIDs.")
            else -> Triple("HIGH", "High bleeding risk (≥3)", "Does NOT automatically contraindicate anticoagulation—fix modifiable risks (uncontrolled BP, NSAIDs, alcohol) and monitor closely.")
        }
        return ScoreResult("$pts / 9", risk, interp, action)
    }

    // CURB-65 (Community-Acquired Pneumonia)
    fun curb65(confusion: Boolean, ureaOver7MmolOrBunOver19: Boolean, rr30: Boolean, lowBp: Boolean, age65: Boolean): ScoreResult {
        val pts = listOf(confusion, ureaOver7MmolOrBunOver19, rr30, lowBp, age65).count { it }
        val (risk, interp, action) = when {
            pts <= 1 -> Triple("LOW", "Low mortality (<3%)", "OPD management: Amoxicillin-Clavulanate + Azithromycin (or Doxycycline) per ICMR CAP guidelines.")
            pts == 2 -> Triple("MODERATE", "Moderate mortality (~9%)", "Admit to medical ward: IV Ceftriaxone 1–2 g OD + Azithromycin 500 mg OD (or Doxycycline).")
            else -> Triple("HIGH", "Severe CAP (15–40% mortality)", "Urgent ICU admission: IV Beta-lactam (Ceftriaxone or Pip-Tazo if Pseudomonas risk) + IV Azithromycin; monitor SpO₂ & lactate.")
        }
        return ScoreResult("$pts / 5", risk, interp, action)
    }

    // Wells DVT
    fun wellsDvt(
        cancer: Boolean, paralysis: Boolean, bedridden3d: Boolean, tenderness: Boolean,
        entireLegSwollen: Boolean, calf3cm: Boolean, pittingEdema: Boolean,
        collateralVeins: Boolean, priorDvt: Boolean, altDiagLikely: Boolean
    ): ScoreResult {
        var pts = listOf(cancer, paralysis, bedridden3d, tenderness, entireLegSwollen, calf3cm, pittingEdema, collateralVeins, priorDvt).count { it }
        if (altDiagLikely) pts -= 2
        val (risk, interp, action) = if (pts >= 2) {
            Triple("HIGH", "DVT Likely (≥2)", "Perform compression venous Doppler ultrasound directly (do not rule out with D-dimer alone).")
        } else {
            Triple("LOW", "DVT Unlikely (<2)", "Check high-sensitivity D-dimer: if negative, DVT effectively excluded; if positive, proceed to Doppler ultrasound.")
        }
        return ScoreResult("$pts pts", risk, interp, action)
    }

    // Wells PE
    fun wellsPe(
        dvtSigns: Boolean, peMostLikely: Boolean, hrOver100: Boolean, immobOrSurg: Boolean,
        priorDvtPe: Boolean, hemoptysis: Boolean, malignancy: Boolean
    ): ScoreResult {
        var pts = 0.0
        if (dvtSigns) pts += 3.0
        if (peMostLikely) pts += 3.0
        if (hrOver100) pts += 1.5
        if (immobOrSurg) pts += 1.5
        if (priorDvtPe) pts += 1.5
        if (hemoptysis) pts += 1.0
        if (malignancy) pts += 1.0
        val (risk, interp, action) = if (pts > 4.0) {
            Triple("HIGH", "PE Likely (>4)", "Proceed directly to CT Pulmonary Angiography (CTPA); start empiric anticoagulation if no bleeding contraindication and CTPA delayed.")
        } else {
            Triple("LOW", "PE Unlikely (≤4)", "Check D-dimer (or PERC if very low risk). Negative D-dimer rules out PE.")
        }
        return ScoreResult("${fmt(pts, 1)} pts", risk, interp, action)
    }

    // HEART Score
    fun heartScore(historyPts: Int, ecgPts: Int, agePts: Int, riskFactorPts: Int, troponinPts: Int): ScoreResult {
        val total = historyPts + ecgPts + agePts + riskFactorPts + troponinPts
        val (risk, interp, action) = when {
            total <= 3 -> Triple("LOW", "Low risk (~1.7% 6-wk MACE)", "Consider early discharge with outpatient follow-up if serial troponins & ECG normal.")
            total <= 6 -> Triple("MODERATE", "Moderate risk (~12–17% MACE)", "Admit for observation, serial troponins, and non-invasive stress testing / cardiology review.")
            else -> Triple("HIGH", "High risk (~50–65% MACE)", "Immediate ACS protocol (Aspirin + P2Y12 + Heparin) and urgent cardiology / invasive angiography.")
        }
        return ScoreResult("$total / 10", risk, interp, action)
    }

    // Centor / McIsaac Score
    fun centorMcIsaac(
        exudate: Boolean, tenderNodes: Boolean, fever: Boolean, noCough: Boolean,
        ageGroup: Int // 0 = 3-14 (+1), 1 = 15-44 (0), 2 = >=45 (-1)
    ): ScoreResult {
        var pts = listOf(exudate, tenderNodes, fever, noCough).count { it }
        pts += when (ageGroup) {
            0 -> 1
            2 -> -1
            else -> 0
        }
        val (risk, interp, action) = when {
            pts <= 1 -> Triple("LOW", "Low risk (<10% GAS)", "No antibiotic or swab needed — symptomatic relief (Paracetamol + warm saline gargles).")
            pts <= 3 -> Triple("MODERATE", "Intermediate risk (15–35% GAS)", "Throat swab / RADT if available; consider delayed or clinical antibiotic if high rheumatic risk.")
            else -> Triple("HIGH", "High risk (>50% GAS)", "Treat empirically for Group A Strep: Amoxicillin 500 mg BD × 10d (or Benzathine Penicillin G IM; Azithromycin if penicillin-allergic).")
        }
        return ScoreResult("$pts pts", risk, interp, action)
    }

    // qSOFA + MAP
    fun qSofaAndMap(alteredMental: Boolean, rr22: Boolean, sbp: Double, dbp: Double): ScoreResult {
        val map = (sbp + 2.0 * dbp) / 3.0
        val pts = listOf(alteredMental, rr22, sbp <= 100.0).count { it }
        val (risk, interp, action) = if (pts >= 2 || map < 65.0) {
            Triple("HIGH", "qSOFA $pts/3 · MAP ${fmt(map, 0)} mmHg — High Sepsis Risk", "Hour-1 Sepsis Bundle: blood cultures, broad-spectrum IV antibiotics, 30 mL/kg crystalloid if hypotensive, Noradrenaline if MAP stays <65.")
        } else {
            Triple("LOW", "qSOFA $pts/3 · MAP ${fmt(map, 0)} mmHg", "Continue monitoring vitals and lactate if infection suspected.")
        }
        return ScoreResult("qSOFA $pts/3 | MAP ${fmt(map, 0)}", risk, interp, action)
    }

    // GCS
    fun gcs(eye: Int, verbal: Int, motor: Int): ScoreResult {
        val total = eye + verbal + motor
        val (risk, interp, action) = when {
            total <= 8 -> Triple("HIGH", "Severe Coma (GCS ≤8)", "Airway at risk — prepare for endotracheal intubation; check blood glucose immediately.")
            total <= 12 -> Triple("MODERATE", "Moderate Impairment (9–12)", "Close neuro-monitoring, head elevation 30°, urgent CT brain if trauma/stroke suspected.")
            else -> Triple("LOW", "Mild / Alert (13–15)", "Serial neuro checks; document E${eye}V${verbal}M${motor}.")
        }
        return ScoreResult("$total / 15 (E${eye}V${verbal}M${motor})", risk, interp, action)
    }

    // Corrected Calcium & Corrected Sodium
    fun correctedCalcium(measuredCa: Double, albumin: Double): ScoreResult {
        val corr = measuredCa + 0.8 * (4.0 - albumin)
        val risk = if (corr < 8.5 || corr > 10.5) "MODERATE" else "LOW"
        return ScoreResult("${fmt(corr, 2)} mg/dL", risk, "Normal: 8.5–10.5 mg/dL", "Check ionized calcium if acid-base disturbance present.")
    }

    fun correctedSodium(measuredNa: Double, glucoseMgDl: Double): ScoreResult {
        val factor = if (glucoseMgDl > 400.0) 2.4 else 1.6
        val corr = measuredNa + factor * ((glucoseMgDl - 100.0) / 100.0)
        return ScoreResult(
            "${fmt(corr, 1)} mEq/L",
            if (corr < 135 || corr > 145) "MODERATE" else "LOW",
            "Corrected for Glucose ${fmt(glucoseMgDl, 0)} mg/dL (factor $factor)",
            "Use corrected Na⁺ to guide DKA / HHS fluid choice (0.9% NS vs 0.45% NS)."
        )
    }

    // Anion Gap
    fun anionGap(na: Double, cl: Double, hco3: Double, albumin: Double = 4.0): ScoreResult {
        val ag = na - (cl + hco3)
        val corrAg = ag + 2.5 * (4.0 - albumin)
        val risk = if (corrAg > 12.0) "HIGH" else "LOW"
        return ScoreResult(
            "AG ${fmt(ag, 1)} (Alb-corr ${fmt(corrAg, 1)})",
            risk,
            if (corrAg > 12.0) "High Anion Gap Metabolic Acidosis (HAGMA)" else "Normal Anion Gap (8–12 mEq/L)",
            if (corrAg > 12.0) "Check GOLDMARK: Lactate, Ketones (DKA), Uremia, Salicylates, Methanol/Ethylene glycol." else "If acidemic, consider diarrhea or RTA (NAGMA)."
        )
    }

    // QTc (Bazett & Fridericia)
    fun qtc(qtMs: Double, hrBpm: Double): ScoreResult {
        val rrSec = 60.0 / max(20.0, hrBpm)
        val bazett = qtMs / sqrt(rrSec)
        val fridericia = qtMs / rrSec.pow(1.0 / 3.0)
        val (risk, interp, action) = when {
            bazett >= 500 -> Triple("HIGH", "Severely Prolonged QTc (≥500 ms)", "High Torsades risk! Stop QT-prolonging drugs (Azithromycin, Fluoroquinolones, Ondansetron, Haloperidol); correct K⁺ >4.0 & Mg²⁺ >2.0.")
            bazett >= 460 -> Triple("MODERATE", "Borderline / Prolonged QTc", "Avoid stacking multiple QT-prolonging medications; recheck electrolytes.")
            else -> Triple("LOW", "Normal QTc", "Fridericia (${fmt(fridericia, 0)} ms) is more accurate at HR >100 or <60 bpm.")
        }
        return ScoreResult("Bazett ${fmt(bazett, 0)} ms | Frid ${fmt(fridericia, 0)} ms", risk, interp, action)
    }

    // BMI & BSA (Mosteller)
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

    // Steroid Equivalence Converter (Relative anti-inflammatory potency)
    // Equivalent mg: Hydrocortisone 20 = Prednisolone 5 = Methylprednisolone 4 = Dexamethasone 0.75
    fun convertSteroid(fromIndex: Int, doseMg: Double): List<Pair<String, String>> {
        val factors = listOf(20.0, 5.0, 4.0, 0.75) // Hydrocort, Pred, Methylpred, Dexa
        val names = listOf("Hydrocortisone", "Prednisolone", "Methylprednisolone", "Dexamethasone")
        val baseUnits = doseMg / factors[fromIndex.coerceIn(0, 3)]
        return names.mapIndexed { idx, name ->
            name to "${fmt(baseUnits * factors[idx], 2)} mg"
        }
    }

    // Loop Diuretic Equivalence (PO Furosemide 40 = IV Furosemide 20 = PO/IV Torsemide 20 = Bumetanide 1)
    fun convertDiuretic(fromIndex: Int, doseMg: Double): List<Pair<String, String>> {
        val factors = listOf(40.0, 20.0, 20.0, 1.0)
        val names = listOf("Furosemide (Oral)", "Furosemide (IV)", "Torsemide (Oral/IV)", "Bumetanide (Oral/IV)")
        val baseUnits = doseMg / factors[fromIndex.coerceIn(0, 3)]
        return names.mapIndexed { idx, name ->
            name to "${fmt(baseUnits * factors[idx], 1)} mg"
        }
    }

    // Lab Unit Conversions
    fun hba1cToEagMgDl(hba1cPercent: Double): Double = 28.7 * hba1cPercent - 46.7
    fun ureaToBun(ureaMgDl: Double): Double = ureaMgDl / 2.1428
    fun bunToUrea(bunMgDl: Double): Double = bunMgDl * 2.1428
    fun crMgDlToUmol(crMgDl: Double): Double = crMgDl * 88.4
    fun crUmolToMgDl(crUmol: Double): Double = crUmol / 88.4
}

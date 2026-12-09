package com.medica360.app.ui.screens

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medica360.app.calc.ClinicalCalculators
import com.medica360.app.calc.ScoreResult
import com.medica360.app.data.PatientContext
import com.medica360.app.ui.components.CopyBedsideButton
import com.medica360.app.ui.components.SectionCard
import com.medica360.app.ui.components.StatusPill

private data class ScoreItem(val id: String, val name: String, val group: String, val subtitle: String)

private val ALL_SCORES = listOf(
    ScoreItem("ckdepi", "CKD-EPI (eGFR 2021)", "Renal", "Race-free eGFR + CKD staging + apply to drug dosing"),
    ScoreItem("cg", "Cockcroft-Gault (CrCl)", "Renal", "Gold-standard CrCl for renal drug adjustments"),
    ScoreItem("childpugh", "Child-Pugh Score", "Hepatic", "Cirrhosis Class A/B/C + apply to hepatic dosing"),
    ScoreItem("abg", "ABG 3-Step Quick Interpreter", "Emergency", "Primary disorder + Winter's Formula compensation"),
    ScoreItem("pedresus", "Pediatric Emergency Tape (Broselow)", "Pediatrics", "Weight → ETT size, depth, bolus, Adrenaline, Defib J"),
    ScoreItem("safelist", "Safest Drugs (CKD / Cirrhosis / Preg) + SADMANS", "Cheat-Card", "1-glance safe picks & Sick-Day Hold Rules"),
    ScoreItem("meldna", "MELD-Na Score", "Hepatic", "End-stage liver disease 90-day mortality"),
    ScoreItem("cha2ds2", "CHA₂DS₂-VASc Score", "Cardiology", "Atrial fibrillation stroke risk & anticoagulation"),
    ScoreItem("hasbled", "HAS-BLED Score", "Cardiology", "Major bleeding risk on anticoagulation"),
    ScoreItem("curb65", "CURB-65 Score", "Pulmonology", "CAP severity → OPD vs Ward vs ICU + ICMR regimen"),
    ScoreItem("gbs", "Glasgow-Blatchford (UGI Bleed)", "GI / ER", "Endoscopy urgency & admission risk"),
    ScoreItem("edd", "EDD & Gestational Age (OBG)", "OBG", "LMP → EDD, Gestational Age & Trimester Drug Rules"),
    ScoreItem("apgar", "APGAR Score (Newborn)", "OBG / Peds", "1-min & 5-min newborn resuscitation score"),
    ScoreItem("bishop", "Bishop Score (Induction)", "OBG", "Cervical favorability for labor induction"),
    ScoreItem("fwd", "Free Water Deficit (Hypernatremia)", "Electrolytes", "Safe 48–72h replacement volume"),
    ScoreItem("wellsdvt", "Wells' Criteria (DVT)", "Cardiology", "D-dimer vs Venous Doppler decision"),
    ScoreItem("wellspe", "Wells' Criteria (PE)", "Pulmonology", "CTPA vs D-dimer decision"),
    ScoreItem("heart", "HEART Score", "Cardiology", "Chest pain 6-week MACE risk"),
    ScoreItem("centor", "Centor / McIsaac Score", "OPD", "Group A Strep pharyngitis antibiotic guide"),
    ScoreItem("qsofa", "qSOFA & MAP", "Emergency", "Sepsis screen + Mean Arterial Pressure target"),
    ScoreItem("gcs", "Glasgow Coma Scale (GCS)", "Emergency", "Consciousness & intubation threshold (≤8)"),
    ScoreItem("corrcana", "Corrected Calcium & Sodium", "Electrolytes", "Hypoalbuminemia Ca²⁺ & DKA hyperglycemia Na⁺"),
    ScoreItem("ag", "Anion Gap (Albumin-Corrected)", "Electrolytes", "HAGMA vs NAGMA rapid check"),
    ScoreItem("qtc", "QTc Calculator (Bazett & Fridericia)", "Cardiology", "Torsades risk before Macrolide/Ondansetron"),
    ScoreItem("bmibsa", "BMI (Indian Cutoffs) & BSA", "General", "Asian-Indian BMI + Mosteller BSA"),
    ScoreItem("steroid", "Steroid & Loop Diuretic Converter", "Converters", "Hydrocortisone ↔ Pred ↔ Methylpred ↔ Dexa; Furosemide ↔ Torsemide"),
    ScoreItem("fluids_ecg", "Body Fluids (CSF · Light's · SAAG) & ECG Cheat-Card", "Cheat-Card", "CSF Meningitis · Pleural · Ascitic · Urine Casts · ECG Red Flags"),
    ScoreItem("iv_compat", "High-Alert IV Compatibility & Electrolyte Guide", "Cheat-Card", "Never-Mix IV Tubing + Safe K⁺/Mg²⁺/Ca²⁺/Na⁺/PO₄ Rates"),
    ScoreItem("ped_dehyd", "WHO Pediatric Dehydration (Plan B & Plan C)", "Pediatrics", "Weight → Exact 4h ORS & IV RL 30m/2.5h Volumes"),
    ScoreItem("osmgap", "Osmolar Gap (Toxic Alcohols)", "Emergency", "Methanol / Ethylene Glycol poisoning screen"),
    ScoreItem("fena", "FENa & FEurea (AKI Differentiator)", "Renal", "Pre-Renal vs. Intrinsic ATN"),
    ScoreItem("phenytoin", "Corrected Phenytoin Level", "Neurology", "Adjust total Phenytoin for low albumin & ESRD"),
    ScoreItem("bisap", "BISAP Score (Acute Pancreatitis)", "GI / ER", "Early mortality & ICU risk in pancreatitis"),
    ScoreItem("perc", "PERC Rule (PE Rule-Out)", "Pulmonology", "Exclude PE without D-dimer when low gestalt"),
    ScoreItem("labconv", "Lab Converters · Pediatric Vitals · Transfusion", "Converters", "HbA1c↔eAG, Urea↔BUN, Age Vitals, PRBC/Platelet Triggers")
)

@Composable
fun ScoresScreen(
    initialScoreQuery: String?,
    patient: PatientContext,
    isDark: Boolean,
    onApplyPatient: (PatientContext) -> Unit,
    onConsumeInitialQuery: () -> Unit
) {
    var activeScoreId by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }

    if (!initialScoreQuery.isNullOrBlank()) {
        val match = ALL_SCORES.find {
            it.name.contains(initialScoreQuery, ignoreCase = true) ||
                initialScoreQuery.contains(it.id, ignoreCase = true)
        }
        if (match != null) activeScoreId = match.id else search = initialScoreQuery
        onConsumeInitialQuery()
    }

    BackHandler(enabled = activeScoreId != null) {
        activeScoreId = null
    }
    val active = ALL_SCORES.find { it.id == activeScoreId }
    if (active != null) {
        ScoreCalculatorDetail(
            item = active,
            patient = patient,
            isDark = isDark,
            onBack = { activeScoreId = null },
            onApplyPatient = onApplyPatient
        )
        return
    }

    val q = search.trim().lowercase()
    val filtered = ALL_SCORES.filter {
        q.isBlank() || it.name.lowercase().contains(q) || it.group.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search ABG, CKD-EPI, CHA2DS2, EDD, APGAR, Broselow…", fontSize = 13.5.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            items(filtered, key = { it.id }) { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { activeScoreId = item.id },
                    shape = RoundedCornerShape(11.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(item.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(item.group, "INFO", isDark)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreResultCard(
    result: ScoreResult,
    isDark: Boolean,
    patient: PatientContext,
    onApplyPatient: (PatientContext) -> Unit
) {
    var applied by remember(result.scoreText) { mutableStateOf(false) }
    SectionCard(
        title = "RESULT & CLINICAL ACTION",
        trailing = { CopyBedsideButton("${result.scoreText} — ${result.interpretation}. ${result.nextAction}", "Copy") }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                result.scoreText,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            StatusPill(result.riskLevel, result.riskLevel, isDark)
        }
        Spacer(Modifier.height(6.dp))
        Text(result.interpretation, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
        Spacer(Modifier.height(4.dp))
        Text(result.nextAction, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (result.applyCrCl != null || result.applyChildPugh != null) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val updated = patient.copy(
                        crCl = result.applyCrCl ?: patient.crCl,
                        renalPresetLabel = if (result.applyCrCl != null) null else patient.renalPresetLabel,
                        childPugh = result.applyChildPugh ?: patient.childPugh,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    onApplyPatient(updated)
                    applied = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (applied) "Applied to Active Patient Strip ✓" else "Apply to Patient Strip (Auto-Adjust Drugs)")
            }
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun NumField(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label, fontSize = 12.5.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ScoreCalculatorDetail(
    item: ScoreItem,
    patient: PatientContext,
    isDark: Boolean,
    onBack: () -> Unit,
    onApplyPatient: (PatientContext) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column {
                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 17.5.sp)
                Text(item.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        when (item.id) {
            "fluids_ecg" -> {
                SectionCard("CSF INTERPRETATION (MENINGITIS)") {
                    Text("• Normal: Clear · WBC <5 · Protein 15–45 · Glucose >60% blood.", fontSize = 12.5.sp)
                    Text("• Bacterial: Turbid · PMN >1000 · Protein >100 · Glucose <40% blood · High Lactate.", fontSize = 12.5.sp)
                    Text("• TB Meningitis (India): Cobweb coagulum · Lymphocytes 50–500 · Very High Protein (>100–500) · Low Glucose (<40%) · High ADA (>10) · CBNAAT!", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("• Viral: Clear · Lymphocytes 10–300 · Normal/Mild Protein · NORMAL Glucose!", fontSize = 12.5.sp)
                }
                SectionCard("PLEURAL (LIGHT'S CRITERIA) & ASCITIC (SAAG)") {
                    Text("• Pleural Exudate (ANY 1 of 3): Fluid/Serum Protein >0.5  OR  Fluid/Serum LDH >0.6  OR  Fluid LDH >2/3 Serum ULN. (India: ADA >40 U/L + Lymphocytes = TB Pleuritis!)", fontSize = 12.5.sp)
                    Spacer(Modifier.height(5.dp))
                    Text("• Ascitic SAAG = Serum Albumin − Ascitic Albumin: ≥1.1 g/dL = Portal Hypertension (Cirrhosis, CHF); <1.1 = TB Peritonitis, Malignancy, Pancreatitis, Nephrotic.", fontSize = 12.5.sp)
                    Text("• SBP Diagnostic Cutoff: Ascitic PMN ≥250 cells/µL → IV Cefotaxime/Ceftriaxone + Albumin!", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                SectionCard("URINE MICROSCOPY CASTS") {
                    Text("• Muddy Brown Granular Casts → Acute Tubular Necrosis (ATN)", fontSize = 12.5.sp)
                    Text("• RBC Casts / Dysmorphic RBCs → Glomerulonephritis (PSGN / RPGN)", fontSize = 12.5.sp)
                    Text("• WBC Casts → Acute Pyelonephritis / Interstitial Nephritis", fontSize = 12.5.sp)
                }
                SectionCard("ECG RED-FLAG TERRITORIES & PATTERNS") {
                    Text("• Inferior STEMI: II, III, aVF (Check Right-Sided V4R for RV MI — NO NTG if RV MI!)", fontSize = 12.5.sp)
                    Text("• Anterior STEMI: V1–V4  |  Lateral: I, aVL, V5–V6  |  Posterior: ST depression V1–V3 + tall R", fontSize = 12.5.sp)
                    Text("• Hyperkalemia Progression: Tall Peaked T → Prolonged PR / Flat P → Wide QRS → Sine Wave → VF!", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("• Wellens (Deep biphasic/inverted T in V2–V3) = Critical Proximal LAD stenosis — NO stress test!", fontSize = 12.5.sp)
                    Text("• Mobitz I (Wenckebach — PR lengthens then drops) vs. Mobitz II / 3rd-Degree Complete HB → Pacing!", fontSize = 12.5.sp)
                }
            }

            "iv_compat" -> {
                SectionCard("NEVER-MIX IV TUBING (FATAL PRECIPITATION / INACTIVATION)") {
                    Text("• Phenytoin + D5W / Dextrose → Instant crystal precipitate (Use 0.9% NS ONLY!)", fontSize = 12.5.sp)
                    Text("• Ceftriaxone + IV Calcium / RL → Fatal neonatal lung/kidney precipitate!", fontSize = 12.5.sp)
                    Text("• Sodium Bicarbonate + Catecholamines (Dobutamine / Noradrenaline / Adrenaline) or Calcium → Inactivates pressor / precipitates!", fontSize = 12.5.sp)
                    Text("• Amiodarone + Normal Saline → Precipitates (Dilute in D5W ONLY!)", fontSize = 12.5.sp)
                    Text("• Furosemide + Dobutamine / Midazolam → Precipitates in line.", fontSize = 12.5.sp)
                }
                SectionCard("SAFE IV ELECTROLYTE REPLACEMENT RATES") {
                    Text("• Potassium (KCl): Max 10 mEq/hr Peripheral (≤40 mEq/L); Max 20 mEq/hr Central + ECG. NEVER bolus!", fontSize = 12.5.sp)
                    Text("• Magnesium (MgSO₄): 2 g in 100 mL NS over 30–60 min (5–15 min in Torsades/Asthma).", fontSize = 12.5.sp)
                    Text("• Calcium (10% Ca-Gluconate): 10 mL (1 g) IV slow over 5–10 min (ECG monitor; avoid in Digoxin toxicity!).", fontSize = 12.5.sp)
                    Text("• Sodium (3% Saline): Severe symptomatic hyponatremia → 100 mL over 10 min; MAX +8 mEq/L in 24 hrs!", fontSize = 12.5.sp)
                }
            }

            "ped_dehyd" -> {
                var wt by remember(patient.weightKg) { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "10") }
                var infant by remember { mutableStateOf(false) }
                SectionCard("CHILD INPUTS") {
                    NumField("Child Weight (kg)", wt) { wt = it }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !infant, onClick = { infant = false }, label = { Text("Child ≥1 year") })
                        FilterChip(selected = infant, onClick = { infant = true }, label = { Text("Infant <12 months") })
                    }
                }
                wt.toDoubleOrNull()?.takeIf { it > 0 }?.let { w ->
                    val (pb, pc) = ClinicalCalculators.pediatricDehydrationPlan(w, infant)
                    SectionCard("WHO REHYDRATION VOLUMES (${ClinicalCalculators.fmt(w, 1)} KG)") {
                        Text(pb, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text(pc, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Add Zinc × 14 days: ${if (infant) "10 mg OD (<6m) or 20 mg OD (≥6m)" else "20 mg OD"}.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            "osmgap" -> {
                var mosm by remember { mutableStateOf("320") }; var na by remember { mutableStateOf("140") }
                var glu by remember { mutableStateOf("100") }; var bun by remember { mutableStateOf("14") }
                SectionCard("OSMOLALITY INPUTS") {
                    NumField("Measured Serum Osmolality (mOsm/kg)", mosm) { mosm = it }; Spacer(Modifier.height(6.dp))
                    NumField("Serum Na⁺ (mEq/L)", na) { na = it }; Spacer(Modifier.height(6.dp))
                    NumField("Blood Glucose (mg/dL)", glu) { glu = it }; Spacer(Modifier.height(6.dp))
                    NumField("BUN (mg/dL — Urea ÷ 2.14)", bun) { bun = it }
                }
                val m = mosm.toDoubleOrNull(); val n = na.toDoubleOrNull(); val g = glu.toDoubleOrNull(); val b = bun.toDoubleOrNull()
                if (m != null && n != null && g != null && b != null) ScoreResultCard(ClinicalCalculators.osmolarGap(m, n, g, b), isDark, patient, onApplyPatient)
            }

            "fena" -> {
                var uNa by remember { mutableStateOf("18") }; var sNa by remember { mutableStateOf("138") }
                var uCr by remember { mutableStateOf("90") }; var sCr by remember { mutableStateOf("2.4") }
                var uUrea by remember { mutableStateOf("") }; var sUrea by remember { mutableStateOf("") }
                SectionCard("URINE & SERUM INPUTS") {
                    NumField("Urine Na⁺ (mEq/L)", uNa) { uNa = it }; Spacer(Modifier.height(6.dp))
                    NumField("Serum Na⁺ (mEq/L)", sNa) { sNa = it }; Spacer(Modifier.height(6.dp))
                    NumField("Urine Creatinine (mg/dL)", uCr) { uCr = it }; Spacer(Modifier.height(6.dp))
                    NumField("Serum Creatinine (mg/dL)", sCr) { sCr = it }; Spacer(Modifier.height(6.dp))
                    NumField("Optional Urine Urea (mg/dL — for FEurea)", uUrea) { uUrea = it }; Spacer(Modifier.height(6.dp))
                    NumField("Optional Serum Urea (mg/dL)", sUrea) { sUrea = it }
                }
                val un = uNa.toDoubleOrNull(); val sn = sNa.toDoubleOrNull(); val uc = uCr.toDoubleOrNull(); val sc = sCr.toDoubleOrNull()
                if (un != null && sn != null && uc != null && sc != null) {
                    ScoreResultCard(ClinicalCalculators.fenaAndFeurea(un, sn, uc, sc, uUrea.toDoubleOrNull() ?: 0.0, sUrea.toDoubleOrNull() ?: 0.0), isDark, patient, onApplyPatient)
                }
            }

            "phenytoin" -> {
                var lvl by remember { mutableStateOf("9.0") }; var alb by remember { mutableStateOf("2.2") }; var esrd by remember { mutableStateOf(false) }
                SectionCard("PHENYTOIN INPUTS") {
                    NumField("Measured Total Phenytoin (mcg/mL)", lvl) { lvl = it }; Spacer(Modifier.height(6.dp))
                    NumField("Serum Albumin (g/dL)", alb) { alb = it }
                    CheckRow("ESRD / CrCl <10 mL/min", esrd) { esrd = it }
                }
                lvl.toDoubleOrNull()?.let { l -> alb.toDoubleOrNull()?.let { a -> ScoreResultCard(ClinicalCalculators.correctedPhenytoin(l, a, esrd), isDark, patient, onApplyPatient) } }
            }

            "bisap" -> {
                var b by remember { mutableStateOf(false) }; var i by remember { mutableStateOf(false) }
                var s by remember { mutableStateOf(false) }; var a by remember { mutableStateOf(false) }; var p by remember { mutableStateOf(false) }
                SectionCard("BISAP CRITERIA (1 PT EACH)") {
                    CheckRow("B — BUN >25 mg/dL (Urea >53)", b) { b = it }
                    CheckRow("I — Impaired Mental Status (GCS <15)", i) { i = it }
                    CheckRow("S — SIRS ≥2 criteria", s) { s = it }
                    CheckRow("A — Age >60 years", a) { a = it }
                    CheckRow("P — Pleural Effusion on CXR/CT", p) { p = it }
                }
                ScoreResultCard(ClinicalCalculators.bisapScore(b, i, s, a, p), isDark, patient, onApplyPatient)
            }

            "perc" -> {
                var a by remember { mutableStateOf(false) }; var hr by remember { mutableStateOf(false) }
                var sp by remember { mutableStateOf(false) }; var leg by remember { mutableStateOf(false) }
                var hem by remember { mutableStateOf(false) }; var surg by remember { mutableStateOf(false) }
                var vte by remember { mutableStateOf(false) }; var est by remember { mutableStateOf(false) }
                SectionCard("PERC RULE (FOR LOW PRE-TEST PE RISK)") {
                    CheckRow("Age ≥50 years", a) { a = it }; CheckRow("HR ≥100 bpm", hr) { hr = it }
                    CheckRow("SpO₂ <95% on room air", sp) { sp = it }; CheckRow("Unilateral leg swelling", leg) { leg = it }
                    CheckRow("Hemoptysis", hem) { hem = it }; CheckRow("Recent surgery / trauma (<4 wks)", surg) { surg = it }
                    CheckRow("Prior DVT or PE", vte) { vte = it }; CheckRow("Estrogen / OCP use", est) { est = it }
                }
                ScoreResultCard(ClinicalCalculators.percRule(a, hr, sp, leg, hem, surg, vte, est), isDark, patient, onApplyPatient)
            }

            "abg" -> {
                var ph by remember { mutableStateOf("7.28") }
                var pco2 by remember { mutableStateOf("28") }
                var hco3 by remember { mutableStateOf("13") }
                SectionCard("ABG VALUES") {
                    NumField("Arterial pH (Normal 7.35–7.45)", ph) { ph = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("pCO₂ (mmHg — Normal 35–45)", pco2) { pco2 = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("HCO₃⁻ (mEq/L — Normal 22–26)", hco3) { hco3 = it }
                }
                val p = ph.toDoubleOrNull(); val c = pco2.toDoubleOrNull(); val h = hco3.toDoubleOrNull()
                if (p != null && c != null && h != null) {
                    ScoreResultCard(ClinicalCalculators.interpretAbg(p, c, h), isDark, patient, onApplyPatient)
                }
            }

            "pedresus" -> {
                var wt by remember(patient.weightKg) { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "15") }
                var age by remember { mutableStateOf("4") }
                SectionCard("CHILD PARAMETERS") {
                    NumField("Weight (kg)", wt) { wt = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Age (years — use 0.5 for 6 months)", age) { age = it }
                }
                val w = wt.toDoubleOrNull(); val a = age.toDoubleOrNull()
                if (w != null && a != null && w > 0) {
                    val tape = ClinicalCalculators.pediatricResusTape(w, a)
                    SectionCard("BROSELOW-STYLE EMERGENCY CARD (${ClinicalCalculators.fmt(w, 1)} KG)") {
                        listOf(
                            "ETT Size (Cuffed)" to tape.ettCuffed,
                            "ETT Size (Uncuffed)" to tape.ettUncuffed,
                            "ETT Insertion Depth" to tape.ettDepthCm,
                            "Fluid Bolus (Shock)" to tape.fluidBolusMl,
                            "Arrest Adrenaline IV" to tape.adrenalineIvMg,
                            "Anaphylaxis Adrenaline IM" to tape.adrenalineImAnaphylaxisMl,
                            "Defibrillation (1st Shock)" to tape.defibFirstJ,
                            "Defibrillation (2nd+ Shock)" to tape.defibSecondJ,
                            "Seizure Lorazepam IV" to tape.lorazepamSeizureMg
                        ).forEach { (k, v) ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                Text(v, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }
                    }
                }
            }

            "safelist" -> {
                SectionCard("SADMANS — SICK-DAY HOLD RULES (VOMITING / DEHYDRATION / AKI / SEPSIS)") {
                    Text("HOLD these chronic OPD drugs immediately until acute illness resolves:", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                    Spacer(Modifier.height(4.dp))
                    listOf(
                        "S — Sulfonylureas (Glimepiride)" to "Prolonged severe hypoglycemia if poor intake",
                        "A — ACE Inhibitors (Enalapril, Ramipril)" to "Worsens AKI & hyperkalemia",
                        "D — Diuretics (Furosemide, HCTZ, Spironolactone)" to "Worsens dehydration & AKI",
                        "M — Metformin" to "Lactic acidosis in AKI / sepsis",
                        "A — ARBs (Telmisartan, Losartan)" to "Worsens AKI & hyperkalemia",
                        "N — NSAIDs (Ibuprofen, Diclofenac)" to "Acute kidney injury & GI bleed",
                        "S — SGLT2 Inhibitors (Empa/Dapagliflozin)" to "Euglycemic DKA risk! (Also hold 3d pre-op)"
                    ).forEach { (k, v) ->
                        Text("• $k — $v", fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
                SectionCard("SAFEST DRUGS IN CKD (CrCl <30)") {
                    Text("• Analgesic: Paracetamol (q6–8h) — NO NSAIDs!", fontSize = 12.5.sp)
                    Text("• Antibiotics (Zero renal adjustment): Ceftriaxone, Azithromycin, Doxycycline, Clindamycin, Linezolid", fontSize = 12.5.sp)
                    Text("• Antihypertensive: Amlodipine, Labetalol, Metoprolol, Loop diuretics (higher dose)", fontSize = 12.5.sp)
                    Text("• Antidiabetic: Linagliptin (5 mg OD), Insulin (reduce dose 25–50%)", fontSize = 12.5.sp)
                    Text("• Anticoagulant: Unfractionated Heparin (UFH) or Apixaban (caution)", fontSize = 12.5.sp)
                }
                SectionCard("SAFEST DRUGS IN CIRRHOSIS (CHILD-PUGH C)") {
                    Text("• Analgesic: Paracetamol (strictly MAX 2 g/day) — NO NSAIDs!", fontSize = 12.5.sp)
                    Text("• Antibiotics: Ceftriaxone, Cefotaxime (SBP), Piperacillin-Tazobactam, Meropenem", fontSize = 12.5.sp)
                    Text("• Antiepileptic: Levetiracetam (zero hepatic metabolism!)", fontSize = 12.5.sp)
                    Text("• Sedative (if essential): Lorazepam (50% dose — no active metabolites)", fontSize = 12.5.sp)
                }
                SectionCard("SAFEST DRUGS IN PREGNANCY") {
                    Text("• Fever/Pain: Paracetamol — NO NSAIDs ≥20 wks!", fontSize = 12.5.sp)
                    Text("• Antibiotics: Amox-Clav, Cefuroxime, Ceftriaxone, Azithromycin, Fosfomycin (Nitrofurantoin 1st/2nd trim only)", fontSize = 12.5.sp)
                    Text("• Hypertension: Labetalol, Nifedipine SR, Methyldopa — NO ACEi/ARB!", fontSize = 12.5.sp)
                    Text("• Diabetes / Anticoagulant / Seizures: Insulin / Enoxaparin / Levetiracetam", fontSize = 12.5.sp)
                }
            }

            "edd" -> {
                var lmp by remember { mutableStateOf("2026-06-15") }
                SectionCard("LAST MENSTRUAL PERIOD (LMP)") {
                    OutlinedTextField(
                        value = lmp,
                        onValueChange = { lmp = it },
                        label = { Text("LMP Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ScoreResultCard(ClinicalCalculators.eddFromLmp(lmp), isDark, patient, onApplyPatient)
            }

            "apgar" -> {
                var a by remember { mutableIntStateOf(2) }; var p by remember { mutableIntStateOf(2) }
                var g by remember { mutableIntStateOf(2) }; var ac by remember { mutableIntStateOf(2) }
                var r by remember { mutableIntStateOf(2) }
                SectionCard("APGAR PARAMETERS (0–2 EACH)") {
                    ZeroTwoChoice("Appearance (Color)", listOf("Blue/Pale (0)", "Acrocyanosis (1)", "All Pink (2)"), a) { a = it }
                    ZeroTwoChoice("Pulse (Heart Rate)", listOf("Absent (0)", "<100 bpm (1)", "≥100 bpm (2)"), p) { p = it }
                    ZeroTwoChoice("Grimace (Reflex)", listOf("None (0)", "Grimace (1)", "Cry/Cough (2)"), g) { g = it }
                    ZeroTwoChoice("Activity (Tone)", listOf("Limp (0)", "Some flex (1)", "Active (2)"), ac) { ac = it }
                    ZeroTwoChoice("Respiration", listOf("Absent (0)", "Weak/Irreg (1)", "Strong Cry (2)"), r) { r = it }
                }
                ScoreResultCard(ClinicalCalculators.apgarScore(a, p, g, ac, r), isDark, patient, onApplyPatient)
            }

            "bishop" -> {
                var dil by remember { mutableIntStateOf(1) }; var eff by remember { mutableIntStateOf(1) }
                var sta by remember { mutableIntStateOf(1) }; var con by remember { mutableIntStateOf(1) }
                var pos by remember { mutableIntStateOf(1) }
                SectionCard("BISHOP SCORE") {
                    ZeroThreeChoice("Dilation (cm)", listOf("Closed(0)", "1–2(1)", "3–4(2)", "≥5(3)"), dil) { dil = it }
                    ZeroThreeChoice("Effacement (%)", listOf("0–30(0)", "40–50(1)", "60–70(2)", "≥80(3)"), eff) { eff = it }
                    ZeroThreeChoice("Station", listOf("-3(0)", "-2(1)", "-1/0(2)", "+1/+2(3)"), sta) { sta = it }
                    ZeroTwoChoice("Consistency", listOf("Firm (0)", "Medium (1)", "Soft (2)"), con) { con = it }
                    ZeroTwoChoice("Position", listOf("Posterior (0)", "Mid (1)", "Anterior (2)"), pos) { pos = it }
                }
                ScoreResultCard(ClinicalCalculators.bishopScore(dil, eff, sta, con, pos), isDark, patient, onApplyPatient)
            }

            "gbs" -> {
                var bun by remember { mutableIntStateOf(0) }; var hb by remember { mutableIntStateOf(0) }
                var sbp by remember { mutableIntStateOf(0) }; var hr by remember { mutableStateOf(false) }
                var mel by remember { mutableStateOf(true) }; var syn by remember { mutableStateOf(false) }
                var liv by remember { mutableStateOf(false) }; var hf by remember { mutableStateOf(false) }
                SectionCard("GLASGOW-BLATCHFORD (UGI BLEED)") {
                    ZeroThreeChoice("Blood Urea (mg/dL)", listOf("<39 (0)", "39–48 (2)", "48–60 (3)", ">60 (4–6)"), bun) { bun = it }
                    ZeroThreeChoice("Hemoglobin (g/dL)", listOf("≥12/13 (0)", "10–12 (1)", "<10 (6)", "<10 Sev(6)"), hb) { hb = it }
                    ZeroThreeChoice("Systolic BP", listOf("≥110 (0)", "100–109 (1)", "90–99 (2)", "<90 (3)"), sbp) { sbp = it }
                    CheckRow("Heart Rate ≥100 bpm (+1)", hr) { hr = it }
                    CheckRow("Melena (+1)", mel) { mel = it }
                    CheckRow("Syncope (+2)", syn) { syn = it }
                    CheckRow("Hepatic disease (+2)", liv) { liv = it }
                    CheckRow("Cardiac failure (+2)", hf) { hf = it }
                }
                val bunPts = listOf(0, 2, 3, 5)[bun]
                val hbPts = listOf(0, 1, 6, 6)[hb]
                ScoreResultCard(ClinicalCalculators.glasgowBlatchford(bunPts, hbPts, sbp, hr, mel, syn, liv, hf), isDark, patient, onApplyPatient)
            }

            "fwd" -> {
                var wt by remember(patient.weightKg) { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "65") }
                var na by remember { mutableStateOf("156") }
                var factorIdx by remember { mutableIntStateOf(0) }
                val factors = listOf(0.6 to "Adult Male (0.6)", 0.5 to "Female / Elderly Male (0.5)", 0.45 to "Elderly Female (0.45)")
                SectionCard("HYPERNATREMIA INPUTS") {
                    NumField("Weight (kg)", wt) { wt = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Measured Serum Na⁺ (mEq/L)", na) { na = it }
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        factors.forEachIndexed { idx, (_, lbl) ->
                            FilterChip(selected = factorIdx == idx, onClick = { factorIdx = idx }, label = { Text(lbl, fontSize = 12.sp) })
                        }
                    }
                }
                wt.toDoubleOrNull()?.let { w -> na.toDoubleOrNull()?.let { n ->
                    ScoreResultCard(ClinicalCalculators.freeWaterDeficit(w, n, factors[factorIdx].first), isDark, patient, onApplyPatient)
                } }
            }

            "ckdepi" -> {
                var age by remember { mutableStateOf("55") }; var cr by remember { mutableStateOf("1.3") }; var female by remember { mutableStateOf(false) }
                SectionCard("INPUTS") {
                    NumField("Age (years)", age) { age = it }; Spacer(Modifier.height(6.dp))
                    NumField("Serum Creatinine (mg/dL)", cr) { cr = it }; Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !female, onClick = { female = false }, label = { Text("Male") })
                        FilterChip(selected = female, onClick = { female = true }, label = { Text("Female") })
                    }
                }
                age.toDoubleOrNull()?.let { a -> cr.toDoubleOrNull()?.takeIf { it > 0 }?.let { c ->
                    ScoreResultCard(ClinicalCalculators.ckdEpi2021(a, c, female), isDark, patient, onApplyPatient)
                } }
            }

            "cg" -> {
                var age by remember { mutableStateOf("55") }
                var wt by remember { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "65") }
                var cr by remember { mutableStateOf("1.4") }; var female by remember { mutableStateOf(false) }
                SectionCard("INPUTS") {
                    NumField("Age (years)", age) { age = it }; Spacer(Modifier.height(6.dp))
                    NumField("Weight (kg)", wt) { wt = it }; Spacer(Modifier.height(6.dp))
                    NumField("Serum Creatinine (mg/dL)", cr) { cr = it }; Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !female, onClick = { female = false }, label = { Text("Male") })
                        FilterChip(selected = female, onClick = { female = true }, label = { Text("Female") })
                    }
                }
                val a = age.toDoubleOrNull(); val w = wt.toDoubleOrNull(); val c = cr.toDoubleOrNull()
                if (a != null && w != null && c != null && c > 0) {
                    ScoreResultCard(ClinicalCalculators.cockcroftGault(a, w, c, female), isDark, patient, onApplyPatient)
                }
            }

            "childpugh" -> {
                var bili by remember { mutableIntStateOf(1) }; var alb by remember { mutableIntStateOf(1) }
                var inr by remember { mutableIntStateOf(1) }; var asc by remember { mutableIntStateOf(1) }; var enc by remember { mutableIntStateOf(1) }
                SectionCard("SELECT PARAMETERS") {
                    TripleChoice("Total Bilirubin (mg/dL)", listOf("<2 (1pt)", "2–3 (2pt)", ">3 (3pt)"), bili) { bili = it }
                    TripleChoice("Serum Albumin (g/dL)", listOf(">3.5 (1pt)", "2.8–3.5 (2pt)", "<2.8 (3pt)"), alb) { alb = it }
                    TripleChoice("INR", listOf("<1.7 (1pt)", "1.7–2.2 (2pt)", ">2.2 (3pt)"), inr) { inr = it }
                    TripleChoice("Ascites", listOf("None (1pt)", "Mild (2pt)", "Mod-Sev (3pt)"), asc) { asc = it }
                    TripleChoice("Encephalopathy", listOf("None (1pt)", "Gr 1–2 (2pt)", "Gr 3–4 (3pt)"), enc) { enc = it }
                }
                ScoreResultCard(ClinicalCalculators.childPugh(bili, alb, inr, asc, enc), isDark, patient, onApplyPatient)
            }

            "meldna" -> {
                var bili by remember { mutableStateOf("2.5") }; var inr by remember { mutableStateOf("1.6") }
                var cr by remember { mutableStateOf("1.4") }; var na by remember { mutableStateOf("132") }; var dial by remember { mutableStateOf(false) }
                SectionCard("INPUTS") {
                    NumField("Total Bilirubin (mg/dL)", bili) { bili = it }; Spacer(Modifier.height(6.dp))
                    NumField("INR", inr) { inr = it }; Spacer(Modifier.height(6.dp))
                    NumField("Serum Creatinine (mg/dL)", cr) { cr = it }; Spacer(Modifier.height(6.dp))
                    NumField("Serum Sodium (mEq/L)", na) { na = it }
                    CheckRow("Dialysis ≥2× in past week", dial) { dial = it }
                }
                val b = bili.toDoubleOrNull(); val i = inr.toDoubleOrNull(); val c = cr.toDoubleOrNull(); val n = na.toDoubleOrNull()
                if (b != null && i != null && c != null && n != null) {
                    ScoreResultCard(ClinicalCalculators.meldNa(b, i, c, n, dial), isDark, patient, onApplyPatient)
                }
            }

            "cha2ds2" -> {
                var c by remember { mutableStateOf(false) }; var h by remember { mutableStateOf(true) }
                var a75 by remember { mutableStateOf(false) }; var d by remember { mutableStateOf(false) }
                var s by remember { mutableStateOf(false) }; var v by remember { mutableStateOf(false) }
                var a65 by remember { mutableStateOf(false) }; var f by remember { mutableStateOf(false) }
                SectionCard("RISK FACTORS") {
                    CheckRow("C — Congestive Heart Failure (+1)", c) { c = it }
                    CheckRow("H — Hypertension (+1)", h) { h = it }
                    CheckRow("A₂ — Age ≥75 years (+2)", a75) { a75 = it; if (it) a65 = false }
                    CheckRow("D — Diabetes Mellitus (+1)", d) { d = it }
                    CheckRow("S₂ — Prior Stroke / TIA / Thromboembolism (+2)", s) { s = it }
                    CheckRow("V — Vascular disease (MI, PAD) (+1)", v) { v = it }
                    CheckRow("A — Age 65–74 years (+1)", a65) { a65 = it; if (it) a75 = false }
                    CheckRow("Sc — Female Sex (+1)", f) { f = it }
                }
                ScoreResultCard(ClinicalCalculators.cha2ds2Vasc(c, h, a75, d, s, v, a65, f), isDark, patient, onApplyPatient)
            }

            "hasbled" -> {
                var h by remember { mutableStateOf(false) }; var r by remember { mutableStateOf(false) }
                var l by remember { mutableStateOf(false) }; var s by remember { mutableStateOf(false) }
                var b by remember { mutableStateOf(false) }; var li by remember { mutableStateOf(false) }
                var e by remember { mutableStateOf(false) }; var dr by remember { mutableStateOf(false) }; var al by remember { mutableStateOf(false) }
                SectionCard("BLEEDING RISK FACTORS") {
                    CheckRow("H — Uncontrolled HTN (SBP >160)", h) { h = it }
                    CheckRow("A — Abnormal Renal (Cr >2.26 / Dialysis)", r) { r = it }
                    CheckRow("A — Abnormal Liver (Cirrhosis / Bili >2×)", l) { l = it }
                    CheckRow("S — Prior Stroke", s) { s = it }
                    CheckRow("B — Prior Major Bleeding", b) { b = it }
                    CheckRow("L — Labile INR", li) { li = it }
                    CheckRow("E — Elderly (>65)", e) { e = it }
                    CheckRow("D — Drugs (Antiplatelets / NSAIDs)", dr) { dr = it }
                    CheckRow("D — Alcohol excess", al) { al = it }
                }
                ScoreResultCard(ClinicalCalculators.hasBled(h, r, l, s, b, li, e, dr, al), isDark, patient, onApplyPatient)
            }

            "curb65" -> {
                var c by remember { mutableStateOf(false) }; var u by remember { mutableStateOf(false) }
                var r by remember { mutableStateOf(false) }; var b by remember { mutableStateOf(false) }; var a by remember { mutableStateOf(false) }
                SectionCard("CRITERIA (1 PT EACH)") {
                    CheckRow("C — New Confusion", c) { c = it }
                    CheckRow("U — Urea >42 mg/dL (BUN >19 / >7 mmol/L)", u) { u = it }
                    CheckRow("R — Respiratory Rate ≥30/min", r) { r = it }
                    CheckRow("B — SBP <90 or DBP ≤60 mmHg", b) { b = it }
                    CheckRow("65 — Age ≥65 years", a) { a = it }
                }
                ScoreResultCard(ClinicalCalculators.curb65(c, u, r, b, a), isDark, patient, onApplyPatient)
            }

            "wellsdvt" -> {
                var c by remember { mutableStateOf(false) }; var p by remember { mutableStateOf(false) }
                var b by remember { mutableStateOf(false) }; var t by remember { mutableStateOf(false) }
                var e by remember { mutableStateOf(false) }; var cf by remember { mutableStateOf(false) }
                var pe by remember { mutableStateOf(false) }; var cv by remember { mutableStateOf(false) }
                var pr by remember { mutableStateOf(false) }; var alt by remember { mutableStateOf(false) }
                SectionCard("WELLS DVT CRITERIA") {
                    CheckRow("Active cancer (+1)", c) { c = it }; CheckRow("Paralysis / plaster (+1)", p) { p = it }
                    CheckRow("Bedridden >3d / surgery <12 wks (+1)", b) { b = it }; CheckRow("Deep venous tenderness (+1)", t) { t = it }
                    CheckRow("Entire leg swollen (+1)", e) { e = it }; CheckRow("Calf swelling >3 cm (+1)", cf) { cf = it }
                    CheckRow("Pitting edema (+1)", pe) { pe = it }; CheckRow("Collateral superficial veins (+1)", cv) { cv = it }
                    CheckRow("Prior DVT (+1)", pr) { pr = it }; CheckRow("Alternative diagnosis likely (-2)", alt) { alt = it }
                }
                ScoreResultCard(ClinicalCalculators.wellsDvt(c, p, b, t, e, cf, pe, cv, pr, alt), isDark, patient, onApplyPatient)
            }

            "wellspe" -> {
                var d by remember { mutableStateOf(false) }; var pe by remember { mutableStateOf(false) }
                var hr by remember { mutableStateOf(false) }; var im by remember { mutableStateOf(false) }
                var pr by remember { mutableStateOf(false) }; var hm by remember { mutableStateOf(false) }; var m by remember { mutableStateOf(false) }
                SectionCard("WELLS PE CRITERIA") {
                    CheckRow("Clinical signs of DVT (+3)", d) { d = it }; CheckRow("PE #1 diagnosis (+3)", pe) { pe = it }
                    CheckRow("Heart rate >100 (+1.5)", hr) { hr = it }; CheckRow("Immob ≥3d / surgery <4w (+1.5)", im) { im = it }
                    CheckRow("Prior DVT/PE (+1.5)", pr) { pr = it }; CheckRow("Hemoptysis (+1)", hm) { hm = it }
                    CheckRow("Malignancy (+1)", m) { m = it }
                }
                ScoreResultCard(ClinicalCalculators.wellsPe(d, pe, hr, im, pr, hm, m), isDark, patient, onApplyPatient)
            }

            "heart" -> {
                var h by remember { mutableIntStateOf(0) }; var e by remember { mutableIntStateOf(0) }
                var a by remember { mutableIntStateOf(1) }; var r by remember { mutableIntStateOf(1) }; var t by remember { mutableIntStateOf(0) }
                SectionCard("HEART COMPONENTS (0–2 EACH)") {
                    ZeroTwoChoice("History", listOf("Slightly (0)", "Moderately (1)", "Highly (2)"), h) { h = it }
                    ZeroTwoChoice("ECG", listOf("Normal (0)", "Non-spec (1)", "ST dev (2)"), e) { e = it }
                    ZeroTwoChoice("Age", listOf("<45 (0)", "45–64 (1)", "≥65 (2)"), a) { a = it }
                    ZeroTwoChoice("Risk Factors", listOf("None (0)", "1–2 (1)", "≥3 / CAD (2)"), r) { r = it }
                    ZeroTwoChoice("Initial Troponin", listOf("≤Normal (0)", "1–3× (1)", ">3× (2)"), t) { t = it }
                }
                ScoreResultCard(ClinicalCalculators.heartScore(h, e, a, r, t), isDark, patient, onApplyPatient)
            }

            "centor" -> {
                var ex by remember { mutableStateOf(false) }; var nd by remember { mutableStateOf(false) }
                var fv by remember { mutableStateOf(false) }; var nc by remember { mutableStateOf(false) }; var ag by remember { mutableIntStateOf(1) }
                SectionCard("CENTOR / McISAAC") {
                    CheckRow("Tonsillar exudates (+1)", ex) { ex = it }; CheckRow("Tender anterior cervical nodes (+1)", nd) { nd = it }
                    CheckRow("Fever >38°C (+1)", fv) { fv = it }; CheckRow("Absence of cough (+1)", nc) { nc = it }
                    ZeroTwoChoice("Age Group", listOf("3–14 (+1)", "15–44 (0)", "≥45 (-1)"), ag) { ag = it }
                }
                ScoreResultCard(ClinicalCalculators.centorMcIsaac(ex, nd, fv, nc, ag), isDark, patient, onApplyPatient)
            }

            "qsofa" -> {
                var am by remember { mutableStateOf(false) }; var rr by remember { mutableStateOf(false) }
                var sbp by remember { mutableStateOf("96") }; var dbp by remember { mutableStateOf("60") }
                SectionCard("VITAL SIGNS") {
                    CheckRow("Altered mental status (GCS <15)", am) { am = it }; CheckRow("Respiratory rate ≥22 / min", rr) { rr = it }
                    NumField("Systolic BP (mmHg)", sbp) { sbp = it }; Spacer(Modifier.height(6.dp)); NumField("Diastolic BP (mmHg)", dbp) { dbp = it }
                }
                sbp.toDoubleOrNull()?.let { s -> dbp.toDoubleOrNull()?.let { d ->
                    ScoreResultCard(ClinicalCalculators.qSofaAndMap(am, rr, s, d), isDark, patient, onApplyPatient)
                } }
            }

            "gcs" -> {
                var e by remember { mutableIntStateOf(4) }; var v by remember { mutableIntStateOf(5) }; var m by remember { mutableIntStateOf(6) }
                SectionCard("GCS COMPONENTS") {
                    Text("Eye (1–4): $e", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { (1..4).forEach { n -> FilterChip(selected = e == n, onClick = { e = n }, label = { Text("$n") }) } }
                    Text("Verbal (1–5): $v", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { (1..5).forEach { n -> FilterChip(selected = v == n, onClick = { v = n }, label = { Text("$n") }) } }
                    Text("Motor (1–6): $m", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { (1..6).forEach { n -> FilterChip(selected = m == n, onClick = { m = n }, label = { Text("$n") }) } }
                }
                ScoreResultCard(ClinicalCalculators.gcs(e, v, m), isDark, patient, onApplyPatient)
            }

            "corrcana" -> {
                var ca by remember { mutableStateOf("7.8") }; var alb by remember { mutableStateOf("2.5") }
                var na by remember { mutableStateOf("128") }; var glu by remember { mutableStateOf("460") }
                SectionCard("CORRECTED CALCIUM") {
                    NumField("Measured Ca²⁺ (mg/dL)", ca) { ca = it }; Spacer(Modifier.height(6.dp)); NumField("Serum Albumin (g/dL)", alb) { alb = it }
                }
                ca.toDoubleOrNull()?.let { c -> alb.toDoubleOrNull()?.let { a -> ScoreResultCard(ClinicalCalculators.correctedCalcium(c, a), isDark, patient, onApplyPatient) } }
                SectionCard("CORRECTED SODIUM (DKA)") {
                    NumField("Measured Na⁺ (mEq/L)", na) { na = it }; Spacer(Modifier.height(6.dp)); NumField("Blood Glucose (mg/dL)", glu) { glu = it }
                }
                na.toDoubleOrNull()?.let { n -> glu.toDoubleOrNull()?.let { g -> ScoreResultCard(ClinicalCalculators.correctedSodium(n, g), isDark, patient, onApplyPatient) } }
            }

            "ag" -> {
                var na by remember { mutableStateOf("138") }; var cl by remember { mutableStateOf("100") }
                var hco3 by remember { mutableStateOf("14") }; var alb by remember { mutableStateOf("3.5") }
                SectionCard("ELECTROLYTES") {
                    NumField("Na⁺ (mEq/L)", na) { na = it }; Spacer(Modifier.height(6.dp))
                    NumField("Cl⁻ (mEq/L)", cl) { cl = it }; Spacer(Modifier.height(6.dp))
                    NumField("HCO₃⁻ (mEq/L)", hco3) { hco3 = it }; Spacer(Modifier.height(6.dp))
                    NumField("Albumin (g/dL)", alb) { alb = it }
                }
                val n = na.toDoubleOrNull(); val c = cl.toDoubleOrNull(); val h = hco3.toDoubleOrNull(); val a = alb.toDoubleOrNull() ?: 4.0
                if (n != null && c != null && h != null) ScoreResultCard(ClinicalCalculators.anionGap(n, c, h, a), isDark, patient, onApplyPatient)
            }

            "qtc" -> {
                var qt by remember { mutableStateOf("420") }; var hr by remember { mutableStateOf("82") }
                SectionCard("ECG INPUTS") { NumField("Measured QT (ms)", qt) { qt = it }; Spacer(Modifier.height(6.dp)); NumField("Heart Rate (bpm)", hr) { hr = it } }
                qt.toDoubleOrNull()?.let { q -> hr.toDoubleOrNull()?.let { h -> ScoreResultCard(ClinicalCalculators.qtc(q, h), isDark, patient, onApplyPatient) } }
            }

            "bmibsa" -> {
                var wt by remember { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "68") }; var ht by remember { mutableStateOf("170") }
                SectionCard("ANTHROPOMETRY") { NumField("Weight (kg)", wt) { wt = it }; Spacer(Modifier.height(6.dp)); NumField("Height (cm)", ht) { ht = it } }
                wt.toDoubleOrNull()?.let { w -> ht.toDoubleOrNull()?.let { h -> ScoreResultCard(ClinicalCalculators.bmiAndBsa(w, h), isDark, patient, onApplyPatient) } }
            }

            "steroid" -> {
                var sIdx by remember { mutableIntStateOf(0) }; var sDose by remember { mutableStateOf("100") }
                var dIdx by remember { mutableIntStateOf(1) }; var dDose by remember { mutableStateOf("40") }
                SectionCard("STEROID EQUIVALENCE CONVERTER") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Hydrocort", "Pred", "Methylpred", "Dexa").forEachIndexed { idx, name ->
                            FilterChip(selected = sIdx == idx, onClick = { sIdx = idx }, label = { Text(name, fontSize = 11.sp) })
                        }
                    }
                    Spacer(Modifier.height(6.dp)); NumField("Dose (mg)", sDose) { sDose = it }; Spacer(Modifier.height(8.dp))
                    sDose.toDoubleOrNull()?.let { dose ->
                        ClinicalCalculators.convertSteroid(sIdx, dose).forEach { (name, eq) ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name, fontSize = 13.sp); Text(eq, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                SectionCard("LOOP DIURETIC CONVERTER") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PO Lasix", "IV Lasix", "Torsemide", "Bumetanide").forEachIndexed { idx, name ->
                            FilterChip(selected = dIdx == idx, onClick = { dIdx = idx }, label = { Text(name, fontSize = 11.sp) })
                        }
                    }
                    Spacer(Modifier.height(6.dp)); NumField("Dose (mg)", dDose) { dDose = it }; Spacer(Modifier.height(8.dp))
                    dDose.toDoubleOrNull()?.let { dose ->
                        ClinicalCalculators.convertDiuretic(dIdx, dose).forEach { (name, eq) ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name, fontSize = 13.sp); Text(eq, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            "labconv" -> {
                var hba1c by remember { mutableStateOf("7.5") }; var urea by remember { mutableStateOf("45") }; var cr by remember { mutableStateOf("1.2") }
                SectionCard("QUICK INDIAN LAB CONVERTERS") {
                    NumField("HbA1c (%) → Estimated Avg Glucose", hba1c) { hba1c = it }
                    hba1c.toDoubleOrNull()?.let { Text("eAG ≈ ${ClinicalCalculators.fmt(ClinicalCalculators.hba1cToEagMgDl(it), 0)} mg/dL", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                    Spacer(Modifier.height(8.dp)); NumField("Blood Urea (mg/dL) → BUN", urea) { urea = it }
                    urea.toDoubleOrNull()?.let { Text("BUN = ${ClinicalCalculators.fmt(ClinicalCalculators.ureaToBun(it), 1)} mg/dL", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                    Spacer(Modifier.height(8.dp)); NumField("Creatinine (mg/dL) → µmol/L", cr) { cr = it }
                    cr.toDoubleOrNull()?.let { Text("${ClinicalCalculators.fmt(ClinicalCalculators.crMgDlToUmol(it), 0)} µmol/L", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                }
                SectionCard("PEDIATRIC NORMAL VITALS BY AGE") {
                    listOf(
                        "Newborn (0–1 mo)" to "HR 110–160 · RR 30–60 · SBP 60–80",
                        "Infant (1–12 mo)" to "HR 100–150 · RR 30–50 · SBP 70–95",
                        "Toddler (1–3 yrs)" to "HR 90–140 · RR 24–40 · SBP 80–100",
                        "Preschool (3–6 yrs)" to "HR 80–120 · RR 22–34 · SBP 85–105",
                        "School (6–12 yrs)" to "HR 70–110 · RR 18–30 · SBP 90–115",
                        "Adolescent (>12 yrs)" to "HR 60–100 · RR 12–20 · SBP 100–120"
                    ).forEach { (age, v) ->
                        Text(age, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        Text(v, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
                SectionCard("BLOOD TRANSFUSION QUICK GUIDE") {
                    Text("• PRBC: Trigger Hb <7 g/dL (<8 in ACS/bleed). 1 unit raises Hb ~1 g/dL. Peds: 10–15 mL/kg over 3–4h.", fontSize = 12.5.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("• Platelets: Trigger <10,000/µL (prophylactic), <20,000 (fever/sepsis), <50,000 (active bleed/procedure). Dengue: ONLY if bleeding or <10,000.", fontSize = 12.5.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("• FFP: 10–15 mL/kg for active bleeding with INR >1.5–2.0.", fontSize = 12.5.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("• Reaction Action: 1) STOP immediately → 2) Fresh NS to keep vein open → 3) Check vitals, clerical match, send DAT & urine Hb.", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun TripleChoice(label: String, options: List<String>, selectedPts: Int, onSelect: (Int) -> Unit) {
    Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { idx, txt ->
            FilterChip(selected = selectedPts == idx + 1, onClick = { onSelect(idx + 1) }, label = { Text(txt, fontSize = 11.sp) })
        }
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun ZeroTwoChoice(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { idx, txt ->
            FilterChip(selected = selected == idx, onClick = { onSelect(idx) }, label = { Text(txt, fontSize = 11.sp) })
        }
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun ZeroThreeChoice(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { idx, txt ->
            FilterChip(selected = selected == idx, onClick = { onSelect(idx) }, label = { Text(txt, fontSize = 10.sp) })
        }
    }
    Spacer(Modifier.height(4.dp))
}

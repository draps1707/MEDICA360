package com.medica360.app.ui.screens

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
import com.medica360.app.ui.components.SectionCard
import com.medica360.app.ui.components.StatusPill

private data class ScoreItem(val id: String, val name: String, val group: String, val subtitle: String)

private val ALL_SCORES = listOf(
    ScoreItem("ckdepi", "CKD-EPI (eGFR 2021)", "Renal", "Race-free eGFR + CKD staging + apply to drug dosing"),
    ScoreItem("cg", "Cockcroft-Gault (CrCl)", "Renal", "Gold-standard CrCl for renal drug adjustments"),
    ScoreItem("childpugh", "Child-Pugh Score", "Hepatic", "Cirrhosis Class A/B/C + apply to hepatic dosing"),
    ScoreItem("meldna", "MELD-Na Score", "Hepatic", "End-stage liver disease 90-day mortality"),
    ScoreItem("cha2ds2", "CHA₂DS₂-VASc Score", "Cardiology", "Atrial fibrillation stroke risk & anticoagulation"),
    ScoreItem("hasbled", "HAS-BLED Score", "Cardiology", "Major bleeding risk on anticoagulation"),
    ScoreItem("curb65", "CURB-65 Score", "Pulmonology", "CAP severity → OPD vs Ward vs ICU + ICMR regimen"),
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
    ScoreItem("labconv", "Lab Unit Converter & Pediatric Vitals", "Converters", "HbA1c↔eAG, Urea↔BUN, Cr µmol↔mg/dL, Age Vitals, Blood Transfusion")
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

    // Auto-open if jumped from Search or Drug Card
    if (!initialScoreQuery.isNullOrBlank()) {
        val match = ALL_SCORES.find {
            it.name.contains(initialScoreQuery, ignoreCase = true) ||
                initialScoreQuery.contains(it.id, ignoreCase = true)
        }
        if (match != null) {
            activeScoreId = match.id
        } else {
            search = initialScoreQuery
        }
        onConsumeInitialQuery()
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
            placeholder = { Text("Search CKD-EPI, CHA2DS2-VASc, Child-Pugh, Steroid…", fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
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
    SectionCard(title = "RESULT & CLINICAL ACTION") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                result.scoreText,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = MaterialTheme.colorScheme.primary
            )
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
                        childPugh = result.applyChildPugh ?: patient.childPugh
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
                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(item.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        when (item.id) {
            "ckdepi" -> {
                var age by remember { mutableStateOf("55") }
                var cr by remember { mutableStateOf("1.3") }
                var female by remember { mutableStateOf(false) }
                SectionCard("INPUTS") {
                    NumField("Age (years)", age) { age = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Serum Creatinine (mg/dL)", cr) { cr = it }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !female, onClick = { female = false }, label = { Text("Male") })
                        FilterChip(selected = female, onClick = { female = true }, label = { Text("Female") })
                    }
                }
                val a = age.toDoubleOrNull(); val c = cr.toDoubleOrNull()
                if (a != null && c != null && c > 0) {
                    ScoreResultCard(ClinicalCalculators.ckdEpi2021(a, c, female), isDark, patient, onApplyPatient)
                }
            }

            "cg" -> {
                var age by remember { mutableStateOf("55") }
                var wt by remember { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "65") }
                var cr by remember { mutableStateOf("1.4") }
                var female by remember { mutableStateOf(false) }
                SectionCard("INPUTS") {
                    NumField("Age (years)", age) { age = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Weight (kg)", wt) { wt = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Serum Creatinine (mg/dL)", cr) { cr = it }
                    Spacer(Modifier.height(6.dp))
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
                var bili by remember { mutableIntStateOf(1) }
                var alb by remember { mutableIntStateOf(1) }
                var inr by remember { mutableIntStateOf(1) }
                var asc by remember { mutableIntStateOf(1) }
                var enc by remember { mutableIntStateOf(1) }
                SectionCard("SELECT PARAMETERS") {
                    TripleChoice("Total Bilirubin (mg/dL)", listOf("<2 (1pt)", "2–3 (2pt)", ">3 (3pt)"), bili) { bili = it }
                    TripleChoice("Serum Albumin (g/dL)", listOf(">3.5 (1pt)", "2.8–3.5 (2pt)", "<2.8 (3pt)"), alb) { alb = it }
                    TripleChoice("INR", listOf("<1.7 (1pt)", "1.7–2.2 (2pt)", ">2.2 (3pt)"), inr) { inr = it }
                    TripleChoice("Ascites", listOf("None (1pt)", "Mild/Controlled (2pt)", "Mod-Severe (3pt)"), asc) { asc = it }
                    TripleChoice("Encephalopathy", listOf("None (1pt)", "Grade 1–2 (2pt)", "Grade 3–4 (3pt)"), enc) { enc = it }
                }
                ScoreResultCard(ClinicalCalculators.childPugh(bili, alb, inr, asc, enc), isDark, patient, onApplyPatient)
            }

            "meldna" -> {
                var bili by remember { mutableStateOf("2.5") }
                var inr by remember { mutableStateOf("1.6") }
                var cr by remember { mutableStateOf("1.4") }
                var na by remember { mutableStateOf("132") }
                var dial by remember { mutableStateOf(false) }
                SectionCard("INPUTS") {
                    NumField("Total Bilirubin (mg/dL)", bili) { bili = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("INR", inr) { inr = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Serum Creatinine (mg/dL)", cr) { cr = it }
                    Spacer(Modifier.height(6.dp))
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
                    CheckRow("V — Vascular disease (MI, PAD, aortic plaque) (+1)", v) { v = it }
                    CheckRow("A — Age 65–74 years (+1)", a65) { a65 = it; if (it) a75 = false }
                    CheckRow("Sc — Female Sex (+1)", f) { f = it }
                }
                ScoreResultCard(ClinicalCalculators.cha2ds2Vasc(c, h, a75, d, s, v, a65, f), isDark, patient, onApplyPatient)
            }

            "hasbled" -> {
                var h by remember { mutableStateOf(false) }; var r by remember { mutableStateOf(false) }
                var l by remember { mutableStateOf(false) }; var s by remember { mutableStateOf(false) }
                var b by remember { mutableStateOf(false) }; var li by remember { mutableStateOf(false) }
                var e by remember { mutableStateOf(false) }; var dr by remember { mutableStateOf(false) }
                var al by remember { mutableStateOf(false) }
                SectionCard("BLEEDING RISK FACTORS") {
                    CheckRow("H — Uncontrolled HTN (SBP >160)", h) { h = it }
                    CheckRow("A — Abnormal Renal (Cr >2.26 / Dialysis)", r) { r = it }
                    CheckRow("A — Abnormal Liver (Cirrhosis / Bili >2×)", l) { l = it }
                    CheckRow("S — Prior Stroke", s) { s = it }
                    CheckRow("B — Prior Major Bleeding / Predisposition", b) { b = it }
                    CheckRow("L — Labile INR (<60% TTR)", li) { li = it }
                    CheckRow("E — Elderly (Age >65)", e) { e = it }
                    CheckRow("D — Drugs (Antiplatelets / NSAIDs)", dr) { dr = it }
                    CheckRow("D — Alcohol excess (≥8 drinks/wk)", al) { al = it }
                }
                ScoreResultCard(ClinicalCalculators.hasBled(h, r, l, s, b, li, e, dr, al), isDark, patient, onApplyPatient)
            }

            "curb65" -> {
                var c by remember { mutableStateOf(false) }; var u by remember { mutableStateOf(false) }
                var r by remember { mutableStateOf(false) }; var b by remember { mutableStateOf(false) }
                var a by remember { mutableStateOf(false) }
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
                    CheckRow("Active cancer (+1)", c) { c = it }
                    CheckRow("Paralysis / plaster immobilization (+1)", p) { p = it }
                    CheckRow("Bedridden >3d or major surgery <12 wks (+1)", b) { b = it }
                    CheckRow("Localized deep venous tenderness (+1)", t) { t = it }
                    CheckRow("Entire leg swollen (+1)", e) { e = it }
                    CheckRow("Calf swelling >3 cm vs other leg (+1)", cf) { cf = it }
                    CheckRow("Pitting edema (symptomatic leg) (+1)", pe) { pe = it }
                    CheckRow("Collateral superficial veins (+1)", cv) { cv = it }
                    CheckRow("Previously documented DVT (+1)", pr) { pr = it }
                    CheckRow("Alternative diagnosis at least as likely (-2)", alt) { alt = it }
                }
                ScoreResultCard(ClinicalCalculators.wellsDvt(c, p, b, t, e, cf, pe, cv, pr, alt), isDark, patient, onApplyPatient)
            }

            "wellspe" -> {
                var d by remember { mutableStateOf(false) }; var pe by remember { mutableStateOf(false) }
                var hr by remember { mutableStateOf(false) }; var im by remember { mutableStateOf(false) }
                var pr by remember { mutableStateOf(false) }; var hm by remember { mutableStateOf(false) }
                var m by remember { mutableStateOf(false) }
                SectionCard("WELLS PE CRITERIA") {
                    CheckRow("Clinical signs of DVT (+3)", d) { d = it }
                    CheckRow("PE is #1 diagnosis or equally likely (+3)", pe) { pe = it }
                    CheckRow("Heart rate >100 bpm (+1.5)", hr) { hr = it }
                    CheckRow("Immobilization ≥3d or surgery <4 wks (+1.5)", im) { im = it }
                    CheckRow("Previous DVT / PE (+1.5)", pr) { pr = it }
                    CheckRow("Hemoptysis (+1)", hm) { hm = it }
                    CheckRow("Malignancy (+1)", m) { m = it }
                }
                ScoreResultCard(ClinicalCalculators.wellsPe(d, pe, hr, im, pr, hm, m), isDark, patient, onApplyPatient)
            }

            "heart" -> {
                var h by remember { mutableIntStateOf(0) }; var e by remember { mutableIntStateOf(0) }
                var a by remember { mutableIntStateOf(1) }; var r by remember { mutableIntStateOf(1) }
                var t by remember { mutableIntStateOf(0) }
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
                var fv by remember { mutableStateOf(false) }; var nc by remember { mutableStateOf(false) }
                var ag by remember { mutableIntStateOf(1) }
                SectionCard("CENTOR / McISAAC") {
                    CheckRow("Tonsillar exudates / swelling (+1)", ex) { ex = it }
                    CheckRow("Tender anterior cervical nodes (+1)", nd) { nd = it }
                    CheckRow("Fever >38°C (+1)", fv) { fv = it }
                    CheckRow("Absence of cough (+1)", nc) { nc = it }
                    ZeroTwoChoice("Age Group", listOf("3–14 (+1)", "15–44 (0)", "≥45 (-1)"), ag) { ag = it }
                }
                ScoreResultCard(ClinicalCalculators.centorMcIsaac(ex, nd, fv, nc, ag), isDark, patient, onApplyPatient)
            }

            "qsofa" -> {
                var am by remember { mutableStateOf(false) }; var rr by remember { mutableStateOf(false) }
                var sbp by remember { mutableStateOf("96") }; var dbp by remember { mutableStateOf("60") }
                SectionCard("VITAL SIGNS") {
                    CheckRow("Altered mental status (GCS <15)", am) { am = it }
                    CheckRow("Respiratory rate ≥22 / min", rr) { rr = it }
                    NumField("Systolic BP (mmHg)", sbp) { sbp = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Diastolic BP (mmHg)", dbp) { dbp = it }
                }
                val s = sbp.toDoubleOrNull(); val d = dbp.toDoubleOrNull()
                if (s != null && d != null) {
                    ScoreResultCard(ClinicalCalculators.qSofaAndMap(am, rr, s, d), isDark, patient, onApplyPatient)
                }
            }

            "gcs" -> {
                var e by remember { mutableIntStateOf(4) }; var v by remember { mutableIntStateOf(5) }; var m by remember { mutableIntStateOf(6) }
                SectionCard("GCS COMPONENTS") {
                    Text("Eye (1–4): $e", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..4).forEach { n -> FilterChip(selected = e == n, onClick = { e = n }, label = { Text("$n") }) }
                    }
                    Text("Verbal (1–5): $v", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { n -> FilterChip(selected = v == n, onClick = { v = n }, label = { Text("$n") }) }
                    }
                    Text("Motor (1–6): $m", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..6).forEach { n -> FilterChip(selected = m == n, onClick = { m = n }, label = { Text("$n") }) }
                    }
                }
                ScoreResultCard(ClinicalCalculators.gcs(e, v, m), isDark, patient, onApplyPatient)
            }

            "corrcana" -> {
                var ca by remember { mutableStateOf("7.8") }; var alb by remember { mutableStateOf("2.5") }
                var na by remember { mutableStateOf("128") }; var glu by remember { mutableStateOf("460") }
                SectionCard("CORRECTED CALCIUM") {
                    NumField("Measured Ca²⁺ (mg/dL)", ca) { ca = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Serum Albumin (g/dL)", alb) { alb = it }
                }
                ca.toDoubleOrNull()?.let { c -> alb.toDoubleOrNull()?.let { a ->
                    ScoreResultCard(ClinicalCalculators.correctedCalcium(c, a), isDark, patient, onApplyPatient)
                } }
                SectionCard("CORRECTED SODIUM (HYPERGLYCEMIA / DKA)") {
                    NumField("Measured Na⁺ (mEq/L)", na) { na = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Blood Glucose (mg/dL)", glu) { glu = it }
                }
                na.toDoubleOrNull()?.let { n -> glu.toDoubleOrNull()?.let { g ->
                    ScoreResultCard(ClinicalCalculators.correctedSodium(n, g), isDark, patient, onApplyPatient)
                } }
            }

            "ag" -> {
                var na by remember { mutableStateOf("138") }; var cl by remember { mutableStateOf("100") }
                var hco3 by remember { mutableStateOf("14") }; var alb by remember { mutableStateOf("3.5") }
                SectionCard("ELECTROLYTES") {
                    NumField("Na⁺ (mEq/L)", na) { na = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Cl⁻ (mEq/L)", cl) { cl = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("HCO₃⁻ (mEq/L)", hco3) { hco3 = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Albumin (g/dL)", alb) { alb = it }
                }
                val n = na.toDoubleOrNull(); val c = cl.toDoubleOrNull(); val h = hco3.toDoubleOrNull(); val a = alb.toDoubleOrNull() ?: 4.0
                if (n != null && c != null && h != null) {
                    ScoreResultCard(ClinicalCalculators.anionGap(n, c, h, a), isDark, patient, onApplyPatient)
                }
            }

            "qtc" -> {
                var qt by remember { mutableStateOf("420") }; var hr by remember { mutableStateOf("82") }
                SectionCard("ECG INPUTS") {
                    NumField("Measured QT interval (ms)", qt) { qt = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Heart Rate (bpm)", hr) { hr = it }
                }
                qt.toDoubleOrNull()?.let { q -> hr.toDoubleOrNull()?.let { h ->
                    ScoreResultCard(ClinicalCalculators.qtc(q, h), isDark, patient, onApplyPatient)
                } }
            }

            "bmibsa" -> {
                var wt by remember { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "68") }
                var ht by remember { mutableStateOf("170") }
                SectionCard("ANTHROPOMETRY") {
                    NumField("Weight (kg)", wt) { wt = it }
                    Spacer(Modifier.height(6.dp))
                    NumField("Height (cm)", ht) { ht = it }
                }
                wt.toDoubleOrNull()?.let { w -> ht.toDoubleOrNull()?.let { h ->
                    ScoreResultCard(ClinicalCalculators.bmiAndBsa(w, h), isDark, patient, onApplyPatient)
                } }
            }

            "steroid" -> {
                var sIdx by remember { mutableIntStateOf(0) }
                var sDose by remember { mutableStateOf("100") }
                var dIdx by remember { mutableIntStateOf(1) }
                var dDose by remember { mutableStateOf("40") }
                SectionCard("STEROID EQUIVALENCE CONVERTER") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Hydrocort", "Pred", "Methylpred", "Dexa").forEachIndexed { idx, name ->
                            FilterChip(selected = sIdx == idx, onClick = { sIdx = idx }, label = { Text(name, fontSize = 11.sp) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    NumField("Dose (mg)", sDose) { sDose = it }
                    Spacer(Modifier.height(8.dp))
                    sDose.toDoubleOrNull()?.let { dose ->
                        ClinicalCalculators.convertSteroid(sIdx, dose).forEach { (name, eq) ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name, fontSize = 13.sp)
                                Text(eq, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
                    Spacer(Modifier.height(6.dp))
                    NumField("Dose (mg)", dDose) { dDose = it }
                    Spacer(Modifier.height(8.dp))
                    dDose.toDoubleOrNull()?.let { dose ->
                        ClinicalCalculators.convertDiuretic(dIdx, dose).forEach { (name, eq) ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name, fontSize = 13.sp)
                                Text(eq, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            "labconv" -> {
                var hba1c by remember { mutableStateOf("7.5") }
                var urea by remember { mutableStateOf("45") }
                var cr by remember { mutableStateOf("1.2") }
                SectionCard("QUICK INDIAN LAB CONVERTERS") {
                    NumField("HbA1c (%) → Estimated Avg Glucose", hba1c) { hba1c = it }
                    hba1c.toDoubleOrNull()?.let {
                        Text("eAG ≈ ${ClinicalCalculators.fmt(ClinicalCalculators.hba1cToEagMgDl(it), 0)} mg/dL", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    NumField("Blood Urea (mg/dL) → BUN", urea) { urea = it }
                    urea.toDoubleOrNull()?.let {
                        Text("BUN = ${ClinicalCalculators.fmt(ClinicalCalculators.ureaToBun(it), 1)} mg/dL", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    NumField("Creatinine (mg/dL) → µmol/L", cr) { cr = it }
                    cr.toDoubleOrNull()?.let {
                        Text("${ClinicalCalculators.fmt(ClinicalCalculators.crMgDlToUmol(it), 0)} µmol/L", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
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
                    Text("• FFP: 10–15 mL/kg for active bleeding with INR >1.5–2.0 (never solely to 'fix' mild INR without bleed).", fontSize = 12.5.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("• Reaction Action: 1) STOP transfusion immediately → 2) Keep vein open with fresh NS → 3) Check vitals, clerical match, send DAT & urine Hb.", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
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

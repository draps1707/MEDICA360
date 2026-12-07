package com.medica360.app.ui.screens

import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.launch
import com.medica360.app.net.RxClassPeers
import com.medica360.app.net.EvidencePaper
import com.medica360.app.net.ClinicalKnowledgeClient
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AssistChip
import android.net.Uri
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medica360.app.calc.ClinicalCalculators
import com.medica360.app.data.Drug
import com.medica360.app.data.PatientContext
import com.medica360.app.ui.components.CopyBedsideButton
import com.medica360.app.ui.components.PatientContextStrip
import com.medica360.app.ui.components.SectionCard
import com.medica360.app.ui.components.StatusPill
import com.medica360.app.ui.components.TrustHeaderBadge
import com.medica360.app.ui.theme.CautionAmber
import com.medica360.app.ui.theme.CautionAmberBgDark
import com.medica360.app.ui.theme.CautionAmberBgLight
import com.medica360.app.ui.theme.DangerRed
import com.medica360.app.ui.theme.DangerRedBgDark
import com.medica360.app.ui.theme.DangerRedBgLight
import com.medica360.app.ui.theme.SafeGreen
import com.medica360.app.ui.theme.SafeGreenBgDark
import com.medica360.app.ui.theme.SafeGreenBgLight

private fun renalPlainLabel(band: String): String = when {
    band.contains(">50") -> "Normal / Mild"
    band.contains("30") && band.contains("50") -> "Mod CKD (3b)"
    band.contains("10") && band.contains("30") -> "Severe CKD (4)"
    band.contains("<10") || band.contains("HD") -> "Dialysis / ESRD"
    else -> ""
}

private fun hepaticPlainLabel(cp: String): String = when (cp.uppercase()) {
    "A" -> "Compensated"
    "B" -> "Ascites / Jaundice"
    "C" -> "Decomp / Enceph"
    else -> ""
}

@Composable
fun DrugDetailScreen(
    drug: Drug,
    allDrugs: List<Drug>,
    patient: PatientContext,
    isFavorite: Boolean,
    personalNote: String,
    isDark: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onUpdatePatient: (PatientContext) -> Unit,
    onOpenDrugById: (String) -> Unit,
    onJumpToScore: (String) -> Unit,
    onSaveNote: (String) -> Unit,
    onApproveOnlineDrug: () -> Unit,
    onDeleteOnlineDrug: () -> Unit
) {
    val scroll = rememberScrollState()
    var noteDraft by remember(drug.id, personalNote) { mutableStateOf(personalNote) }
    var noteSavedFeedback by remember { mutableStateOf(false) }

    // Compute overall Renal & Hepatic traffic-light summary even when Patient Strip is empty
    val renalOverall = when {
        drug.renalBands.any { it.status == "AVOID" } -> "AVOID"
        drug.renalBands.any { it.status == "CAUTION" } -> "CHECK"
        else -> "SAFE"
    }
    val hepaticOverall = when {
        drug.hepaticBands.any { it.status == "AVOID" } -> "AVOID"
        drug.hepaticBands.any { it.status == "CAUTION" } -> "CHECK"
        else -> "SAFE"
    }

    // Build Top-of-Screen Auto-Alert for Active Patient Presets (Pregnant / Lactating / Elderly / Renal / Liver)
    val activePatientAlerts = buildList {
        if (patient.isPregnant && drug.pregnancyStatus != "SAFE") {
            add("PREGNANCY ${drug.pregnancyStatus}: ${drug.pregnancyNote.ifBlank { "Check safer alternative." }}")
        }
        if (patient.isBreastfeeding && drug.lactationStatus != "SAFE") {
            add("BREASTFEEDING ${drug.lactationStatus}: ${drug.lactationNote.ifBlank { "Use with caution." }}")
        }
        if (patient.isElderly && drug.geriatricNote.isNotBlank()) {
            add("ELDERLY (≥65y): ${drug.geriatricNote}")
        }
        patient.crCl?.let { cr ->
            val matched = drug.renalBands.find { cr >= it.minCrCl && cr < it.maxCrCl }
            if (matched != null && matched.status != "SAFE") {
                add("KIDNEY (${matched.band} — ${matched.status}): ${matched.guidance}")
            }
        }
        patient.childPugh?.let { cp ->
            val matched = drug.hepaticBands.find { it.childPugh.equals(cp, ignoreCase = true) }
            if (matched != null && matched.status != "SAFE") {
                add("LIVER (Class $cp — ${matched.status}): ${matched.guidance}")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Navigation Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(drug.name, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Text(drug.drugClass, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorite",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Instant 4-Pill Traffic-Light Summary Strip (Always Visible Even Without Patient Strip!)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill("Renal: ${if (renalOverall == "SAFE") "Safe" else if (renalOverall == "AVOID") "Check/Avoid" else "Adjust"}", renalOverall, isDark)
            StatusPill("Liver: ${if (hepaticOverall == "SAFE") "Safe" else if (hepaticOverall == "AVOID") "Check/Avoid" else "Adjust"}", hepaticOverall, isDark)
            StatusPill("Preg: ${drug.pregnancyStatus.lowercase().replaceFirstChar { it.uppercase() }}", drug.pregnancyStatus, isDark)
            StatusPill("Lact: ${drug.lactationStatus.lowercase().replaceFirstChar { it.uppercase() }}", drug.lactationStatus, isDark)
            if (drug.awareCategory.isNotBlank()) {
                val awareStatus = when (drug.awareCategory) { "Access" -> "SAFE"; "Watch" -> "CAUTION"; else -> "AVOID" }
                StatusPill("WHO ${drug.awareCategory}", awareStatus, isDark)
            }
        }

        TrustHeaderBadge(isVerified = drug.isVerified, source = drug.source, isDark = isDark)

        if (drug.isOnlineFetched) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (!drug.isVerified) {
                    OutlinedButton(onClick = onApproveOnlineDrug, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Approve & Lock", fontSize = 11.5.sp)
                    }
                }
                OutlinedButton(onClick = onDeleteOnlineDrug, modifier = Modifier.weight(if (!drug.isVerified) 0.7f else 1f)) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = DangerRed)
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", fontSize = 11.5.sp, color = DangerRed)
                }
            }
        }

        PatientContextStrip(patient = patient, onUpdate = onUpdatePatient)

        // ==================== TOP-OF-SCREEN ACTIVE PATIENT AUTO-ALERT ====================
        if (activePatientAlerts.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(11.dp),
                color = if (isDark) DangerRedBgDark else DangerRedBgLight,
                border = BorderStroke(1.5.dp, DangerRed)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "ACTIVE PATIENT SAFETY ALERT",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.5.sp,
                        color = if (isDark) Color(0xFFF87171) else DangerRed
                    )
                    activePatientAlerts.forEach { alert ->
                        Text("• $alert", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    val firstSwap = drug.safeSwaps.firstOrNull { it.targetDrugId.isNotBlank() }
                    if (firstSwap != null) {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { onOpenDrugById(firstSwap.targetDrugId) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Switch to Safe Swap: ${firstSwap.insteadGive}", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // #1 MOST COMMON INDICATION
        if (drug.mostCommonIndication.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(11.dp)) {
                    Text("MOST COMMON INDICATION", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(2.dp))
                    Text(drug.mostCommonIndication, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // MOST COMMON MISS
        if (drug.mostCommonMiss.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (isDark) CautionAmberBgDark else CautionAmberBgLight,
                border = BorderStroke(1.dp, CautionAmber.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(11.dp)) {
                    Text("MOST COMMON MISS", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (isDark) Color(0xFFFBBF24) else CautionAmber)
                    Spacer(Modifier.height(2.dp))
                    Text(drug.mostCommonMiss, fontSize = 12.5.sp)
                }
            }
        }

        // SHOULD NOT BE PRESCRIBED WHEN
        if (drug.shouldNotPrescribeWhen.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (isDark) DangerRedBgDark else DangerRedBgLight,
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("SHOULD NOT BE PRESCRIBED WHEN", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (isDark) Color(0xFFF87171) else DangerRed)
                    drug.shouldNotPrescribeWhen.forEach { c ->
                        Text("• $c", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Indian Brands & Strengths
        if (drug.indianBrands.isNotEmpty() || drug.indianStrengths.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (drug.indianBrands.isNotEmpty()) Text("Indian Brands: ${drug.indianBrands.joinToString(", ")}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    if (drug.indianStrengths.isNotEmpty()) Text("Strengths: ${drug.indianStrengths.joinToString(" · ")}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // ==================== INFUSION CALCULATOR + 1-TAP COPY ====================
        drug.infusion?.let { inf ->
            var selectedDilutionIdx by remember(drug.id) { mutableIntStateOf(0) }
            var weightInput by remember(patient.weightKg) { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "60") }
            var targetDose by remember(drug.id) { mutableDoubleStateOf(inf.defaultDose) }

            val activeDilution = inf.dilutions.getOrElse(selectedDilutionIdx) { inf.dilutions.first() }
            val wKg = weightInput.toDoubleOrNull() ?: 60.0
            val rate = ClinicalCalculators.calculateInfusionRate(inf, activeDilution, wKg, targetDose)
            val copyLine = "${drug.name}: ${activeDilution.label} @ ${ClinicalCalculators.fmt(rate.mlPerHour, 1)} mL/hr (${ClinicalCalculators.fmt(rate.microDropsPerMin, 1)} microdrops/min = ${rate.doseSummary})"

            SectionCard(
                title = "IV INFUSION & MICRODROPS",
                trailing = { CopyBedsideButton(copyLine, "Copy Rate") }
            ) {
                Text("When to Give", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(inf.whenToGive, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Text("Where & Line", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(inf.whereToGive, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Text("Ampoule", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(inf.ampouleInfo, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(Modifier.height(10.dp))
                Text("Select Dilution", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    inf.dilutions.forEachIndexed { idx, dil ->
                        FilterChip(
                            selected = selectedDilutionIdx == idx,
                            onClick = { selectedDilutionIdx = idx },
                            label = { Text(dil.label, fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                if (inf.doseUnit.contains("/kg")) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = { Text("Patient Weight (kg)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Target Dose", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("${ClinicalCalculators.fmt(targetDose, 2)} ${inf.doseUnit}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = targetDose.toFloat().coerceIn(inf.doseMin.toFloat(), inf.doseMax.toFloat()),
                    onValueChange = { targetDose = it.toDouble() },
                    valueRange = inf.doseMin.toFloat()..inf.doseMax.toFloat()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Min ${ClinicalCalculators.fmt(inf.doseMin, 2)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Max ${ClinicalCalculators.fmt(inf.doseMax, 2)}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(Modifier.height(10.dp))
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Infusion / Syringe Pump", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("${ClinicalCalculators.fmt(rate.mlPerHour, 1)} mL / hr", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Microdrip (60 gtt/mL)", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("${ClinicalCalculators.fmt(rate.microDropsPerMin, 1)} microdrops / min", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Macrodrip (15 / 20 gtt/mL)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${ClinicalCalculators.fmt(rate.macro15DropsPerMin, 1)}  /  ${ClinicalCalculators.fmt(rate.macro20DropsPerMin, 1)} drops/min", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }

                if (inf.monitoring.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Monitoring & Safety", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = DangerRed)
                    inf.monitoring.forEach { m -> Text("• $m", fontSize = 12.5.sp, modifier = Modifier.padding(top = 3.dp)) }
                }
            }
        }

        // INDICATIONS & ADULT DOSE
        if (drug.indications.isNotEmpty()) {
            val adultCopyLine = drug.indications.firstOrNull()?.let { "${drug.name}: ${it.adultDose} (${it.indication})" } ?: drug.name
            SectionCard(
                title = "INDICATIONS & ADULT DOSE",
                trailing = { CopyBedsideButton(adultCopyLine, "Copy Dose") }
            ) {
                drug.indications.forEachIndexed { idx, ind ->
                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 7.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    Text(ind.indication, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(ind.adultDose, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = MaterialTheme.colorScheme.primary)
                    val meta = listOfNotNull(
                        ind.route.takeIf { it.isNotBlank() }?.let { "Route: $it" },
                        ind.duration.takeIf { it.isNotBlank() }?.let { "Duration: $it" },
                        ind.maxDaily.takeIf { it.isNotBlank() }?.let { "Max: $it" }
                    ).joinToString("  ·  ")
                    if (meta.isNotBlank()) Text(meta, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // PEDIATRIC CALCULATOR + 1-TAP COPY
        drug.pediatric?.let { ped ->
            var pedWeightText by remember(patient.weightKg) { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "") }
            val wKg = pedWeightText.toDoubleOrNull()?.takeIf { it > 0 }
            val calc = wKg?.let { ClinicalCalculators.calculatePediatricDose(it, ped) }
            val pedCopyLine = if (calc != null && wKg != null) {
                val sText = if (kotlin.math.abs(calc.singleMaxMg - calc.singleMinMg) < 0.05) "${ClinicalCalculators.fmt(calc.singleMinMg, 1)} mg"
                else "${ClinicalCalculators.fmt(calc.singleMinMg, 1)}-${ClinicalCalculators.fmt(calc.singleMaxMg, 1)} mg"
                val syr = calc.syrupVolumes.firstOrNull()?.let { " (${it.first}: ${it.second})" } ?: ""
                "${drug.name} (${ClinicalCalculators.fmt(wKg, 1)} kg): $sText × ${ped.dosesPerDay}/day$syr"
            } else null

            SectionCard(
                title = "PEDIATRIC DOSE & SYRUP",
                trailing = { pedCopyLine?.let { CopyBedsideButton(it, "Copy Dose") } }
            ) {
                Text(ped.ruleText, fontSize = 13.sp)
                if (ped.mgPerKgPerDayMin > 0) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pedWeightText,
                        onValueChange = { pedWeightText = it },
                        label = { Text("Enter Child Weight (kg) for exact mg & mL") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (calc != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (calc.cappedAtAdultMax) StatusPill("CAPPED AT ADULT MAX DOSE", "CAUTION", isDark)
                                val singleText = if (kotlin.math.abs(calc.singleMaxMg - calc.singleMinMg) < 0.05) "${ClinicalCalculators.fmt(calc.singleMinMg, 1)} mg / dose"
                                else "${ClinicalCalculators.fmt(calc.singleMinMg, 1)}–${ClinicalCalculators.fmt(calc.singleMaxMg, 1)} mg / dose"
                                Text("$singleText  (${ped.dosesPerDay}×/day)", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                                calc.syrupVolumes.forEach { (label, vol) ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(label, fontSize = 12.sp)
                                        Text(vol, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // RENAL DOSE (WITH PLAIN-ENGLISH BEDSIDE LABELS)
        if (drug.renalBands.isNotEmpty()) {
            SectionCard(
                title = "RENAL DOSE (CrCl / eGFR)",
                trailing = { TextButton(onClick = { onJumpToScore("Cockcroft-Gault (CrCl)") }) { Text("Calc CrCl", fontSize = 12.sp) } }
            ) {
                drug.renalBands.forEach { rb ->
                    val isActive = patient.crCl != null && patient.crCl >= rb.minCrCl && patient.crCl < rb.maxCrCl
                    val rowBg = when {
                        !isActive -> Color.Transparent
                        rb.status == "AVOID" -> if (isDark) DangerRedBgDark else DangerRedBgLight
                        rb.status == "CAUTION" -> if (isDark) CautionAmberBgDark else CautionAmberBgLight
                        else -> if (isDark) SafeGreenBgDark else SafeGreenBgLight
                    }
                    val plain = renalPlainLabel(rb.band)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(rowBg).padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.width(86.dp)) {
                            Text(rb.band, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            if (plain.isNotBlank()) Text(plain, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(2.dp))
                            StatusPill(rb.status, rb.status, isDark)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isActive) "▶ ${rb.guidance}" else rb.guidance,
                            fontSize = 12.5.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // HEPATIC DOSE (WITH PLAIN-ENGLISH BEDSIDE LABELS)
        if (drug.hepaticBands.isNotEmpty()) {
            SectionCard(
                title = "HEPATIC DOSE (Child-Pugh)",
                trailing = { TextButton(onClick = { onJumpToScore("Child-Pugh") }) { Text("Calc Child-Pugh", fontSize = 12.sp) } }
            ) {
                drug.hepaticBands.forEach { hb ->
                    val isActive = patient.childPugh != null && hb.childPugh.equals(patient.childPugh, ignoreCase = true)
                    val rowBg = when {
                        !isActive -> Color.Transparent
                        hb.status == "AVOID" -> if (isDark) DangerRedBgDark else DangerRedBgLight
                        hb.status == "CAUTION" -> if (isDark) CautionAmberBgDark else CautionAmberBgLight
                        else -> if (isDark) SafeGreenBgDark else SafeGreenBgLight
                    }
                    val plain = hepaticPlainLabel(hb.childPugh)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(rowBg).padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.width(86.dp)) {
                            Text("Class ${hb.childPugh}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            if (plain.isNotBlank()) Text(plain, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(2.dp))
                            StatusPill(hb.status, hb.status, isDark)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isActive) "▶ ${hb.guidance}" else hb.guidance,
                            fontSize = 12.5.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // PREGNANCY, LACTATION, GERIATRIC & SAFE SWAPS
        SectionCard(title = "PREGNANCY · LACTATION · ELDERLY") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill("Preg: ${drug.pregnancyStatus}", drug.pregnancyStatus, isDark)
                Spacer(Modifier.width(8.dp))
                Text(drug.pregnancyNote.ifBlank { "Use clinical judgment." }, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill("Lact: ${drug.lactationStatus}", drug.lactationStatus, isDark)
                Spacer(Modifier.width(8.dp))
                Text(drug.lactationNote.ifBlank { "Use clinical judgment." }, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            }
            if (drug.geriatricNote.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text("Elderly / Beers: ${drug.geriatricNote}", fontSize = 12.5.sp, color = CautionAmber)
            }
            if (drug.safeSwaps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("INSTEAD OF ${drug.name.uppercase()}, GIVE:", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = SafeGreen)
                Spacer(Modifier.height(4.dp))
                drug.safeSwaps.forEach { sw ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable(enabled = sw.targetDrugId.isNotBlank()) {
                            if (sw.targetDrugId.isNotBlank()) onOpenDrugById(sw.targetDrugId)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDark) SafeGreenBgDark else SafeGreenBgLight
                    ) {
                        Column(modifier = Modifier.padding(9.dp)) {
                            Text("${sw.context}  →  ${sw.insteadGive}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = if (isDark) Color(0xFF4ADE80) else SafeGreen)
                            if (sw.reason.isNotBlank()) Text(sw.reason, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // STEP-DOWN, COUNSELING & PEARLS
        if (drug.ivToOralStepDown.isNotBlank() || drug.counselingPearl.isNotBlank() || drug.bedsidePearls.isNotEmpty()) {
            SectionCard(title = "BEDSIDE PEARLS & TIMING") {
                if (drug.ivToOralStepDown.isNotBlank()) {
                    Text("IV → Oral Step-Down: ${drug.ivToOralStepDown}", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(5.dp))
                }
                if (drug.counselingPearl.isNotBlank()) {
                    Text("Patient Timing / Counseling: ${drug.counselingPearl}", fontSize = 12.5.sp)
                    Spacer(Modifier.height(5.dp))
                }
                drug.bedsidePearls.forEach { p -> Text("• $p", fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp)) }
            }
        }

        // ==================== LIVE CLINICAL INTELLIGENCE (ZERO KEY: NIH RxClass + Europe PMC) ====================
        run {
            val ctx = LocalContext.current
            val liveScope = rememberCoroutineScope()
            var loadingRxClass by remember(drug.id) { mutableStateOf(false) }
            var rxClassResult by remember(drug.id) { mutableStateOf<RxClassPeers?>(null) }
            var rxClassError by remember(drug.id) { mutableStateOf<String?>(null) }

            var loadingPapers by remember(drug.id) { mutableStateOf(false) }
            var papers by remember(drug.id) { mutableStateOf<List<EvidencePaper>>(emptyList()) }
            var papersError by remember(drug.id) { mutableStateOf<String?>(null) }

            SectionCard(title = "LIVE CLINICAL INTELLIGENCE (NIH · PUBMED)") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            loadingRxClass = true
                            rxClassError = null
                            liveScope.launch {
                                val res = ClinicalKnowledgeClient.fetchSameClassDrugsViaRxClass(drug.name)
                                loadingRxClass = false
                                res.onSuccess { rxClassResult = it }.onFailure { rxClassError = it.message }
                            }
                        },
                        enabled = !loadingRxClass,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (loadingRxClass) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        else Text("Same-Class Swaps", fontSize = 11.5.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            loadingPapers = true
                            papersError = null
                            liveScope.launch {
                                val res = ClinicalKnowledgeClient.fetchEvidenceViaEuropePmc(drug.name)
                                loadingPapers = false
                                res.onSuccess { papers = it }.onFailure { papersError = it.message }
                            }
                        },
                        enabled = !loadingPapers,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (loadingPapers) CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        else Text("Latest Evidence", fontSize = 11.5.sp)
                    }
                }

                rxClassError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.error)
                }

                rxClassResult?.let { rx ->
                    Spacer(Modifier.height(8.dp))
                    Text("NIH RxClass: ${rx.className}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rx.peers.forEach { peerName ->
                            val localMatch = allDrugs.find { it.name.equals(peerName, ignoreCase = true) || it.name.lowercase().contains(peerName.lowercase()) }
                            AssistChip(
                                onClick = { if (localMatch != null) onOpenDrugById(localMatch.id) },
                                label = {
                                    Text(
                                        if (localMatch != null) "$peerName ★" else peerName,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (localMatch != null) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            )
                        }
                    }
                    Text("★ = In your offline vault (tap to open full dosing).", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                papersError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.error)
                }

                if (papers.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("TOP PEER-REVIEWED EVIDENCE (EUROPE PMC / PUBMED)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    papers.forEach { paper ->
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(paper.url))) }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${paper.title} ↗", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                Text("${paper.journal}${if (paper.year.isNotBlank()) " · ${paper.year}" else ""}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (paper.abstractSnippet.isNotBlank()) {
                                    Text(paper.abstractSnippet, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // PERSONAL HOSPITAL NOTE
        SectionCard(title = "MY HOSPITAL / OPD NOTE") {
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it; noteSavedFeedback = false },
                placeholder = { Text("e.g., Available in hospital pharmacy as 1 g vial…", fontSize = 12.5.sp) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (noteSavedFeedback) "Saved offline." else "Stored privately on this phone.", fontSize = 11.5.sp, color = if (noteSavedFeedback) SafeGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { onSaveNote(noteDraft); noteSavedFeedback = true }) { Text("Save Note", fontSize = 12.sp) }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

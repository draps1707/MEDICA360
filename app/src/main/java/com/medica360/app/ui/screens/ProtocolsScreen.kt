package com.medica360.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medica360.app.calc.ClinicalCalculators
import com.medica360.app.data.Drug
import com.medica360.app.data.PatientContext
import com.medica360.app.data.Protocol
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

@Composable
fun ProtocolsListScreen(
    protocols: List<Protocol>,
    patient: PatientContext,
    isDark: Boolean,
    onUpdatePatient: (PatientContext) -> Unit,
    onOpenProtocol: (Protocol) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("All") }
    val cats = listOf("All", "ER & Critical Care", "Tropical & Infectious", "Daily OPD & Ward", "OBG & Pediatrics")

    val filtered = remember(protocols, query, selectedCat) {
        val q = query.trim().lowercase()
        protocols.filter { p ->
            val catOk = selectedCat == "All" || p.category == selectedCat
            val qOk = q.isBlank() || p.name.lowercase().contains(q) || p.firstLineAdult.lowercase().contains(q) || p.alternativeTreatment.lowercase().contains(q)
            catOk && qOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search Rat Killer, VTach, AF, Scrub Typhus, Stroke, TB…", fontSize = 13.5.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        PatientContextStrip(patient = patient, onUpdate = onUpdatePatient)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            cats.forEach { c ->
                FilterChip(selected = selectedCat == c, onClick = { selectedCat = c }, label = { Text(c, fontSize = 12.sp) })
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            items(filtered, key = { it.id }) { p ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenProtocol(p) },
                    shape = RoundedCornerShape(11.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(13.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            val pillStatus = if (p.first5Minutes.isNotEmpty()) "AVOID" else "SAFE"
                            val pillLabel = if (p.first5Minutes.isNotEmpty()) "ER Code" else p.category.substringBefore(" ")
                            StatusPill(pillLabel, pillStatus, isDark)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(p.source, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun ProtocolDetailScreen(
    protocol: Protocol,
    allDrugs: List<Drug>,
    patient: PatientContext,
    isDark: Boolean,
    onBack: () -> Unit,
    onUpdatePatient: (PatientContext) -> Unit,
    onOpenDrugById: (String) -> Unit
) {
    val scroll = rememberScrollState()
    val linkedDrugs = remember(protocol.linkedDrugIds, allDrugs) {
        protocol.linkedDrugIds.mapNotNull { id -> allDrugs.find { it.id == id } }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text(protocol.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(protocol.category, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        TrustHeaderBadge(isVerified = protocol.isVerified, source = protocol.source, isDark = isDark)
        PatientContextStrip(patient = patient, onUpdate = onUpdatePatient)

        // ==================== ER "FIRST 5 MINUTES" ACTION BOX ====================
        if (protocol.first5Minutes.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(11.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "FIRST 5 MINUTES — IMMEDIATE ACTION",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    protocol.first5Minutes.forEach { step ->
                        Text(step, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
                    }
                }
            }
        }

        // RED "DO NOT GIVE / FATAL TRAPS" BANNER
        if (protocol.doNotGive.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(11.dp),
                color = if (isDark) DangerRedBgDark else DangerRedBgLight,
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "DO NOT GIVE / CRITICAL TRAPS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isDark) Color(0xFFF87171) else DangerRed
                    )
                    protocol.doNotGive.forEach { trap ->
                        Text("• $trap", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // LIVE NTEP TB WEIGHT-BAND COUNTER
        if (protocol.isNtepTb) {
            val w = patient.weightKg
            SectionCard(title = "LIVE NTEP TB WEIGHT-BAND TABLET COUNTER") {
                if (w == null) {
                    Text(
                        "Tap the Patient Strip above and enter Weight (kg) to calculate exact daily 4-FDC (HRZE) / 3-FDC (HRE) tablet count.",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val (bandTitle, detail) = ClinicalCalculators.ntepTbWeightBandTablets(w)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(modifier = Modifier.padding(11.dp)) {
                            Text(
                                "${ClinicalCalculators.fmt(w, 1)} kg  →  $bandTitle",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(detail, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }

        // LIVE PARACETAMOL OVERDOSE 3-BAG IV NAC CALCULATOR
        if (protocol.isParacetamolOverdose) {
            val w = patient.weightKg
            SectionCard(title = "LIVE 3-BAG IV NAC WEIGHT CALCULATOR") {
                if (w == null) {
                    Text(
                        "Tap the Patient Strip above and enter Weight (kg) to calculate exact mg & mL for Bag 1, Bag 2, and Bag 3.",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val nac = ClinicalCalculators.paracetamolNacBags(w)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(9.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(nac.bag1, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Text(nac.bag2, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Text(nac.bag3, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Text(nac.weightNote, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // LIVE WEIGHT-CALCULATED PROTOCOL DOSE
        protocol.pediatricCalc?.let { pc ->
            patient.weightKg?.let { w ->
                val rawMg = pc.mgPerKgPerDose * w
                val capped = pc.maxSingleDoseMg > 0 && rawMg > pc.maxSingleDoseMg
                val finalMg = if (capped) pc.maxSingleDoseMg else rawMg
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("AUTO-CALCULATED FOR ${ClinicalCalculators.fmt(w, 1)} KG", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "${pc.drugLabel}: ${ClinicalCalculators.fmt(finalMg, 1)} mg  (${pc.frequencyLabel})" +
                                if (capped) " [Capped at Max]" else "",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        if (protocol.targets.isNotEmpty()) {
            SectionCard(title = "BEDSIDE TARGETS & ESCALATION") {
                protocol.targets.forEach { t ->
                    Text("• $t", fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
        }

        SectionCard(title = "GOLD STANDARD / 1ST-LINE TREATMENT") {
            Text(protocol.firstLineAdult, fontSize = 13.5.sp, lineHeight = 20.sp)
        }

        if (protocol.alternativeTreatment.isNotBlank()) {
            SectionCard(title = "ALTERNATIVE / 2ND-LINE TREATMENT") {
                Text(protocol.alternativeTreatment, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        if (protocol.firstLinePediatric.isNotBlank()) {
            SectionCard(title = "PEDIATRIC REGIMEN") {
                Text(protocol.firstLinePediatric, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        if (protocol.pregnancyRegimen.isNotBlank()) {
            SectionCard(title = "PREGNANCY REGIMEN") {
                Text(protocol.pregnancyRegimen, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        if (protocol.severeRegimen.isNotBlank()) {
            SectionCard(title = "SEVERE / ICU / COMPLICATED") {
                Text(protocol.severeRegimen, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        if (protocol.supportiveCare.isNotEmpty()) {
            SectionCard(title = "SUPPORTIVE CARE & FOLLOW-UP") {
                protocol.supportiveCare.forEach { s ->
                    Text("• $s", fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
        }

        if (protocol.dischargeRedFlags.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (isDark) CautionAmberBgDark else CautionAmberBgLight
            ) {
                Column(modifier = Modifier.padding(11.dp)) {
                    Text(
                        "DISCHARGE RED FLAGS (RETURN TO ER IF)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color(0xFFFBBF24) else CautionAmber
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(protocol.dischargeRedFlags, fontSize = 12.5.sp)
                }
            }
        }

        if (linkedDrugs.isNotEmpty()) {
            SectionCard(title = "TAP DRUG FOR FULL DOSING / RENAL / DILUTION") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    linkedDrugs.forEach { d ->
                        AssistChip(
                            onClick = { onOpenDrugById(d.id) },
                            label = { Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

package com.medica360.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.medica360.app.data.Drug
import com.medica360.app.data.DrugInteraction
import com.medica360.app.data.FluidProtocol
import com.medica360.app.data.PatientContext
import com.medica360.app.data.VaccineEntry
import com.medica360.app.ui.components.CopyBedsideButton
import com.medica360.app.ui.components.PatientContextStrip
import com.medica360.app.ui.components.SectionCard
import com.medica360.app.ui.components.StatusPill
import com.medica360.app.ui.theme.DangerRed
import com.medica360.app.ui.theme.SafeGreen

@Composable
fun DripsFluidsScreen(
    infusionDrugs: List<Drug>,
    fluidProtocols: List<FluidProtocol>,
    vaccines: List<VaccineEntry>,
    interactions: List<DrugInteraction>,
    patient: PatientContext,
    isDark: Boolean,
    onUpdatePatient: (PatientContext) -> Unit,
    onOpenDrug: (Drug) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) } // 0=Drips, 1=IV Fluids & O2, 2=Vaccines & NSI PEP, 3=Rx Interactions
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PatientContextStrip(patient = patient, onUpdate = onUpdatePatient)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("ICU Drips", "IV Fluids & O₂", "Vaccines & PEP", "Rx Interactions").forEachIndexed { idx, label ->
                FilterChip(selected = subTab == idx, onClick = { subTab = idx }, label = { Text(label, fontSize = 12.sp) })
            }
        }

        when (subTab) {
            // ==================== 0. ICU DRIPS ====================
            0 -> {
                Text(
                    "Tap any critical infusion for dilution recipes + live mL/hr, microdrops/min, and macrodrops/min.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                infusionDrugs.forEach { d ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDrug(d) },
                        shape = RoundedCornerShape(11.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(13.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(d.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                StatusPill(d.infusion?.doseUnit ?: "IV", "CAUTION", isDark)
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(d.infusion?.whenToGive ?: d.drugClass, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        }
                    }
                }
            }

            // ==================== 1. IV FLUIDS & OXYGEN ====================
            1 -> {
                var mode by remember { mutableIntStateOf(0) }
                var dailyMlText by remember { mutableStateOf("2000") }
                var wtText by remember(patient.weightKg) {
                    mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "20")
                }
                var tbsaText by remember { mutableStateOf("30") }

                SectionCard("IV FLUID RATE CALCULATOR (DAY · HOUR · MICRODROPS)") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Adult / Custom", "Pediatric 4-2-1", "Burns Parkland").forEachIndexed { idx, label ->
                            FilterChip(selected = mode == idx, onClick = { mode = idx }, label = { Text(label, fontSize = 11.5.sp) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    val computedDailyMl = when (mode) {
                        0 -> {
                            OutlinedTextField(
                                value = dailyMlText,
                                onValueChange = { dailyMlText = it },
                                label = { Text("Total Fluid per 24 hrs (mL/day)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            dailyMlText.toDoubleOrNull() ?: 0.0
                        }
                        1 -> {
                            OutlinedTextField(
                                value = wtText,
                                onValueChange = { wtText = it },
                                label = { Text("Child Weight (kg) — Holliday-Segar") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            ClinicalCalculators.hollidaySegarDailyMl(wtText.toDoubleOrNull() ?: 0.0)
                        }
                        else -> {
                            OutlinedTextField(
                                value = wtText,
                                onValueChange = { wtText = it },
                                label = { Text("Weight (kg)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            var selectedRegions by remember { mutableStateOf(setOf<String>()) }
                            val ruleOf9s = listOf(
                                "Head 9%" to 9, "R Arm 9%" to 9, "L Arm 9%" to 9,
                                "Front Trunk 18%" to 18, "Back Trunk 18%" to 18,
                                "R Leg 18%" to 18, "L Leg 18%" to 18, "Perineum 1%" to 1
                            )
                            Text("Tap Burned Regions (Rule of 9s Auto-Sum):", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ruleOf9s.forEach { (lbl, pct) ->
                                    val picked = selectedRegions.contains(lbl)
                                    FilterChip(
                                        selected = picked,
                                        onClick = {
                                            selectedRegions = if (picked) selectedRegions - lbl else selectedRegions + lbl
                                            val sum = ruleOf9s.filter { selectedRegions.contains(it.first) }.sumOf { it.second }
                                            if (sum > 0) tbsaText = sum.toString()
                                        },
                                        label = { Text(lbl, fontSize = 11.sp) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = tbsaText,
                                onValueChange = { tbsaText = it },
                                label = { Text("Burn Area (% TBSA)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            val (tot, first8Hr) = ClinicalCalculators.parklandBurnsFirst24HrMl(
                                wtText.toDoubleOrNull() ?: 0.0,
                                tbsaText.toDoubleOrNull() ?: 0.0
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Parkland 1st 8h (Half): ${ClinicalCalculators.fmt(first8Hr, 0)} mL/hr RL  |  Next 16h: ${ClinicalCalculators.fmt(first8Hr / 2.0, 0)} mL/hr",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            tot
                        }
                    }

                    val rates = ClinicalCalculators.calculateFluidRatesFromDailyMl(computedDailyMl)
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            RateLine("Per Day (24 hr)", "${ClinicalCalculators.fmt(rates.mlPerDay, 0)} mL  (${ClinicalCalculators.fmt(rates.bottles500MlPerDay, 1)} × 500 mL bottles)")
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            RateLine("Per Hour", "${ClinicalCalculators.fmt(rates.mlPerHour, 1)} mL / hr")
                            RateLine("Microdrip (60 gtt/mL)", "${ClinicalCalculators.fmt(rates.microDropsPerMin, 1)} microdrops / min")
                            RateLine("Macrodrip (15 / 20 gtt/mL)", "${ClinicalCalculators.fmt(rates.macro15DropsPerMin, 1)}  /  ${ClinicalCalculators.fmt(rates.macro20DropsPerMin, 1)} drops / min")
                            CopyBedsideButton("IV Fluids: ${ClinicalCalculators.fmt(rates.mlPerDay, 0)} mL/day (${ClinicalCalculators.fmt(rates.bottles500MlPerDay, 1)} bottles) = ${ClinicalCalculators.fmt(rates.mlPerHour, 1)} mL/hr (${ClinicalCalculators.fmt(rates.microDropsPerMin, 1)} microdrops/min)", "Copy Fluid Order")
                        }
                    }
                }

                // OXYGEN DELIVERY & TARGET SpO2 MINI-CARD
                SectionCard("OXYGEN DELIVERY DEVICES & TARGET SpO₂") {
                    Text("Targets: Normal 94–98%  |  COPD / CO₂ Retainers 88–92%  |  Paraquat: O₂ ONLY if <88%", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    listOf(
                        "Nasal Cannula" to "1–6 L/min → FiO₂ 24–44% (mild hypoxia)",
                        "Simple Face Mask" to "5–10 L/min → FiO₂ 40–60% (min 5 L/min to flush CO₂)",
                        "Venturi Mask" to "Fixed 24% / 28% / 35% / 40% (BEST for COPD!)",
                        "Non-Rebreather (NRBM)" to "10–15 L/min → FiO₂ 80–95% (ER/Shock/Anaphylaxis)",
                        "NIV (CPAP / BiPAP)" to "Acute Pulmonary Edema (CPAP) & COPD Hypercapnia pH <7.35 (BiPAP)"
                    ).forEach { (dev, info) ->
                        Text("• $dev: $info", fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }

                SectionCard("IV FLUID OF CHOICE BY CONDITION") {
                    fluidProtocols.forEachIndexed { idx, fp ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        Text(fp.condition, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Choice: ${fp.fluidOfChoice}", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                        Text("Avoid: ${fp.avoidFluid}", fontSize = 12.sp, color = DangerRed)
                        Text("Plan: ${fp.bolusAndRate}", fontSize = 12.5.sp)
                        Text("Monitor: ${fp.monitoring}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // ==================== 2. VACCINES & PEP (NIS + ADULT + RABIES + NSI HIV/HEPB) ====================
            2 -> {
                var vacFilter by remember { mutableStateOf("NIS") }
                var rigWt by remember(patient.weightKg) {
                    mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "60")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NIS" to "India NIS (Child)", "ADULT" to "Adult Vaccines", "PEP" to "Rabies · Tetanus · NSI").forEach { (k, lbl) ->
                        FilterChip(selected = vacFilter == k, onClick = { vacFilter = k }, label = { Text(lbl, fontSize = 11.5.sp) })
                    }
                }

                if (vacFilter == "PEP") {
                    SectionCard("RABIES RIG VOLUME CALCULATOR (CAT III BITE)") {
                        OutlinedTextField(
                            value = rigWt,
                            onValueChange = { rigWt = it },
                            label = { Text("Patient Weight (kg)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        rigWt.toDoubleOrNull()?.takeIf { it > 0 }?.let { w ->
                            val (hrig, erig) = ClinicalCalculators.rabiesRigCalc(w)
                            Spacer(Modifier.height(8.dp))
                            Text(hrig, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(3.dp))
                            Text(erig, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                vaccines.filter { it.category == vacFilter }.forEach { v ->
                    SectionCard(title = v.ageGroup.uppercase()) {
                        Text(v.vaccineName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(3.dp))
                        Text("Dose/Route: ${v.doseAndRoute}", fontSize = 12.5.sp)
                        Text("Site: ${v.site}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (v.notes.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text("Pearl: ${v.notes}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // ==================== 3. MULTI-DRUG PRESCRIPTION INTERACTION CHECKER ====================
            3 -> {
                var selectedRx by remember { mutableStateOf(setOf<String>()) }
                var iQuery by remember { mutableStateOf("") }

                val quickRxDrugs = listOf(
                    "Telmisartan", "Enalapril", "Spironolactone", "Ibuprofen", "Diclofenac",
                    "Azithromycin", "Ondansetron", "Ciprofloxacin", "Amiodarone", "Warfarin",
                    "Apixaban", "Clopidogrel", "Metronidazole", "Fluconazole", "Meropenem",
                    "Valproate", "Vancomycin", "Piperacillin-Tazobactam", "Linezolid",
                    "Metformin", "Doxycycline", "Levothyroxine", "Ferrous Sulfate", "Co-trimoxazole"
                )

                SectionCard(
                    title = "MULTI-DRUG PRESCRIPTION CHECKER",
                    trailing = {
                        if (selectedRx.isNotEmpty()) {
                            TextButton(onClick = { selectedRx = emptySet() }) { Text("Clear (${selectedRx.size})", fontSize = 12.sp) }
                        }
                    }
                ) {
                    Text("Tap 2+ drugs on your patient's chart to check pairwise red-flag interactions:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickRxDrugs.forEach { dName ->
                            val picked = selectedRx.contains(dName)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedRx = if (picked) selectedRx - dName else selectedRx + dName
                                },
                                label = { Text(dName, fontSize = 11.5.sp) }
                            )
                        }
                    }
                    if (selectedRx.size >= 2) {
                        val rxHits = interactions.filter { inter ->
                            val hitA = selectedRx.any { s -> inter.drugA.contains(s, ignoreCase = true) || s.contains(inter.drugA, ignoreCase = true) }
                            val hitB = selectedRx.any { s -> inter.drugB.contains(s, ignoreCase = true) || s.contains(inter.drugB, ignoreCase = true) }
                            hitA && hitB
                        }
                        Spacer(Modifier.height(8.dp))
                        if (rxHits.isEmpty()) {
                            Text("No major interactions flagged among selected ${selectedRx.size} drugs in offline table.", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = SafeGreen)
                        } else {
                            Text("${rxHits.size} INTERACTION(S) DETECTED:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DangerRed)
                            Spacer(Modifier.height(4.dp))
                            rxHits.forEach { inter ->
                                InteractionRowCard(inter, isDark)
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = iQuery,
                    onValueChange = { iQuery = it },
                    placeholder = { Text("Or search all ${interactions.size} offline interactions…", fontSize = 13.5.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                val q = iQuery.trim().lowercase()
                interactions.filter {
                    q.isBlank() || it.drugA.lowercase().contains(q) || it.drugB.lowercase().contains(q) || it.effect.lowercase().contains(q)
                }.forEach { inter ->
                    InteractionRowCard(inter, isDark)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun InteractionRowCard(inter: DrugInteraction, isDark: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${inter.drugA}  +  ${inter.drugB}", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                StatusPill(inter.severity, inter.severity, isDark)
            }
            Text(inter.effect, fontSize = 12.5.sp)
            Text("Action: ${inter.action}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun RateLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.5.sp)
        Text(value, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
    }
}

package com.medica360.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medica360.app.calc.ClinicalCalculators
import com.medica360.app.data.PatientContext
import com.medica360.app.ui.theme.CautionAmber
import com.medica360.app.ui.theme.CautionAmberBgDark
import com.medica360.app.ui.theme.CautionAmberBgLight
import com.medica360.app.ui.theme.DangerRed
import com.medica360.app.ui.theme.DangerRedBgDark
import com.medica360.app.ui.theme.DangerRedBgLight
import com.medica360.app.ui.theme.SafeGreen
import com.medica360.app.ui.theme.SafeGreenBgDark
import com.medica360.app.ui.theme.SafeGreenBgLight

@Composable
fun CopyBedsideButton(textToCopy: String, label: String = "Copy Line") {
    val context = LocalContext.current
    var copied by remember(textToCopy) { mutableStateOf(false) }
    TextButton(
        onClick = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("MEDICA360", textToCopy))
            copied = true
        }
    ) {
        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(if (copied) "Copied ✓" else label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun StatusPill(
    text: String,
    status: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status.uppercase()) {
        "SAFE", "LOW", "VERIFIED" -> (if (isDark) SafeGreenBgDark else SafeGreenBgLight) to (if (isDark) Color(0xFF4ADE80) else SafeGreen)
        "AVOID", "HIGH", "CONTRAINDICATED" -> (if (isDark) DangerRedBgDark else DangerRedBgLight) to (if (isDark) Color(0xFFF87171) else DangerRed)
        "CAUTION", "MODERATE", "MAJOR", "CHECK" -> (if (isDark) CautionAmberBgDark else CautionAmberBgLight) to (if (isDark) Color(0xFFFBBF24) else CautionAmber)
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun TrustHeaderBadge(isVerified: Boolean, source: String, isDark: Boolean) {
    val bg = if (isVerified) (if (isDark) SafeGreenBgDark else SafeGreenBgLight) else (if (isDark) CautionAmberBgDark else CautionAmberBgLight)
    val fg = if (isVerified) (if (isDark) Color(0xFF4ADE80) else SafeGreen) else (if (isDark) Color(0xFFFBBF24) else CautionAmber)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isVerified) Icons.Default.Verified else Icons.Default.Warning,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = source.replace(" (Saved Offline)", "").replace("Doctor-Approved (Offline Vault)", "Offline"),
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                trailing?.invoke()
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
fun PatientContextStrip(
    patient: PatientContext,
    onUpdate: (PatientContext) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    val isStale = patient.hasAny && (System.currentTimeMillis() - patient.updatedAtMs) > 20L * 60L * 1000L

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDialog = true },
            shape = RoundedCornerShape(10.dp),
            color = if (patient.hasAny) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            border = BorderStroke(
                1.dp,
                if (patient.hasAny) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    val summary = if (!patient.hasAny) {
                        "Patient Strip: Tap for Weight · Kidney/Liver Presets · Preg"
                    } else {
                        buildList {
                            patient.weightKg?.let {
                                val prefix = if (patient.isEstimatedWeight) "Est. ~" else ""
                                add("$prefix${ClinicalCalculators.fmt(it, 1)} kg")
                            }
                            if (!patient.renalPresetLabel.isNullOrBlank()) {
                                add(patient.renalPresetLabel)
                            } else {
                                patient.crCl?.let { add("CrCl ${ClinicalCalculators.fmt(it, 0)}") }
                            }
                            patient.childPugh?.let { add("Liver $it") }
                            if (patient.isPregnant) add("Pregnant")
                            if (patient.isBreastfeeding) add("Lactating")
                            if (patient.isElderly) add("≥65y")
                        }.joinToString(" · ")
                    }
                    Text(
                        text = summary,
                        fontSize = 12.sp,
                        fontWeight = if (patient.hasAny) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (patient.hasAny) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (patient.hasAny) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear Patient",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onUpdate(PatientContext()) }
                    )
                }
            }
        }

        // 20-Minute "Still Same Patient?" Safety Guard
        if (isStale) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = CautionAmberBgLight,
                border = BorderStroke(1.dp, CautionAmber.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Still same patient (>20m ago)?", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = CautionAmber)
                    Row {
                        TextButton(onClick = { onUpdate(patient.copy(updatedAtMs = System.currentTimeMillis())) }) {
                            Text("Keep", fontSize = 11.5.sp)
                        }
                        TextButton(onClick = { onUpdate(PatientContext()) }) {
                            Text("New Patient", fontSize = 11.5.sp, color = DangerRed)
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var wtText by remember { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "") }
        var isEstWt by remember { mutableStateOf(patient.isEstimatedWeight) }
        var showAgeEst by remember { mutableStateOf(false) }
        var childAgeVal by remember { mutableStateOf("") }
        var childAgeInMonths by remember { mutableStateOf(false) }

        var crClVal by remember { mutableStateOf(patient.crCl) }
        var renalPreset by remember { mutableStateOf(patient.renalPresetLabel) }
        var showCrQuick by remember { mutableStateOf(false) }
        var quickCr by remember { mutableStateOf("") }
        var quickAge by remember { mutableStateOf("55") }
        var quickFemale by remember { mutableStateOf(false) }

        var cp by remember { mutableStateOf(patient.childPugh) }
        var preg by remember { mutableStateOf(patient.isPregnant) }
        var lact by remember { mutableStateOf(patient.isBreastfeeding) }
        var elderly by remember { mutableStateOf(patient.isElderly) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Active Patient Strip", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Weight + Child Age Estimator
                    OutlinedTextField(
                        value = wtText,
                        onValueChange = { wtText = it; isEstWt = false },
                        label = { Text(if (isEstWt) "Estimated Weight (kg)" else "Weight (kg)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = showAgeEst,
                            onClick = { showAgeEst = !showAgeEst },
                            label = { Text("No scale? Estimate Child Wt from Age", fontSize = 11.5.sp) }
                        )
                    }
                    if (showAgeEst) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = !childAgeInMonths, onClick = { childAgeInMonths = false }, label = { Text("Years (1–12y)", fontSize = 11.sp) })
                            FilterChip(selected = childAgeInMonths, onClick = { childAgeInMonths = true }, label = { Text("Months (<12m)", fontSize = 11.sp) })
                        }
                        OutlinedTextField(
                            value = childAgeVal,
                            onValueChange = {
                                childAgeVal = it
                                it.toDoubleOrNull()?.let { v ->
                                    val est = if (childAgeInMonths) ClinicalCalculators.estimateWeightFromMonths(v)
                                    else ClinicalCalculators.estimateWeightFromYears(v)
                                    wtText = ClinicalCalculators.fmt(est, 1)
                                    isEstWt = true
                                }
                            },
                            label = { Text(if (childAgeInMonths) "Infant Age (months)" else "Child Age (years)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    // 1-Tap Kidney Presets + Quick Creatinine Estimator
                    Text("Kidney Status (1-Tap Preset — No Math Needed)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            Triple(null, null, "Normal"),
                            Triple(40.0, "Mod CKD (30–50)", "Mod CKD"),
                            Triple(20.0, "Sev CKD (10–30)", "Severe CKD"),
                            Triple(5.0, "Dialysis / HD", "Dialysis")
                        ).forEach { (valCr, presetLbl, chipTxt) ->
                            FilterChip(
                                selected = renalPreset == presetLbl && (valCr == null && crClVal == null || valCr != null),
                                onClick = { crClVal = valCr; renalPreset = presetLbl },
                                label = { Text(chipTxt, fontSize = 11.5.sp) }
                            )
                        }
                    }
                    FilterChip(
                        selected = showCrQuick,
                        onClick = { showCrQuick = !showCrQuick },
                        label = { Text("Have lab slip? Just type Serum Creatinine", fontSize = 11.5.sp) }
                    )
                    if (showCrQuick) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = quickCr,
                                onValueChange = { quickCr = it },
                                label = { Text("Cr (mg/dL)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = quickAge,
                                onValueChange = { quickAge = it },
                                label = { Text("Age (y)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(selected = !quickFemale, onClick = { quickFemale = false }, label = { Text("Male", fontSize = 11.sp) })
                            FilterChip(selected = quickFemale, onClick = { quickFemale = true }, label = { Text("Female", fontSize = 11.sp) })
                            TextButton(onClick = {
                                val cr = quickCr.toDoubleOrNull()
                                val ag = quickAge.toDoubleOrNull() ?: 55.0
                                val wt = wtText.toDoubleOrNull() ?: 60.0
                                if (cr != null && cr > 0) {
                                    val calc = ClinicalCalculators.cockcroftGault(ag, wt, cr, quickFemale).applyCrCl
                                    crClVal = calc
                                    renalPreset = "CrCl ${ClinicalCalculators.fmt(calc ?: 0.0, 0)} (Cr $quickCr)"
                                }
                            }) { Text("Auto-Calc CrCl", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    // 1-Tap Liver Presets
                    Text("Liver Status (1-Tap Bedside Preset)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            null to "Normal",
                            "A" to "Compensated (A)",
                            "B" to "Ascites/Jaundice (B)",
                            "C" to "Decomp/Enceph (C)"
                        ).forEach { (value, label) ->
                            FilterChip(selected = cp == value, onClick = { cp = value }, label = { Text(label, fontSize = 11.sp) })
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                    // Special Toggles (Auto-triggers Top Red/Amber Alert Banners!)
                    Text("Special Safety Alerts", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(selected = preg, onClick = { preg = !preg }, label = { Text("Pregnant", fontSize = 11.5.sp) })
                        FilterChip(selected = lact, onClick = { lact = !lact }, label = { Text("Breastfeeding", fontSize = 11.5.sp) })
                        FilterChip(selected = elderly, onClick = { elderly = !elderly }, label = { Text("Elderly ≥65", fontSize = 11.5.sp) })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdate(
                        PatientContext(
                            weightKg = wtText.trim().toDoubleOrNull()?.takeIf { it > 0 },
                            isEstimatedWeight = isEstWt,
                            crCl = crClVal,
                            renalPresetLabel = renalPreset,
                            childPugh = cp,
                            isPregnant = preg,
                            isBreastfeeding = lact,
                            isElderly = elderly,
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                    showDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onUpdate(PatientContext())
                    showDialog = false
                }) { Text("Clear All") }
            }
        )
    }
}

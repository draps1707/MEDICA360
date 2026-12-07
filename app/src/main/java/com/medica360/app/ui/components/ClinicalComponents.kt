package com.medica360.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
fun StatusPill(
    text: String,
    status: String, // "SAFE", "CAUTION", "AVOID", "INFO"
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status.uppercase()) {
        "SAFE", "LOW", "VERIFIED" -> (if (isDark) SafeGreenBgDark else SafeGreenBgLight) to (if (isDark) Color(0xFF4ADE80) else SafeGreen)
        "AVOID", "HIGH", "CONTRAINDICATED" -> (if (isDark) DangerRedBgDark else DangerRedBgLight) to (if (isDark) Color(0xFFF87171) else DangerRed)
        "CAUTION", "MODERATE", "MAJOR" -> (if (isDark) CautionAmberBgDark else CautionAmberBgLight) to (if (isDark) Color(0xFFFBBF24) else CautionAmber)
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun TrustHeaderBadge(isVerified: Boolean, source: String, isDark: Boolean) {
    val bg = if (isVerified) {
        if (isDark) SafeGreenBgDark else SafeGreenBgLight
    } else {
        if (isDark) CautionAmberBgDark else CautionAmberBgLight
    }
    val fg = if (isVerified) {
        if (isDark) Color(0xFF4ADE80) else SafeGreen
    } else {
        if (isDark) Color(0xFFFBBF24) else CautionAmber
    }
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
            text = if (isVerified) "Verified · $source" else "Online — Verify · $source",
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
                    color = MaterialTheme.colorScheme.primary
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

    Surface(
        modifier = modifier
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
                    "Patient Strip: Tap to set Weight / CrCl / Child-Pugh"
                } else {
                    buildList {
                        patient.weightKg?.let { add("${ClinicalCalculators.fmt(it, 1)} kg") }
                        patient.crCl?.let { add("CrCl ${ClinicalCalculators.fmt(it, 0)}") }
                        patient.childPugh?.let { add("Child-Pugh $it") }
                    }.joinToString("  ·  ")
                }
                Text(
                    text = summary,
                    fontSize = 12.5.sp,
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

    if (showDialog) {
        var wtText by remember { mutableStateOf(patient.weightKg?.let { ClinicalCalculators.fmt(it, 1) } ?: "") }
        var crText by remember { mutableStateOf(patient.crCl?.let { ClinicalCalculators.fmt(it, 0) } ?: "") }
        var cp by remember { mutableStateOf(patient.childPugh) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Active Patient Strip", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Applies automatically to Pediatric mL, ICU Microdrops, Renal/Hepatic bands, NTEP TB, and Fluids.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = wtText,
                        onValueChange = { wtText = it },
                        label = { Text("Weight (kg)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = crText,
                        onValueChange = { crText = it },
                        label = { Text("CrCl / eGFR (mL/min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Child-Pugh Class (Hepatic)", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(null to "None", "A" to "Class A", "B" to "Class B", "C" to "Class C").forEach { (value, label) ->
                            FilterChip(
                                selected = cp == value,
                                onClick = { cp = value },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdate(
                        PatientContext(
                            weightKg = wtText.trim().toDoubleOrNull()?.takeIf { it > 0 },
                            crCl = crText.trim().toDoubleOrNull()?.takeIf { it >= 0 },
                            childPugh = cp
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

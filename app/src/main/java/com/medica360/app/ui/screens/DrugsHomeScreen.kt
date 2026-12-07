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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medica360.app.data.Drug
import com.medica360.app.data.PatientContext
import com.medica360.app.data.Protocol
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import com.medica360.app.net.DiseaseOnlineClient
import com.medica360.app.net.OpenFdaClient
import com.medica360.app.ui.components.PatientContextStrip
import com.medica360.app.ui.components.StatusPill
import kotlinx.coroutines.launch

@Composable
fun DrugsHomeScreen(
    drugs: List<Drug>,
    protocols: List<Protocol>,
    favorites: Set<String>,
    personalNotes: Map<String, String>,
    recentKeys: List<String>,
    patient: PatientContext,
    isDark: Boolean,
    onUpdatePatient: (PatientContext) -> Unit,
    onOpenDrug: (Drug) -> Unit,
    onOpenProtocol: (Protocol) -> Unit,
    onJumpToScores: (String) -> Unit,
    geminiApiKey: String,
    groqApiKey: String,
    onOnlineDrugSaved: (Drug) -> Unit,
    onOnlineProtocolSaved: (Protocol) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var isFetching by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val categories = listOf("All", "Pinned", "Antibiotic", "ICU Infusion", "Cardiovascular", "GI", "Endocrine", "Respiratory", "CNS / Psych", "Derm / ENT / Eye", "Analgesic", "OBG", "Emergency / Antidote", "Saved Online")
    val q = query.trim().lowercase()

    val matchedDrugs = remember(drugs, q, selectedCategory, favorites, personalNotes) {
        drugs.filter { d ->
            val catMatch = when {
                q.isNotBlank() -> true
                selectedCategory == "All" -> true
                selectedCategory == "Pinned" -> favorites.contains(d.id)
                selectedCategory == "Saved Online" -> d.isOnlineFetched
                else -> d.category.equals(selectedCategory, ignoreCase = true) || d.category.contains(selectedCategory, ignoreCase = true)
            }
            val noteText = personalNotes[d.id]?.lowercase().orEmpty()
            val queryMatch = q.isBlank() ||
                d.name.lowercase().contains(q) ||
                d.drugClass.lowercase().contains(q) ||
                d.indianBrands.any { it.lowercase().contains(q) } ||
                d.indications.any { it.indication.lowercase().contains(q) } ||
                noteText.contains(q)
            catMatch && queryMatch
        }
    }

    val matchedProtocols = remember(protocols, q) {
        if (q.isBlank()) emptyList()
        else protocols.filter { p ->
            p.name.lowercase().contains(q) ||
                p.category.lowercase().contains(q) ||
                p.firstLineAdult.lowercase().contains(q)
        }
    }

    val scoreShortcuts = listOf(
        "CKD-EPI (eGFR 2021)", "Cockcroft-Gault (CrCl)", "Child-Pugh Score",
        "ABG 3-Step Quick Interpreter", "Pediatric Emergency Tape (Broselow)",
        "Safest Drugs (CKD / Cirrhosis / Preg) + SADMANS", "MELD-Na Score",
        "CHA₂DS₂-VASc Score", "HAS-BLED Score", "CURB-65 Score",
        "Glasgow-Blatchford (UGI Bleed)", "EDD & Gestational Age (OBG)",
        "APGAR Score (Newborn)", "Bishop Score (Induction)",
        "Free Water Deficit (Hypernatremia)", "Wells' Criteria (DVT)",
        "Wells' Criteria (PE)", "HEART Score", "Centor / McIsaac Score",
        "qSOFA & MAP", "Glasgow Coma Scale (GCS)", "Corrected Calcium & Sodium",
        "Anion Gap (Albumin-Corrected)", "QTc Calculator", "BMI & BSA",
        "Steroid & Loop Diuretic Converter"
    )
    val matchedScores = remember(q) {
        if (q.isBlank()) emptyList()
        else scoreShortcuts.filter { it.lowercase().contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; fetchError = null },
            placeholder = { Text("Search drug, brand, disease, drip, or score…", fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { query = ""; fetchError = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))
        PatientContextStrip(patient = patient, onUpdate = onUpdatePatient)

        // RECENT 5 LOOKUPS STRIP (When search bar is empty)
        if (q.isBlank() && recentKeys.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                recentKeys.forEach { key ->
                    if (key.startsWith("drug:")) {
                        val d = drugs.find { it.id == key.removePrefix("drug:") }
                        if (d != null) {
                            AssistChip(onClick = { onOpenDrug(d) }, label = { Text(d.name, fontSize = 11.5.sp) })
                        }
                    } else if (key.startsWith("proto:")) {
                        val p = protocols.find { it.id == key.removePrefix("proto:") }
                        if (p != null) {
                            AssistChip(onClick = { onOpenProtocol(p) }, label = { Text(p.name.substringBefore(" ("), fontSize = 11.5.sp) })
                        }
                    }
                }
            }
        }

        if (q.isBlank()) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat, fontSize = 12.sp) })
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            if (matchedProtocols.isNotEmpty()) {
                item { Text("TREATMENT PROTOCOLS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                items(matchedProtocols, key = { "proto_${it.id}" }) { proto ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenProtocol(proto) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proto.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(proto.source, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill("Protocol", "SAFE", isDark)
                        }
                    }
                }
            }

            if (matchedScores.isNotEmpty()) {
                item { Text("CLINICAL SCORES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                items(matchedScores, key = { "score_$it" }) { scoreName ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onJumpToScores(scoreName) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(scoreName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            StatusPill("Open Calculator", "INFO", isDark)
                        }
                    }
                }
            }

            if (matchedDrugs.isNotEmpty()) {
                item {
                    Text(
                        if (q.isBlank()) "${selectedCategory.uppercase()} (${matchedDrugs.size})" else "DRUGS (${matchedDrugs.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(matchedDrugs, key = { it.id }) { drug ->
                    DrugListRow(drug = drug, isFavorite = favorites.contains(drug.id), isDark = isDark, onClick = { onOpenDrug(drug) })
                }
            }

            if (q.length >= 3) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Not in your offline vault?", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                "Smart Universal Fetch auto-detects Drug vs. Disease / Clinical Sign and saves permanently offline.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (fetchError != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(fetchError!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val clean = query.trim()
                                    isFetching = true
                                    fetchError = null
                                    scope.launch {
                                        val goDiseaseDirectly = DiseaseOnlineClient.looksLikeConditionOrSign(clean)
                                        if (!goDiseaseDirectly) {
                                            val fdaRes = OpenFdaClient.fetchDrugLabelOnline(clean)
                                            if (fdaRes.isSuccess) {
                                                isFetching = false
                                                val fetched = fdaRes.getOrThrow()
                                                onOnlineDrugSaved(fetched)
                                                onOpenDrug(fetched)
                                                return@launch
                                            }
                                        }
                                        val disRes = DiseaseOnlineClient.fetchDiseaseOnline(clean, geminiApiKey, groqApiKey)
                                        isFetching = false
                                        disRes.onSuccess { fetched ->
                                            onOnlineProtocolSaved(fetched)
                                            onOpenProtocol(fetched)
                                        }.onFailure { err ->
                                            fetchError = err.message ?: "Could not fetch '$clean' online."
                                        }
                                    }
                                },
                                enabled = !isFetching,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isFetching) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Smart Fetching…")
                                } else {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Smart Fetch '${query.trim()}' Online")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                TextButton(
                                    onClick = {
                                        isFetching = true; fetchError = null
                                        scope.launch {
                                            val res = OpenFdaClient.fetchDrugLabelOnline(query.trim())
                                            isFetching = false
                                            res.onSuccess { onOnlineDrugSaved(it); onOpenDrug(it) }
                                                .onFailure { fetchError = it.message ?: "No FDA drug found." }
                                        }
                                    },
                                    enabled = !isFetching
                                ) { Text("Force as Drug", fontSize = 11.5.sp) }
                                TextButton(
                                    onClick = {
                                        isFetching = true; fetchError = null
                                        scope.launch {
                                            val res = DiseaseOnlineClient.fetchDiseaseOnline(query.trim(), geminiApiKey, groqApiKey)
                                            isFetching = false
                                            res.onSuccess { onOnlineProtocolSaved(it); onOpenProtocol(it) }
                                                .onFailure { fetchError = it.message ?: "Could not fetch condition." }
                                        }
                                    },
                                    enabled = !isFetching
                                ) { Text("Force as Disease / Sign", fontSize = 11.5.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrugListRow(drug: Drug, isFavorite: Boolean, isDark: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(drug.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (isFavorite) {
                        Spacer(Modifier.width(5.dp))
                        Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    text = buildString {
                        append(drug.drugClass)
                        if (drug.indianBrands.isNotEmpty()) {
                            append(" · ")
                            append(drug.indianBrands.take(3).joinToString(", "))
                        }
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            if (drug.isInfusion) StatusPill("IV Drip", "CAUTION", isDark)
            else if (drug.isOnlineFetched && !drug.isVerified) StatusPill("Online", "CAUTION", isDark)
            else StatusPill(drug.category.take(10), "INFO", isDark)
        }
    }
}

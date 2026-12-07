package com.medica360.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.launch
import com.medica360.app.net.DiseaseOnlineClient
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import android.net.Uri
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.medica360.app.data.Drug
import com.medica360.app.data.IndicationDose
import com.medica360.app.data.MedicaRepository
import com.medica360.app.data.PatientContext
import com.medica360.app.data.Protocol
import com.medica360.app.ui.screens.DripsFluidsScreen
import com.medica360.app.ui.screens.DrugDetailScreen
import com.medica360.app.ui.screens.DrugsHomeScreen
import com.medica360.app.ui.screens.ProtocolDetailScreen
import com.medica360.app.ui.screens.ProtocolsListScreen
import com.medica360.app.ui.screens.ScoresScreen
import com.medica360.app.ui.theme.Medica360Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = MedicaRepository(applicationContext)
        setContent {
            Medica360App(repo)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Medica360App(repo: MedicaRepository) {
    val context = LocalContext.current
    var isDark by remember { mutableStateOf(repo.isDarkTheme()) }
    var currentTab by remember { mutableIntStateOf(0) }
    var patient by remember { mutableStateOf(PatientContext()) }

    var allDrugs by remember { mutableStateOf(repo.getAllDrugs()) }
    var allProtocols by remember { mutableStateOf(repo.getAllProtocols()) }
    var favorites by remember { mutableStateOf(repo.getFavorites()) }
    var personalNotes by remember { mutableStateOf(repo.getPersonalNotes()) }
    var recentKeys by remember { mutableStateOf(repo.getRecentKeys()) }
    var geminiApiKey by remember { mutableStateOf(repo.getGeminiApiKey()) }
    var groqApiKey by remember { mutableStateOf(repo.getGroqApiKey()) }

    val appScope = rememberCoroutineScope()
    var activeDrug by remember { mutableStateOf<Drug?>(null) }
    var activeProtocol by remember { mutableStateOf<Protocol?>(null) }
    var pendingScoreJump by remember { mutableStateOf<String?>(null) }
    var showVaultDialog by remember { mutableStateOf(false) }

    val infusionDrugs = remember(allDrugs) { allDrugs.filter { it.isInfusion } }

    BackHandler(enabled = activeDrug != null || activeProtocol != null) {
        if (activeDrug != null) activeDrug = null
        else if (activeProtocol != null) activeProtocol = null
    }

    Medica360Theme(darkTheme = isDark) {
        Scaffold(
            topBar = {
                if (activeDrug == null && activeProtocol == null) {
                    TopAppBar(
                        title = {
                            Text(
                                text = "MEDICA360",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp,
                                letterSpacing = 0.6.sp
                            )
                        },
                        actions = {
                            IconButton(onClick = { showVaultDialog = true }) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = "Add Custom / Backup")
                            }
                            IconButton(onClick = {
                                isDark = !isDark
                                repo.setDarkTheme(isDark)
                            }) {
                                Icon(
                                    imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Toggle Day / AMOLED Night Mode"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            },
            bottomBar = {
                if (activeDrug == null && activeProtocol == null) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentTab == 0,
                            onClick = { currentTab = 0 },
                            icon = { Icon(Icons.Default.Medication, contentDescription = null) },
                            label = { Text("Drugs", fontSize = 11.sp) }
                        )
                        NavigationBarItem(
                            selected = currentTab == 1,
                            onClick = { currentTab = 1 },
                            icon = { Icon(Icons.Default.LocalHospital, contentDescription = null) },
                            label = { Text("Treatments", fontSize = 11.sp) }
                        )
                        NavigationBarItem(
                            selected = currentTab == 2,
                            onClick = { currentTab = 2 },
                            icon = { Icon(Icons.Default.Calculate, contentDescription = null) },
                            label = { Text("Scores", fontSize = 11.sp) }
                        )
                        NavigationBarItem(
                            selected = currentTab == 3,
                            onClick = { currentTab = 3 },
                            icon = { Icon(Icons.Default.WaterDrop, contentDescription = null) },
                            label = { Text("Drips & IV", fontSize = 11.sp) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when {
                    activeDrug != null -> {
                        val d = activeDrug!!
                        DrugDetailScreen(
                            drug = d,
                            allDrugs = allDrugs,
                            patient = patient,
                            isFavorite = favorites.contains(d.id),
                            personalNote = personalNotes[d.id] ?: "",
                            isDark = isDark,
                            onBack = { activeDrug = null },
                            onToggleFavorite = { favorites = repo.toggleFavorite(d.id) },
                            onUpdatePatient = { patient = it },
                            onOpenDrugById = { targetId ->
                                allDrugs.find { it.id == targetId }?.let { activeDrug = it }
                            },
                            onJumpToScore = { scoreName ->
                                activeDrug = null
                                activeProtocol = null
                                pendingScoreJump = scoreName
                                currentTab = 2
                            },
                            onSaveNote = { txt -> personalNotes = repo.savePersonalNote(d.id, txt) },
                            onApproveOnlineDrug = {
                                repo.approveOnlineDrug(d.id)
                                allDrugs = repo.getAllDrugs()
                                activeDrug = allDrugs.find { it.id == d.id }
                            },
                            onDeleteOnlineDrug = {
                                repo.deleteOnlineDrug(d.id)
                                allDrugs = repo.getAllDrugs()
                                activeDrug = null
                            }
                        )
                    }

                    activeProtocol != null -> {
                        val p = activeProtocol!!
                        ProtocolDetailScreen(
                            protocol = p,
                            allDrugs = allDrugs,
                            patient = patient,
                            isDark = isDark,
                            onBack = { activeProtocol = null },
                            onUpdatePatient = { patient = it },
                            onOpenDrugById = { targetId ->
                                allDrugs.find { it.id == targetId }?.let { activeDrug = it }
                            },
                            onApproveOnlineProtocol = {
                                repo.approveOnlineProtocol(p.id)
                                allProtocols = repo.getAllProtocols()
                                activeProtocol = allProtocols.find { it.id == p.id }
                            },
                            onDeleteOnlineProtocol = {
                                repo.deleteCustomProtocol(p.id)
                                allProtocols = repo.getAllProtocols()
                                activeProtocol = null
                            },
                            onRefetchOnlineProtocol = {
                                appScope.launch {
                                    DiseaseOnlineClient.fetchDiseaseOnline(p.name, geminiApiKey, groqApiKey).onSuccess { fresh ->
                                        repo.saveCustomProtocol(fresh)
                                        allProtocols = repo.getAllProtocols()
                                        activeProtocol = fresh
                                    }
                                }
                            }
                        )
                    }

                    currentTab == 0 -> {
                        DrugsHomeScreen(
                            drugs = allDrugs,
                            protocols = allProtocols,
                            favorites = favorites,
                            personalNotes = personalNotes,
                            recentKeys = recentKeys,
                            patient = patient,
                            isDark = isDark,
                            onUpdatePatient = { patient = it },
                            onOpenDrug = { recentKeys = repo.recordRecent("drug:${it.id}"); activeDrug = it },
                            onOpenProtocol = { recentKeys = repo.recordRecent("proto:${it.id}"); activeProtocol = it },
                            onJumpToScores = { scoreName ->
                                pendingScoreJump = scoreName
                                currentTab = 2
                            },
                            geminiApiKey = geminiApiKey,
                            groqApiKey = groqApiKey,
                            onOnlineDrugSaved = { fetched ->
                                repo.saveOnlineDrugPermanently(fetched)
                                allDrugs = repo.getAllDrugs()
                            },
                            onOnlineProtocolSaved = { fetched ->
                                repo.saveCustomProtocol(fetched)
                                allProtocols = repo.getAllProtocols()
                            }
                        )
                    }

                    currentTab == 1 -> {
                        ProtocolsListScreen(
                            protocols = allProtocols,
                            patient = patient,
                            geminiApiKey = geminiApiKey,
                            groqApiKey = groqApiKey,
                            isDark = isDark,
                            onUpdatePatient = { patient = it },
                            onOpenProtocol = { recentKeys = repo.recordRecent("proto:${it.id}"); activeProtocol = it },
                            onOnlineProtocolSaved = { fetched ->
                                repo.saveCustomProtocol(fetched)
                                allProtocols = repo.getAllProtocols()
                            }
                        )
                    }

                    currentTab == 2 -> {
                        ScoresScreen(
                            initialScoreQuery = pendingScoreJump,
                            patient = patient,
                            isDark = isDark,
                            onApplyPatient = { patient = it },
                            onConsumeInitialQuery = { pendingScoreJump = null }
                        )
                    }

                    else -> {
                        DripsFluidsScreen(
                            infusionDrugs = infusionDrugs,
                            fluidProtocols = repo.fluidProtocols,
                            vaccines = repo.vaccines,
                            interactions = repo.interactions,
                            patient = patient,
                            isDark = isDark,
                            onUpdatePatient = { patient = it },
                            onOpenDrug = { activeDrug = it }
                        )
                    }
                }
            }
        }

        // ==================== PERSONAL VAULT DIALOG (ADD CUSTOM + BACKUP/RESTORE) ====================
        if (showVaultDialog) {
            var mode by remember { mutableIntStateOf(0) } // 0=Add Drug, 1=Add Protocol, 2=Backup/Restore
            var name by remember { mutableStateOf("") }
            var field1 by remember { mutableStateOf("") }
            var field2 by remember { mutableStateOf("") }
            var field3 by remember { mutableStateOf("") }
            var statusMsg by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { showVaultDialog = false },
                title = { Text("My Personal Vault", fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Drug", "Protocol", "Backup", "AI Keys").forEachIndexed { idx, lbl ->
                                FilterChip(
                                    selected = mode == idx,
                                    onClick = { mode = idx; name = ""; field1 = ""; field2 = ""; field3 = ""; statusMsg = "" },
                                    label = { Text(lbl, fontSize = 11.5.sp) }
                                )
                            }
                        }

                        when (mode) {
                            0 -> {
                                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Drug Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = field1, onValueChange = { field1 = it }, label = { Text("Indian Brands (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = field2, onValueChange = { field2 = it }, label = { Text("Adult Dose & Indication") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = field3, onValueChange = { field3 = it }, label = { Text("Key Pearl / Contraindication") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (name.isNotBlank()) {
                                            val id = "custom_" + name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
                                            val d = Drug(
                                                id = id,
                                                name = name.trim(),
                                                drugClass = "My Custom Formulary",
                                                category = "Saved Online",
                                                indianBrands = field1.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                                mostCommonIndication = field2.trim(),
                                                indications = listOf(IndicationDose("Clinical Use", field2.trim().ifBlank { "Per hospital protocol" })),
                                                counselingPearl = field3.trim(),
                                                source = "My Hospital Vault",
                                                isVerified = true,
                                                isOnlineFetched = true
                                            )
                                            repo.saveOnlineDrugPermanently(d)
                                            allDrugs = repo.getAllDrugs()
                                            statusMsg = "Saved '${d.name}' permanently offline!"
                                            name = ""; field1 = ""; field2 = ""; field3 = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save Custom Drug Offline") }
                            }

                            1 -> {
                                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Disease / Condition Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = field1, onValueChange = { field1 = it }, label = { Text("1st-Line / Gold Standard Treatment") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = field2, onValueChange = { field2 = it }, label = { Text("Alternative / 2nd-Line") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = field3, onValueChange = { field3 = it }, label = { Text("Do NOT Give / Trap") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Button(
                                    onClick = {
                                        if (name.isNotBlank()) {
                                            val id = "custom_p_" + name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")
                                            val p = Protocol(
                                                id = id,
                                                name = name.trim(),
                                                category = "Daily OPD & Ward",
                                                source = "My Hospital Protocol",
                                                doNotGive = if (field3.isNotBlank()) listOf(field3.trim()) else emptyList(),
                                                firstLineAdult = field1.trim().ifBlank { "Per local protocol" },
                                                alternativeTreatment = field2.trim(),
                                                isVerified = true
                                            )
                                            repo.saveCustomProtocol(p)
                                            allProtocols = repo.getAllProtocols()
                                            statusMsg = "Saved '${p.name}' permanently offline!"
                                            name = ""; field1 = ""; field2 = ""; field3 = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Save Custom Protocol Offline") }
                            }

                            2 -> {
                                Text(
                                    "Copy your backup JSON to Google Keep / Drive, or paste a previous backup below to restore all saved drugs, custom protocols, favorites, and notes.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        val backup = repo.exportBackupJson()
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("MEDICA360 Backup", backup))
                                        statusMsg = "Backup copied to clipboard! Paste in Notes/Drive to keep safe."
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Copy Full Backup JSON") }

                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = field1,
                                    onValueChange = { field1 = it },
                                    label = { Text("Paste Backup JSON here to Restore") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        val res = repo.importBackupJson(field1)
                                        res.onSuccess { msg ->
                                            allDrugs = repo.getAllDrugs()
                                            allProtocols = repo.getAllProtocols()
                                            favorites = repo.getFavorites()
                                            personalNotes = repo.getPersonalNotes()
                                            statusMsg = msg
                                            field1 = ""
                                        }.onFailure { err ->
                                            statusMsg = err.message ?: "Restore failed."
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Restore Backup") }
                            }

                            else -> {
                                var gDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
                                var qDraft by remember(groqApiKey) { mutableStateOf(groqApiKey) }
                                var showKeys by remember { mutableStateOf(false) }
                                var testingKeys by remember { mutableStateOf(false) }
                                val vaultScope = rememberCoroutineScope()

                                Text(
                                    "Keys auto-save the moment you paste them (safe when switching to browser). Pulls official NIH + PubMed facts first, then formats with Gemini (auto-failover to Groq).",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = gDraft,
                                    onValueChange = {
                                        gDraft = it
                                        repo.setGeminiApiKey(it)
                                        geminiApiKey = repo.getGeminiApiKey()
                                    },
                                    label = { Text("Gemini API Key (AIza…)") },
                                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Get Free Gemini Key (Google AI Studio) ↗", fontSize = 11.5.sp) }

                                OutlinedTextField(
                                    value = qDraft,
                                    onValueChange = {
                                        qDraft = it
                                        repo.setGroqApiKey(it)
                                        groqApiKey = repo.getGroqApiKey()
                                    },
                                    label = { Text("Groq API Key (gsk_…)") },
                                    visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.groq.com/keys"))) }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Get Free Groq Key (Groq Console) ↗", fontSize = 11.5.sp) }

                                TextButton(onClick = { showKeys = !showKeys }) {
                                    Text(if (showKeys) "Hide Keys" else "Show Keys (Masked for Screenshots)", fontSize = 11.5.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            repo.setGeminiApiKey(gDraft)
                                            repo.setGroqApiKey(qDraft)
                                            geminiApiKey = repo.getGeminiApiKey()
                                            groqApiKey = repo.getGroqApiKey()
                                            statusMsg = "Saved! Gemini: ${if (geminiApiKey.isNotBlank()) "Active" else "Off"} · Groq: ${if (groqApiKey.isNotBlank()) "Active" else "Off"}"
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Save Keys", fontSize = 12.sp) }

                                    OutlinedButton(
                                        onClick = {
                                            testingKeys = true
                                            statusMsg = "Testing live keys…"
                                            vaultScope.launch {
                                                val gStatus = if (gDraft.isNotBlank()) {
                                                    DiseaseOnlineClient.testGeminiKey(gDraft).fold({ "Gemini OK" }, { "Gemini Fail (${it.message ?: "Err"})" })
                                                } else "Gemini Off"
                                                val qStatus = if (qDraft.isNotBlank()) {
                                                    DiseaseOnlineClient.testGroqKey(qDraft).fold({ "Groq OK" }, { "Groq Fail (${it.message ?: "Err"})" })
                                                } else "Groq Off"
                                                testingKeys = false
                                                statusMsg = "$gStatus  ·  $qStatus"
                                            }
                                        },
                                        enabled = !testingKeys,
                                        modifier = Modifier.weight(1f)
                                    ) { Text(if (testingKeys) "Testing…" else "Test Keys", fontSize = 12.sp) }
                                }

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(9.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("BUILT-IN FREE OFFICIAL SOURCES (NO KEY NEEDED)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text("• openFDA + NIH RxNorm (Typo-Free Drug Labels)", fontSize = 11.5.sp)
                                        Text("• NIH RxClass (1-Tap Same-Class Alternatives)", fontSize = 11.5.sp)
                                        Text("• NIH MedlinePlus (Diseases & Patient Handouts)", fontSize = 11.5.sp)
                                        Text("• Europe PMC / PubMed (49M+ Medical Papers)", fontSize = 11.5.sp)
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://stw.icmr.org.in/"))) }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Open Official ICMR Indian STWs ↗", fontSize = 11.5.sp) }
                            }
                        }

                        if (statusMsg.isNotBlank()) {
                            Text(statusMsg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showVaultDialog = false }) { Text("Close") }
                }
            )
        }
    }
}

package com.medica360.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.medica360.app.data.Drug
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
    var isDark by remember { mutableStateOf(repo.isDarkTheme()) }
    var currentTab by remember { mutableIntStateOf(0) } // 0=Drugs, 1=Treatments, 2=Scores, 3=Drips/Fluids
    var patient by remember { mutableStateOf(PatientContext()) }

    var allDrugs by remember { mutableStateOf(repo.getAllDrugs()) }
    var favorites by remember { mutableStateOf(repo.getFavorites()) }
    var personalNotes by remember { mutableStateOf(repo.getPersonalNotes()) }

    var activeDrug by remember { mutableStateOf<Drug?>(null) }
    var activeProtocol by remember { mutableStateOf<Protocol?>(null) }
    var pendingScoreJump by remember { mutableStateOf<String?>(null) }

    val infusionDrugs = remember(allDrugs) { allDrugs.filter { it.isInfusion } }

    BackHandler(enabled = activeDrug != null || activeProtocol != null) {
        if (activeDrug != null) {
            activeDrug = null
        } else if (activeProtocol != null) {
            activeProtocol = null
        }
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
                            onSaveNote = { txt ->
                                personalNotes = repo.savePersonalNote(d.id, txt)
                            },
                            onApproveOnlineDrug = {
                                repo.approveOnlineDrug(d.id)
                                allDrugs = repo.getAllDrugs()
                                activeDrug = allDrugs.find { it.id == d.id }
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
                            }
                        )
                    }

                    currentTab == 0 -> {
                        DrugsHomeScreen(
                            drugs = allDrugs,
                            protocols = repo.protocols,
                            favorites = favorites,
                            patient = patient,
                            isDark = isDark,
                            onUpdatePatient = { patient = it },
                            onOpenDrug = { activeDrug = it },
                            onOpenProtocol = { activeProtocol = it },
                            onJumpToScores = { scoreName ->
                                pendingScoreJump = scoreName
                                currentTab = 2
                            },
                            onOnlineDrugSaved = { fetched ->
                                repo.saveOnlineDrugPermanently(fetched)
                                allDrugs = repo.getAllDrugs()
                            }
                        )
                    }

                    currentTab == 1 -> {
                        ProtocolsListScreen(
                            protocols = repo.protocols,
                            patient = patient,
                            isDark = isDark,
                            onUpdatePatient = { patient = it },
                            onOpenProtocol = { activeProtocol = it }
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
    }
}

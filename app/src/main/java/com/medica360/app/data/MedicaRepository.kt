package com.medica360.app.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class MedicaRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val prefs = context.getSharedPreferences("medica360_prefs", Context.MODE_PRIVATE)
    private val savedOnlineDrugsFile = File(context.filesDir, "saved_online_drugs.json")
    private val personalNotesFile = File(context.filesDir, "personal_notes.json")

    private val builtInDrugs: List<Drug> by lazy { loadAssetList("medica360_drugs.json") }
    val protocols: List<Protocol> by lazy { loadAssetList("medica360_protocols.json") }
    val interactions: List<DrugInteraction> by lazy { loadAssetList("medica360_interactions.json") }
    val fluidProtocols: List<FluidProtocol> by lazy { loadAssetList("medica360_fluids.json") }
    val vaccines: List<VaccineEntry> by lazy { loadAssetList("medica360_vaccines.json") }

    private inline fun <reified T> loadAssetList(filename: String): List<T> {
        return try {
            val raw = context.assets.open(filename).bufferedReader().use { it.readText() }
            json.decodeFromString<List<T>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadSavedOnlineDrugs(): List<Drug> {
        if (!savedOnlineDrugsFile.exists()) return emptyList()
        return try {
            json.decodeFromString<List<Drug>>(savedOnlineDrugsFile.readText())
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getAllDrugs(): List<Drug> {
        val saved = loadSavedOnlineDrugs()
        val byId = LinkedHashMap<String, Drug>()
        builtInDrugs.forEach { byId[it.id] = it }
        saved.forEach { byId[it.id] = it }
        return byId.values.toList()
    }

    fun saveOnlineDrugPermanently(drug: Drug) {
        val current = loadSavedOnlineDrugs().toMutableList()
        current.removeAll { it.id == drug.id }
        current.add(0, drug)
        savedOnlineDrugsFile.writeText(json.encodeToString(current))
    }

    fun approveOnlineDrug(drugId: String) {
        val current = loadSavedOnlineDrugs().map {
            if (it.id == drugId) it.copy(isVerified = true, source = "Doctor-Approved (openFDA)") else it
        }
        savedOnlineDrugsFile.writeText(json.encodeToString(current))
    }

    fun getFavorites(): Set<String> = prefs.getStringSet("favorite_ids", setOf("ceftriaxone", "amox_clav", "paracetamol", "dobutamine", "noradrenaline", "doxycycline")) ?: emptySet()

    fun toggleFavorite(id: String): Set<String> {
        val next = getFavorites().toMutableSet()
        if (next.contains(id)) next.remove(id) else next.add(id)
        prefs.edit().putStringSet("favorite_ids", next).apply()
        return next
    }

    fun getPersonalNotes(): Map<String, String> {
        if (!personalNotesFile.exists()) return emptyMap()
        return try {
            json.decodeFromString<Map<String, String>>(personalNotesFile.readText())
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun savePersonalNote(itemId: String, note: String): Map<String, String> {
        val map = getPersonalNotes().toMutableMap()
        if (note.isBlank()) map.remove(itemId) else map[itemId] = note.trim()
        personalNotesFile.writeText(json.encodeToString(map))
        return map
    }

    fun isDarkTheme(): Boolean = prefs.getBoolean("amoled_dark", false)

    fun setDarkTheme(dark: Boolean) {
        prefs.edit().putBoolean("amoled_dark", dark).apply()
    }
}

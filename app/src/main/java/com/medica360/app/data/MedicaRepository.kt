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
    private val customProtocolsFile = File(context.filesDir, "custom_protocols.json")
    private val personalNotesFile = File(context.filesDir, "personal_notes.json")

    private val builtInDrugs: List<Drug> by lazy { loadAssetList("medica360_drugs.json") }
    private val builtInProtocols: List<Protocol> by lazy { loadAssetList("medica360_protocols.json") }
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
            if (it.id == drugId) it.copy(isVerified = true, source = "Doctor-Approved (Offline Vault)") else it
        }
        savedOnlineDrugsFile.writeText(json.encodeToString(current))
    }

    fun deleteOnlineDrug(drugId: String) {
        val current = loadSavedOnlineDrugs().filterNot { it.id == drugId }
        savedOnlineDrugsFile.writeText(json.encodeToString(current))
    }

    fun loadCustomProtocols(): List<Protocol> {
        if (!customProtocolsFile.exists()) return emptyList()
        return try {
            json.decodeFromString<List<Protocol>>(customProtocolsFile.readText())
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getAllProtocols(): List<Protocol> {
        val custom = loadCustomProtocols()
        val byId = LinkedHashMap<String, Protocol>()
        builtInProtocols.forEach { byId[it.id] = it }
        custom.forEach { byId[it.id] = it }
        return byId.values.toList()
    }

    fun saveCustomProtocol(protocol: Protocol) {
        val current = loadCustomProtocols().toMutableList()
        current.removeAll { it.id == protocol.id }
        current.add(0, protocol)
        customProtocolsFile.writeText(json.encodeToString(current))
    }

    fun getFavorites(): Set<String> = prefs.getStringSet(
        "favorite_ids",
        setOf("ceftriaxone", "amox_clav", "paracetamol", "dobutamine", "noradrenaline", "doxycycline")
    ) ?: emptySet()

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

    fun exportBackupJson(): String {
        val payload = BackupPayload(
            version = "2.3.0",
            savedDrugs = loadSavedOnlineDrugs(),
            customProtocols = loadCustomProtocols(),
            favorites = getFavorites().toList(),
            personalNotes = getPersonalNotes()
        )
        return json.encodeToString(payload)
    }

    fun importBackupJson(raw: String): Result<String> {
        return try {
            val payload = json.decodeFromString<BackupPayload>(raw)
            if (payload.savedDrugs.isNotEmpty()) {
                val merged = (loadSavedOnlineDrugs() + payload.savedDrugs).associateBy { it.id }.values.toList()
                savedOnlineDrugsFile.writeText(json.encodeToString(merged))
            }
            if (payload.customProtocols.isNotEmpty()) {
                val mergedP = (loadCustomProtocols() + payload.customProtocols).associateBy { it.id }.values.toList()
                customProtocolsFile.writeText(json.encodeToString(mergedP))
            }
            if (payload.favorites.isNotEmpty()) {
                val mergedF = getFavorites() + payload.favorites
                prefs.edit().putStringSet("favorite_ids", mergedF).apply()
            }
            if (payload.personalNotes.isNotEmpty()) {
                val mergedN = getPersonalNotes().toMutableMap().apply { putAll(payload.personalNotes) }
                personalNotesFile.writeText(json.encodeToString(mergedN))
            }
            Result.success("Restored ${payload.savedDrugs.size} drugs, ${payload.customProtocols.size} protocols, and ${payload.personalNotes.size} notes.")
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid backup JSON: ${e.message}"))
        }
    }

    // Recent 5 Lookups (stored as "drug:<id>" or "proto:<id>")
    fun getRecentKeys(): List<String> {
        val raw = prefs.getString("recent_keys", "") ?: ""
        return raw.split("|").filter { it.isNotBlank() }.take(5)
    }

    fun recordRecent(key: String): List<String> {
        val next = (listOf(key) + getRecentKeys().filter { it != key }).take(5)
        prefs.edit().putString("recent_keys", next.joinToString("|")).apply()
        return next
    }

    fun approveOnlineProtocol(protocolId: String) {
        val current = loadCustomProtocols().map {
            if (it.id == protocolId) it.copy(isVerified = true, source = "Doctor-Approved (Offline Vault)") else it
        }
        customProtocolsFile.writeText(json.encodeToString(current))
    }

    fun deleteCustomProtocol(protocolId: String) {
        val current = loadCustomProtocols().filterNot { it.id == protocolId }
        customProtocolsFile.writeText(json.encodeToString(current))
    }

    fun getGeminiApiKey(): String = prefs.getString("gemini_api_key", "") ?: ""
    fun setGeminiApiKey(key: String) { prefs.edit().putString("gemini_api_key", key.trim()).commit() }

    fun getGroqApiKey(): String = prefs.getString("groq_api_key", "") ?: ""
    fun setGroqApiKey(key: String) { prefs.edit().putString("groq_api_key", key.trim()).commit() }

    fun isDarkTheme(): Boolean = prefs.getBoolean("amoled_dark", false)

    fun setDarkTheme(dark: Boolean) {
        prefs.edit().putBoolean("amoled_dark", dark).apply()
    }
}

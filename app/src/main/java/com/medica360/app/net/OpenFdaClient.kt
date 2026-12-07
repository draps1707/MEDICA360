package com.medica360.app.net

import com.medica360.app.data.Drug
import com.medica360.app.data.HepaticBand
import com.medica360.app.data.IndicationDose
import com.medica360.app.data.PediatricDosing
import com.medica360.app.data.RenalBand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object OpenFdaClient {

    private val json = Json { ignoreUnknownKeys = true }

    private fun firstText(obj: JsonObject, key: String, maxChars: Int = 550): String {
        val arr = obj[key] as? JsonArray ?: return ""
        val raw = arr.firstOrNull()?.jsonPrimitive?.content ?: return ""
        val cleaned = raw.replace(Regex("\\s+"), " ").trim()
        return if (cleaned.length > maxChars) cleaned.take(maxChars).trimEnd() + "…" else cleaned
    }

    suspend fun fetchDrugLabelOnline(query: String): Result<Drug> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a drug name."))

        // Step 1: Silently fix typos & normalize via NIH RxNorm (zero API key)
        val rxNorm = ClinicalKnowledgeClient.normalizeDrugViaRxNorm(cleanQuery)
        val searchTerms = buildList {
            add(cleanQuery)
            if (rxNorm != null && !rxNorm.officialName.equals(cleanQuery, ignoreCase = true)) {
                add(rxNorm.officialName)
            }
        }

        val urls = buildList {
            for (term in searchTerms) {
                val encoded = URLEncoder.encode(term, "UTF-8")
                add("https://api.fda.gov/drug/label.json?search=openfda.generic_name:\"$encoded\"&limit=1")
                add("https://api.fda.gov/drug/label.json?search=openfda.brand_name:\"$encoded\"&limit=1")
                add("https://api.fda.gov/drug/label.json?search=openfda.substance_name:\"$encoded\"&limit=1")
            }
        }

        var lastError: Exception? = null
        for (endpoint in urls) {
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/json")
                }
                val code = conn.responseCode
                if (code == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    val root = json.parseToJsonElement(body).jsonObject
                    val results = root["results"]?.jsonArray
                    val item = results?.firstOrNull()?.jsonObject ?: continue

                    val openfda = item["openfda"]?.jsonObject
                    val genericName = openfda?.get("generic_name")?.jsonArray?.firstOrNull()?.jsonPrimitive?.content
                        ?.lowercase()?.replaceFirstChar { it.uppercase() }
                        ?: rxNorm?.officialName
                        ?: cleanQuery.replaceFirstChar { it.uppercase() }
                    val brandNames = openfda?.get("brand_name")?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.content }?.take(4) ?: emptyList()
                    val drugClass = openfda?.get("pharm_class_epc")?.jsonArray?.firstOrNull()?.jsonPrimitive?.content
                        ?: "FDA Official Label"

                    val indicationsText = firstText(item, "indications_and_usage", 500)
                    val dosageText = firstText(item, "dosage_and_administration", 700)
                    val pedText = firstText(item, "pediatric_use", 450)
                    val renalText = firstText(item, "use_in_specific_populations", 500)
                        .ifBlank { firstText(item, "dosage_and_administration", 350) }
                    val pregText = firstText(item, "pregnancy", 400)
                        .ifBlank { firstText(item, "pregnancy_or_breast_feeding", 400) }
                    val lactText = firstText(item, "lactation", 350)
                        .ifBlank { firstText(item, "nursing_mothers", 350) }
                    val gerText = firstText(item, "geriatric_use", 350)
                    val warnText = firstText(item, "boxed_warning", 400)
                        .ifBlank { firstText(item, "warnings_and_cautions", 400) }
                        .ifBlank { firstText(item, "warnings", 400) }

                    val id = "fda_" + genericName.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                    val srcLabel = if (rxNorm != null) "openFDA + NIH RxNorm (Saved Offline)" else "openFDA Official Label (Saved Offline)"

                    val drug = Drug(
                        id = id,
                        name = genericName,
                        drugClass = drugClass,
                        category = "Saved Online",
                        indianBrands = brandNames,
                        indianStrengths = listOf("Check local Indian pack strength"),
                        isInfusion = false,
                        indications = listOf(
                            IndicationDose(
                                indication = indicationsText.ifBlank { "Official FDA Indications" },
                                adultDose = dosageText.ifBlank { "Refer to official package insert." },
                                route = "Per Label"
                            )
                        ),
                        pediatric = if (pedText.isNotBlank()) PediatricDosing(ruleText = pedText) else null,
                        renalBands = listOf(
                            RenalBand(
                                band = "Label Guidance",
                                minCrCl = 0.0,
                                maxCrCl = 999.0,
                                status = "CAUTION",
                                guidance = renalText.ifBlank { "Verify renal dosing in official label." }
                            )
                        ),
                        hepaticBands = listOf(
                            HepaticBand(
                                childPugh = "A/B/C",
                                status = "CAUTION",
                                guidance = renalText.ifBlank { "Verify hepatic dosing in official label." }
                            )
                        ),
                        pregnancyStatus = "CAUTION",
                        pregnancyNote = pregText.ifBlank { "Check official pregnancy section before prescribing." },
                        lactationStatus = "CAUTION",
                        lactationNote = lactText.ifBlank { "Check official lactation section." },
                        geriatricNote = gerText,
                        bedsidePearls = if (warnText.isNotBlank()) listOf(warnText) else emptyList(),
                        source = srcLabel,
                        isVerified = false,
                        isOnlineFetched = true
                    )
                    return@withContext Result.success(drug)
                } else {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("No official FDA label found for '$cleanQuery'. Check spelling or try generic name."))
    }
}

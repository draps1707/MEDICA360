package com.medica360.app.net

import com.medica360.app.data.Protocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object DiseaseOnlineClient {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchDiseaseOnline(
        query: String,
        geminiApiKey: String = "",
        groqApiKey: String = ""
    ): Result<Protocol> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a disease or condition name."))

        // 1. Try Gemini first (strongest structured medical formatting)
        if (geminiApiKey.trim().isNotBlank()) {
            val gRes = fetchViaGemini(clean, geminiApiKey.trim())
            if (gRes.isSuccess) return@withContext gRes
        }
        // 2. Automatic Failover to Groq (ultra-fast Llama 3.3 70B)
        if (groqApiKey.trim().isNotBlank()) {
            val qRes = fetchViaGroq(clean, groqApiKey.trim())
            if (qRes.isSuccess) return@withContext qRes
        }

        // 2. Zero-Setup Free Fallback: NIH MedlinePlus Health Topics API -> Wikipedia Medical Summary API
        val nihRes = fetchViaMedlinePlus(clean)
        if (nihRes.isSuccess) return@withContext nihRes

        val wikiRes = fetchViaWikipedia(clean)
        if (wikiRes.isSuccess) return@withContext wikiRes

        Result.failure(IllegalStateException("Could not find '$clean' online. Check internet connection or spelling."))
    }

    private fun stripHtml(raw: String): String {
        return raw
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun fetchViaMedlinePlus(query: String): Result<Protocol> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://wsearch.nlm.nih.gov/ws/query?db=healthTopics&term=$encoded&retmax=1"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "MEDICA360/2.1.0")
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return Result.failure(IllegalStateException("MedlinePlus HTTP ${conn.responseCode}"))
            }
            val xml = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val titleMatch = Regex("""<content name="title">([\s\S]*?)</content>""").find(xml)
            val summaryMatch = Regex("""<content name="FullSummary">([\s\S]*?)</content>""").find(xml)
            val rawSummary = summaryMatch?.groupValues?.getOrNull(1)?.let { stripHtml(it) } ?: ""
            if (rawSummary.length < 40) return Result.failure(IllegalStateException("No MedlinePlus topic found"))

            val title = titleMatch?.groupValues?.getOrNull(1)?.let { stripHtml(it) }?.ifBlank { query } ?: query
            val id = "online_p_" + title.lowercase().replace(Regex("[^a-z0-9]+"), "_")

            Result.success(
                Protocol(
                    id = id,
                    name = title,
                    category = "Daily OPD & Ward",
                    source = "NIH MedlinePlus (Saved Offline)",
                    doNotGive = listOf("Online NIH summary — verify exact drug doses, renal/hepatic limits, and current Indian guidelines before prescribing."),
                    targets = listOf("Saved permanently offline on your phone. Add a free Gemini or Groq key in (+) Vault for structured 1st-line/2nd-line protocol formatting."),
                    firstLineAdult = rawSummary.take(1500),
                    isVerified = false,
                    isOnlineFetched = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchViaWikipedia(query: String): Result<Protocol> {
        return try {
            val encoded = URLEncoder.encode(query.replace(" ", "_"), "UTF-8")
            val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$encoded"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "MEDICA360/2.1.0 (Personal Medical Reference)")
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return Result.failure(IllegalStateException("Summary HTTP ${conn.responseCode}"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val obj = json.parseToJsonElement(body).jsonObject
            val title = obj["title"]?.jsonPrimitive?.content ?: query
            val extract = obj["extract"]?.jsonPrimitive?.content ?: ""
            if (extract.length < 40) return Result.failure(IllegalStateException("Empty summary"))

            val id = "online_p_" + title.lowercase().replace(Regex("[^a-z0-9]+"), "_")
            Result.success(
                Protocol(
                    id = id,
                    name = title,
                    category = "Daily OPD & Ward",
                    source = "Online Medical Summary (Saved Offline)",
                    doNotGive = listOf("Online summary — verify exact drug doses and current guidelines before prescribing."),
                    targets = listOf("Saved permanently offline. Add an optional free Gemini/Groq key in (+) Vault for full structured treatment regimens."),
                    firstLineAdult = extract,
                    isVerified = false,
                    isOnlineFetched = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildAiPrompt(query: String): String = """
        You are a senior Indian clinical professor creating a concise bedside protocol card for "$query".
        Return ONLY valid JSON (no markdown fences) with these exact keys:
        {
          "name": "Standard clinical name",
          "doNotGive": ["Critical trap 1", "Critical trap 2"],
          "targets": ["Key diagnostic/monitoring target 1", "Target 2"],
          "firstLineAdult": "Gold standard 1st-line adult treatment with exact doses and durations",
          "alternativeTreatment": "2nd-line / alternative treatment",
          "pregnancyRegimen": "Pregnancy-safe adjustments",
          "supportiveCare": ["Supportive pearl 1", "Follow-up pearl 2"]
        }
    """.trimIndent()

    private fun parseAiProtocolJson(rawText: String, query: String, provider: String): Result<Protocol> {
        return try {
            val cleaned = rawText.trim()
                .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start < 0 || end <= start) return Result.failure(IllegalStateException("Invalid AI JSON"))
            val obj = json.parseToJsonElement(cleaned.substring(start, end + 1)).jsonObject

            fun str(k: String) = obj[k]?.jsonPrimitive?.content?.trim() ?: ""
            fun listStr(k: String) = (obj[k] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.trim() }?.filter { it.isNotBlank() } ?: emptyList()

            val title = str("name").ifBlank { query.replaceFirstChar { it.uppercase() } }
            val id = "online_p_" + title.lowercase().replace(Regex("[^a-z0-9]+"), "_")
            Result.success(
                Protocol(
                    id = id,
                    name = title,
                    category = "Daily OPD & Ward",
                    source = "$provider Structured Draft (Saved Offline)",
                    doNotGive = listStr("doNotGive"),
                    targets = listStr("targets"),
                    firstLineAdult = str("firstLineAdult").ifBlank { "Verify treatment protocol." },
                    alternativeTreatment = str("alternativeTreatment"),
                    pregnancyRegimen = str("pregnancyRegimen"),
                    supportiveCare = listStr("supportiveCare"),
                    isVerified = false,
                    isOnlineFetched = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchViaGemini(query: String, apiKey: String): Result<Protocol> {
        return try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
            val reqBody = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", buildAiPrompt(query)) })
                        })
                    })
                })
            }.toString()
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10000
                readTimeout = 15000
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return Result.failure(IllegalStateException("Gemini HTTP ${conn.responseCode}"))
            }
            val resp = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val root = json.parseToJsonElement(resp).jsonObject
            val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("text")?.jsonPrimitive?.content ?: ""
            parseAiProtocolJson(text, query, "Gemini")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchViaGroq(query: String, apiKey: String): Result<Protocol> {
        return try {
            val url = "https://api.groq.com/openai/v1/chat/completions"
            val reqBody = buildJsonObject {
                put("model", "llama-3.3-70b-versatile")
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", buildAiPrompt(query))
                    })
                })
            }.toString()
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10000
                readTimeout = 15000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
            conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return Result.failure(IllegalStateException("Groq HTTP ${conn.responseCode}"))
            }
            val resp = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val root = json.parseToJsonElement(resp).jsonObject
            val text = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?.get("message")?.jsonObject
                ?.get("content")?.jsonPrimitive?.content ?: ""
            parseAiProtocolJson(text, query, "Groq")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

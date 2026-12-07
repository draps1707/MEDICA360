package com.medica360.app.net

import com.medica360.app.data.Protocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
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
    private const val USER_AGENT = "MEDICA360/2.2.1"

    // Future-proof model cascades (automatically tries next model if one is deprecated or rate-limited)
    private val geminiModels = listOf(
        "gemini-2.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.6-flash",
        "gemini-2.5-flash-lite"
    )

    private val groqModels = listOf(
        "openai/gpt-oss-120b",
        "meta-llama/llama-4-scout-17b-16e-instruct",
        "qwen/qwen3-32b",
        "llama-3.1-8b-instant"
    )

    suspend fun fetchDiseaseOnline(
        query: String,
        geminiApiKey: String = "",
        groqApiKey: String = ""
    ): Result<Protocol> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a disease or condition name."))

        val hasAi = geminiApiKey.trim().isNotBlank() || groqApiKey.trim().isNotBlank()

        // Open-Book Grounding: fetch real NIH MedlinePlus + Europe PMC / PubMed facts first
        val evidenceBrief = if (hasAi) ClinicalKnowledgeClient.fetchGroundedEvidenceBrief(clean) else ""

        // 1. Try Gemini cascade first
        if (geminiApiKey.trim().isNotBlank()) {
            val gRes = fetchViaGemini(clean, geminiApiKey.trim(), evidenceBrief)
            if (gRes.isSuccess) return@withContext gRes
        }
        // 2. Automatic Failover to Groq cascade
        if (groqApiKey.trim().isNotBlank()) {
            val qRes = fetchViaGroq(clean, groqApiKey.trim(), evidenceBrief)
            if (qRes.isSuccess) return@withContext qRes
        }

        // 3. Zero-Setup Free Fallback: NIH MedlinePlus Health Topics API -> Wikipedia Medical Summary API
        val nihRes = fetchViaMedlinePlus(clean)
        if (nihRes.isSuccess) return@withContext nihRes

        val wikiRes = fetchViaWikipedia(clean)
        if (wikiRes.isSuccess) return@withContext wikiRes

        Result.failure(IllegalStateException("Could not find '$clean' online. Check internet connection or spelling."))
    }

    suspend fun testGeminiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val k = apiKey.trim()
        if (k.isBlank()) return@withContext Result.failure(IllegalArgumentException("No key"))
        var lastCode = 0
        for (model in geminiModels) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${URLEncoder.encode(k, "UTF-8")}"
                val reqBody = buildJsonObject {
                    put("contents", buildJsonArray {
                        add(buildJsonObject {
                            put("parts", buildJsonArray {
                                add(buildJsonObject { put("text", "OK") })
                            })
                        })
                    })
                }.toString()
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                conn.disconnect()
                if (code == 200) return@withContext Result.success("Gemini OK")
                lastCode = code
                if (code == 400 || code == 401 || code == 403) {
                    return@withContext Result.failure(IllegalStateException("HTTP $code"))
                }
            } catch (e: Exception) {
                return@withContext Result.failure(IllegalStateException(e.javaClass.simpleName))
            }
        }
        Result.failure(IllegalStateException("HTTP $lastCode"))
    }

    suspend fun testGroqKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val k = apiKey.trim()
        if (k.isBlank()) return@withContext Result.failure(IllegalArgumentException("No key"))
        var lastCode = 0
        for (model in groqModels) {
            try {
                val url = "https://api.groq.com/openai/v1/chat/completions"
                val reqBody = buildJsonObject {
                    put("model", model)
                    put("max_tokens", 5)
                    put("messages", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", "OK")
                        })
                    })
                }.toString()
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $k")
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                conn.disconnect()
                if (code == 200) return@withContext Result.success("Groq OK")
                lastCode = code
                if (code == 401 || code == 403) {
                    return@withContext Result.failure(IllegalStateException("HTTP $code"))
                }
            } catch (e: Exception) {
                return@withContext Result.failure(IllegalStateException(e.javaClass.simpleName))
            }
        }
        Result.failure(IllegalStateException("HTTP $lastCode"))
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
                setRequestProperty("User-Agent", USER_AGENT)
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
                    targets = listOf("Saved permanently offline on your phone. Add a free Gemini or Groq key in (+) AI for Open-Book structured Indian protocols."),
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
                setRequestProperty("User-Agent", "$USER_AGENT (Personal Medical Reference)")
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
                    targets = listOf("Saved permanently offline. Add an optional free Gemini/Groq key in (+) AI for full structured treatment regimens."),
                    firstLineAdult = extract,
                    isVerified = false,
                    isOnlineFetched = true
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildAiPrompt(query: String, evidenceBrief: String): String {
        val groundingBlock = if (evidenceBrief.isNotBlank()) {
            "\n\nOFFICIAL NIH / PUBMED EVIDENCE BRIEF (ground your clinical facts in this):\n$evidenceBrief\n"
        } else ""
        return """
            You are a senior Indian clinical professor (DNB Family Medicine / MD Medicine) creating a concise bedside protocol card for "$query".
            Include practical Indian clinical nuances (ICMR/Indian guidelines and commonly available Indian drug options where relevant).$groundingBlock
            Return ONLY valid JSON (no markdown fences) with these exact keys:
            {
              "name": "Standard clinical name",
              "doNotGive": ["Critical trap 1", "Critical trap 2"],
              "targets": ["Key diagnostic/monitoring target 1", "Target 2"],
              "firstLineAdult": "Gold standard 1st-line adult treatment with exact doses, routes, and durations",
              "alternativeTreatment": "2nd-line / alternative treatment",
              "pregnancyRegimen": "Pregnancy-safe adjustments",
              "supportiveCare": ["Supportive pearl 1", "Follow-up & Indian OPD pearl 2"]
            }
        """.trimIndent()
    }

    private fun parseAiProtocolJson(rawText: String, query: String, provider: String, wasGrounded: Boolean): Result<Protocol> {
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
            val srcTag = if (wasGrounded) "$provider + NIH/PubMed Grounded (Saved Offline)" else "$provider Structured Draft (Saved Offline)"
            Result.success(
                Protocol(
                    id = id,
                    name = title,
                    category = "Daily OPD & Ward",
                    source = srcTag,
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

    private fun fetchViaGemini(query: String, apiKey: String, evidenceBrief: String): Result<Protocol> {
        var lastErr: Exception? = null
        val promptText = buildAiPrompt(query, evidenceBrief)
        val reqBody = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", promptText) })
                    })
                })
            })
        }.toString()

        for (model in geminiModels) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 10000
                    readTimeout = 18000
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code != 200) {
                    conn.disconnect()
                    lastErr = IllegalStateException("Gemini HTTP $code")
                    if (code == 401 || code == 403) break
                    continue
                }
                val resp = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val root = json.parseToJsonElement(resp).jsonObject
                val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content ?: ""
                val parsed = parseAiProtocolJson(text, query, "Gemini", evidenceBrief.isNotBlank())
                if (parsed.isSuccess) return parsed
                lastErr = IllegalStateException("Gemini parse failed")
            } catch (e: Exception) {
                lastErr = e
            }
        }
        return Result.failure(lastErr ?: IllegalStateException("Gemini unavailable"))
    }

    private fun fetchViaGroq(query: String, apiKey: String, evidenceBrief: String): Result<Protocol> {
        var lastErr: Exception? = null
        val promptText = buildAiPrompt(query, evidenceBrief)

        for (model in groqModels) {
            try {
                val url = "https://api.groq.com/openai/v1/chat/completions"
                val reqBody = buildJsonObject {
                    put("model", model)
                    put("messages", buildJsonArray {
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", promptText)
                        })
                    })
                }.toString()
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 10000
                    readTimeout = 18000
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $apiKey")
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code != 200) {
                    conn.disconnect()
                    lastErr = IllegalStateException("Groq HTTP $code")
                    if (code == 401 || code == 403) break
                    continue
                }
                val resp = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val root = json.parseToJsonElement(resp).jsonObject
                val text = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content ?: ""
                val parsed = parseAiProtocolJson(text, query, "Groq", evidenceBrief.isNotBlank())
                if (parsed.isSuccess) return parsed
                lastErr = IllegalStateException("Groq parse failed")
            } catch (e: Exception) {
                lastErr = e
            }
        }
        return Result.failure(lastErr ?: IllegalStateException("Groq unavailable"))
    }
}

package com.medica360.app.net

import com.medica360.app.data.Protocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
    private const val USER_AGENT = "MEDICA360/2.3.2"

    // Fast active model cascades
    private val groqModels = listOf(
        "llama-3.1-8b-instant",
        "meta-llama/llama-4-scout-17b-16e-instruct",
        "openai/gpt-oss-120b",
        "qwen/qwen3-32b"
    )

    private val geminiModels = listOf(
        "gemini-2.5-flash-lite",
        "gemini-2.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.6-flash"
    )

    fun looksLikeConditionOrSign(query: String): Boolean {
        val q = query.trim().lowercase()
        val words = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size >= 3) return true
        val clinicalHints = listOf(
            "syndrome", "disease", "sign", "spot", "triad", "reflex", "fever", "pain",
            "murmur", "rash", "shock", "failure", "poisoning", "overdose", "fracture",
            "palsy", "deficiency", "toxicity", "crisis", "attack", "bleed", "ulcer",
            "stone", "anemia", "anaemia", "diabetes", "asthma", "stroke", "sepsis",
            "vertigo", "jaundice", "edema", "oedema", "coma", "seizure", "infection",
            "cancer", "tumor", "tumour", "lesion", "rash", "cough", "dyspnea", "hernia"
        )
        if (clinicalHints.any { q.contains(it) }) return true
        val suffixes = listOf("itis", "osis", "pathy", "emia", "aemia", "oma", "algia", "uria", "rrhea", "rrhoea", "megaly")
        return words.any { w -> suffixes.any { s -> w.length > s.length + 2 && w.endsWith(s) } }
    }

    suspend fun fetchDiseaseOnline(
        query: String,
        geminiApiKey: String = "",
        groqApiKey: String = ""
    ): Result<Protocol> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a disease or clinical sign."))

        val hasGroq = groqApiKey.trim().isNotBlank()
        val hasGemini = geminiApiKey.trim().isNotBlank()

        // Fast Open-Book Grounding: cap NIH MedlinePlus lookup at 1.8s so slow networks NEVER stall!
        // (Full Europe PMC / PubMed papers remain 1-tap inside the card whenever you want them.)
        val evidenceBrief = if (hasGroq || hasGemini) {
            withTimeoutOrNull(1800L) {
                ClinicalKnowledgeClient.fetchPatientHandoutViaMedlinePlus(clean)
                    .getOrNull()?.let { "NIH MedlinePlus (${it.title}): ${it.summary.take(550)}" } ?: ""
            } ?: ""
        } else ""

        val aiReasons = mutableListOf<String>()
        // 1. Speed-First: Try Groq first (~0.7-1.5s ultra-fast inference!), auto-failover to Gemini
        if (hasGroq) {
            val qRes = fetchViaGroq(clean, groqApiKey.trim(), evidenceBrief)
            if (qRes.isSuccess) return@withContext qRes
            qRes.exceptionOrNull()?.message?.let { aiReasons.add(it) }
        }
        // 2. Gemini with JSON mode (~1.5-2.5s!)
        if (hasGemini) {
            val gRes = fetchViaGemini(clean, geminiApiKey.trim(), evidenceBrief)
            if (gRes.isSuccess) return@withContext gRes
            gRes.exceptionOrNull()?.message?.let { aiReasons.add(it) }
        }

        val srcSuffix = if (aiReasons.isNotEmpty()) " (${aiReasons.first()})" else ""

        // 3. Zero-Setup Free Fallback: NIH MedlinePlus -> Wikipedia Medical Summary
        val nihRes = fetchViaMedlinePlus(clean, srcSuffix)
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
                    put("generationConfig", buildJsonObject {
                        put("maxOutputTokens", 8)
                    })
                }.toString()
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 5000
                    readTimeout = 5000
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
                    connectTimeout = 5000
                    readTimeout = 5000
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
        val decoded = raw
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
        return decoded
            .replace(Regex("</p>|</li>|<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "• ")
            .replace(Regex("<[^>]+>"), "")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun fetchViaMedlinePlus(query: String, targetNote: String): Result<Protocol> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://wsearch.nlm.nih.gov/ws/query?db=healthTopics&term=$encoded&retmax=1"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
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
                    source = "NIH MedlinePlus$targetNote",
                    doNotGive = emptyList(),
                    targets = emptyList(),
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
                connectTimeout = 5000
                readTimeout = 5000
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
                    source = "Medical Summary",
                    doNotGive = emptyList(),
                    targets = emptyList(),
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
            "\nNIH BRIEF: $evidenceBrief\n"
        } else ""
        return """
            Senior Indian clinician creating a fast bedside card for "$query" (disease, syndrome, or clinical sign).$groundingBlock
            Return ONLY compact valid JSON (no markdown) with keys:
            {"name":"Clinical name","doNotGive":["Trap 1","Trap 2"],"targets":["Key DDx / diagnostic target 1","Target 2"],"firstLineAdult":"Concise 1st-line management / key causes with doses & Indian options","alternativeTreatment":"2nd-line / specialist escalation","pregnancyRegimen":"Pregnancy note","supportiveCare":["Bedside pearl 1","Follow-up pearl 2"]}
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
            val srcTag = if (wasGrounded) "$provider + NIH" else "$provider"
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
            put("generationConfig", buildJsonObject {
                put("maxOutputTokens", 1500)
                put("responseMimeType", "application/json")
                put("temperature", 0.2)
            })
        }.toString()

        for (model in geminiModels) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 5000
                    readTimeout = 9000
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
                    put("max_tokens", 1500)
                    put("response_format", buildJsonObject { put("type", "json_object") })
                    put("temperature", 0.2)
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
                    connectTimeout = 5000
                    readTimeout = 8000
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

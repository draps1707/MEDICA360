package com.medica360.app.net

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

data class RxNormMatch(
    val rxcui: String,
    val officialName: String
)

data class RxClassPeers(
    val drugName: String,
    val className: String,
    val peers: List<String>
)

data class EvidencePaper(
    val title: String,
    val journal: String,
    val year: String,
    val abstractSnippet: String,
    val url: String
)

data class PatientHandout(
    val title: String,
    val summary: String,
    val url: String
)

object ClinicalKnowledgeClient {

    private val json = Json { ignoreUnknownKeys = true }

    private fun httpGet(url: String, timeoutMs: Int = 7000): String? {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "MEDICA360/2.2.0 (Clinical Reference)")
            }
            val code = conn.responseCode
            if (code == 200) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                text
            } else {
                conn.disconnect()
                null
            }
        } catch (_: Exception) {
            null
        }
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

    /**
     * Uses NIH RxNorm (zero API key) to fix spelling typos and resolve official generic name + RxCUI.
     */
    suspend fun normalizeDrugViaRxNorm(query: String): RxNormMatch? = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 3) return@withContext null
        try {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val approxBody = httpGet("https://rxnav.nlm.nih.gov/REST/approximateTerm.json?term=$encoded&maxEntries=3", 6000)
                ?: return@withContext null
            val root = json.parseToJsonElement(approxBody).jsonObject
            val candidates = root["approximateGroup"]?.jsonObject?.get("candidate")?.jsonArray
                ?: return@withContext null
            val rxcui = candidates.firstOrNull()?.jsonObject?.get("rxcui")?.jsonPrimitive?.content
                ?: return@withContext null

            val propBody = httpGet("https://rxnav.nlm.nih.gov/REST/rxcui/$rxcui/properties.json", 6000)
                ?: return@withContext RxNormMatch(rxcui, clean)
            val propRoot = json.parseToJsonElement(propBody).jsonObject
            val official = propRoot["properties"]?.jsonObject?.get("name")?.jsonPrimitive?.content
                ?.substringBefore(" ")
                ?.lowercase()
                ?.replaceFirstChar { it.uppercase() }
                ?: clean
            RxNormMatch(rxcui = rxcui, officialName = official)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Uses NIH RxNorm + RxClass (zero API key) to fetch pharmacological class and sister drugs in the same class.
     */
    suspend fun fetchSameClassDrugsViaRxClass(drugName: String): Result<RxClassPeers> = withContext(Dispatchers.IO) {
        val clean = drugName.trim().substringBefore("(").substringBefore("/").trim()
        val match = normalizeDrugViaRxNorm(clean)
            ?: return@withContext Result.failure(IllegalStateException("Could not match '$clean' in NIH RxNorm."))

        try {
            val sources = listOf("ATC", "EPC")
            for (src in sources) {
                val classBody = httpGet("https://rxnav.nlm.nih.gov/REST/rxclass/class/byRxcui.json?rxcui=${match.rxcui}&relaSource=$src", 7000)
                    ?: continue
                val root = json.parseToJsonElement(classBody).jsonObject
                val list = root["rxclassDrugInfoList"]?.jsonObject?.get("rxclassDrugInfo")?.jsonArray
                    ?: continue
                val firstItem = list.firstOrNull()?.jsonObject?.get("rxclassMinConceptItem")?.jsonObject
                    ?: continue
                val classId = firstItem["classId"]?.jsonPrimitive?.content ?: continue
                val className = firstItem["className"]?.jsonPrimitive?.content ?: "Same Drug Class"

                val memUrl = "https://rxnav.nlm.nih.gov/REST/rxclass/classMembers.json?classId=${URLEncoder.encode(classId, "UTF-8")}&relaSource=$src"
                val memBody = httpGet(memUrl, 7000) ?: continue
                val memRoot = json.parseToJsonElement(memBody).jsonObject
                val members = memRoot["drugMemberGroup"]?.jsonObject?.get("drugMember")?.jsonArray
                    ?: continue

                val peers = members.mapNotNull { el ->
                    el.jsonObject["minConcept"]?.jsonObject?.get("name")?.jsonPrimitive?.content?.trim()
                }
                    .filter { it.isNotBlank() && !it.equals(match.officialName, ignoreCase = true) && !it.equals(clean, ignoreCase = true) }
                    .distinctBy { it.lowercase() }
                    .take(12)

                if (peers.isNotEmpty()) {
                    return@withContext Result.success(
                        RxClassPeers(
                            drugName = match.officialName,
                            className = className,
                            peers = peers
                        )
                    )
                }
            }
            Result.failure(IllegalStateException("No same-class alternatives returned by NIH RxClass for '${match.officialName}'."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Uses Europe PMC REST API (49M+ papers including PubMed & full-text open access, zero API key)
     * to fetch top peer-reviewed guideline/review papers.
     */
    suspend fun fetchEvidenceViaEuropePmc(query: String): Result<List<EvidencePaper>> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext Result.failure(IllegalArgumentException("Enter a medical topic."))

        val queriesToTry = listOf(
            "\"$clean\" AND (GUIDELINE OR \"SYSTEMATIC REVIEW\" OR \"CLINICAL PRACTICE\")",
            clean
        )

        for (qStr in queriesToTry) {
            val encoded = URLEncoder.encode(qStr, "UTF-8")
            val url = "https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=$encoded&format=json&resultType=core&pageSize=4&sort=CITED+desc"
            val body = httpGet(url, 8000) ?: continue
            try {
                val root = json.parseToJsonElement(body).jsonObject
                val arr = root["resultList"]?.jsonObject?.get("result")?.jsonArray ?: continue
                val papers = arr.mapNotNull { el ->
                    val obj = el as? JsonObject ?: return@mapNotNull null
                    val title = obj["title"]?.jsonPrimitive?.content?.let { stripHtml(it) }?.trim().orEmpty()
                    if (title.isBlank()) return@mapNotNull null
                    val journal = obj["journalInfo"]?.jsonObject?.get("journal")?.jsonObject?.get("title")?.jsonPrimitive?.content
                        ?: obj["journalTitle"]?.jsonPrimitive?.content
                        ?: "Peer-Reviewed Journal"
                    val year = obj["pubYear"]?.jsonPrimitive?.content ?: ""
                    val absRaw = obj["abstractText"]?.jsonPrimitive?.content?.let { stripHtml(it) }.orEmpty()
                    val snippet = if (absRaw.length > 320) absRaw.take(320).trimEnd() + "…" else absRaw
                    val pmid = obj["pmid"]?.jsonPrimitive?.content
                    val pmcid = obj["pmcid"]?.jsonPrimitive?.content
                    val paperUrl = when {
                        !pmid.isNullOrBlank() -> "https://pubmed.ncbi.nlm.nih.gov/$pmid/"
                        !pmcid.isNullOrBlank() -> "https://europepmc.org/article/PMC/$pmcid"
                        else -> "https://europepmc.org/search?query=${URLEncoder.encode(title, "UTF-8")}"
                    }
                    EvidencePaper(
                        title = title,
                        journal = journal,
                        year = year,
                        abstractSnippet = snippet,
                        url = paperUrl
                    )
                }.take(3)

                if (papers.isNotEmpty()) {
                    return@withContext Result.success(papers)
                }
            } catch (_: Exception) {
                continue
            }
        }
        Result.failure(IllegalStateException("No Europe PMC / PubMed articles found for '$clean'."))
    }

    /**
     * Uses NIH MedlinePlus Health Topics API (zero API key) to pull a patient-friendly counseling sheet.
     */
    suspend fun fetchPatientHandoutViaMedlinePlus(query: String): Result<PatientHandout> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext Result.failure(IllegalArgumentException("Enter a condition."))
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val url = "https://wsearch.nlm.nih.gov/ws/query?db=healthTopics&term=$encoded&retmax=1"
        val xml = httpGet(url, 8000)
            ?: return@withContext Result.failure(IllegalStateException("Could not reach NIH MedlinePlus."))

        val title = Regex("""<content name="title">([\s\S]*?)</content>""").find(xml)
            ?.groupValues?.getOrNull(1)?.let { stripHtml(it) }?.ifBlank { clean } ?: clean
        val summary = Regex("""<content name="FullSummary">([\s\S]*?)</content>""").find(xml)
            ?.groupValues?.getOrNull(1)?.let { stripHtml(it) }.orEmpty()
        val pageUrl = Regex("url=\"([^\"]+)\"").find(xml)?.groupValues?.getOrNull(1)
            ?: "https://medlineplus.gov/"

        if (summary.length < 40) {
            return@withContext Result.failure(IllegalStateException("No patient counseling sheet found in NIH MedlinePlus for '$clean'."))
        }

        Result.success(
            PatientHandout(
                title = title,
                summary = summary.take(1200),
                url = pageUrl
            )
        )
    }

    /**
     * Builds a short official evidence brief (NIH MedlinePlus + Europe PMC) to ground Gemini/Groq
     * in an "open-book" manner before formatting a bedside protocol card.
     */
    suspend fun fetchGroundedEvidenceBrief(query: String): String = withContext(Dispatchers.IO) {
        val parts = mutableListOf<String>()
        fetchPatientHandoutViaMedlinePlus(query).onSuccess { h ->
            parts.add("NIH MedlinePlus (${h.title}): ${h.summary.take(650)}")
        }
        fetchEvidenceViaEuropePmc(query).onSuccess { papers ->
            papers.take(2).forEach { p ->
                val line = buildString {
                    append("PubMed/EuropePMC (${p.year}, ${p.journal}): ${p.title}")
                    if (p.abstractSnippet.isNotBlank()) append(" — ${p.abstractSnippet.take(260)}")
                }
                parts.add(line)
            }
        }
        parts.joinToString("\n\n")
    }
}

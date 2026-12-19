package com.meditrack.app.data.remote

import android.net.Uri
import com.meditrack.app.domain.model.DoseLog
import com.meditrack.app.domain.model.DoseStatus
import com.meditrack.app.domain.model.Medicine
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class MedicalSourceLink(
    val title: String,
    val url: String,
    val provider: String
)

data class RagRetrievalResult(
    val patientContext: String,
    val medicalKnowledgeContext: String,
    val sources: List<MedicalSourceLink>
)

private data class ClinicalDoc(
    val id: String,
    val title: String,
    val keywords: Set<String>,
    val content: String,
    val source: MedicalSourceLink
)

@Singleton
class MedicalRagService @Inject constructor() {

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = HttpClient(Android) {
        install(HttpTimeout) {
            requestTimeoutMillis = 6_500
            connectTimeoutMillis = 3_500
            socketTimeoutMillis = 6_500
        }
    }

    private val localClinicalKb = listOf(
        ClinicalDoc(
            id = "missed_dose",
            title = "Missed Dose Safety Principles",
            keywords = setOf("missed", "forget", "forgot", "late", "skip", "skipped", "double", "dose", "timing"),
            content = "General clinical rule: take a missed dose as soon as remembered unless it is close to the next scheduled dose, in which case skip the missed dose and resume the regular schedule. Never double up doses unless explicitly directed by a clinician or label (especially critical for insulin, anticoagulants, beta-blockers, and seizure medicines).",
            source = MedicalSourceLink(
                title = "MedlinePlus: Taking Medicines Safely",
                url = "https://medlineplus.gov/medicines.html",
                provider = "NIH MedlinePlus"
            )
        ),
        ClinicalDoc(
            id = "food_timing",
            title = "Meal & Timing Guidance",
            keywords = setOf("food", "meal", "eat", "stomach", "empty", "morning", "night", "bedtime", "before", "after", "timing", "best", "time"),
            content = "Medicines irritating to the stomach (such as NSAIDs like ibuprofen, naproxen, or metformin/corticosteroids) are generally taken with or after food. Medicines requiring empty-stomach absorption (such as levothyroxine, alendronate, or many PPIs like omeprazole) are usually taken 30-60 minutes before breakfast with plain water.",
            source = MedicalSourceLink(
                title = "NHS Medicines A-Z",
                url = "https://www.nhs.uk/medicines/",
                provider = "NHS UK"
            )
        ),
        ClinicalDoc(
            id = "interactions",
            title = "Drug Interactions & Duplicate Ingredients",
            keywords = setOf("interaction", "interact", "together", "combine", "alcohol", "painkiller", "paracetamol", "acetaminophen", "ibuprofen", "side", "effect", "effects"),
            content = "Always check active ingredients to prevent accidental duplication (for example, multiple cold/flu products containing acetaminophen/paracetamol, max ~4,000 mg/day in healthy adults, lower in liver disease). Combining NSAIDs with anticoagulants or multiple blood-pressure agents requires clinician review.",
            source = MedicalSourceLink(
                title = "Drugs.com Interaction Checker",
                url = "https://www.drugs.com/drug_interactions.html",
                provider = "Drugs.com"
            )
        ),
        ClinicalDoc(
            id = "antibiotics",
            title = "Antibiotic Adherence & Course Completion",
            keywords = setOf("antibiotic", "antibiotics", "amoxicillin", "azithromycin", "course", "infection", "complete", "finish", "stop"),
            content = "Complete the full prescribed antibiotic course even if symptoms improve early, unless a prescriber instructs you to stop due to an adverse reaction. Stopping early increases relapse and antimicrobial resistance risk.",
            source = MedicalSourceLink(
                title = "WHO: Antimicrobial Resistance & Safe Use",
                url = "https://www.who.int/health-topics/antimicrobial-resistance",
                provider = "WHO"
            )
        ),
        ClinicalDoc(
            id = "storage_refill",
            title = "Medication Storage & Refill Continuity",
            keywords = setOf("refill", "stock", "expired", "expiry", "store", "storage", "heat", "humid", "buy", "running", "low"),
            content = "Store most tablets/capsules in a cool, dry place away from bathroom humidity and direct sunlight unless refrigeration is specified (e.g., unopened insulin pens). Keep 5-7 days of buffer stock for chronic daily therapies such as blood pressure, diabetes, thyroid, or cardiac medicines.",
            source = MedicalSourceLink(
                title = "FDA: Safe Disposal & Storage of Medicines",
                url = "https://www.fda.gov/drugs/safe-disposal-medicines/disposal-unused-medicines-what-you-should-know",
                provider = "U.S. FDA"
            )
        ),
        ClinicalDoc(
            id = "red_flags",
            title = "Urgent Reaction Warning Signs",
            keywords = setOf("allergy", "allergic", "rash", "swelling", "breathing", "chest", "pain", "dizzy", "faint", "bleeding", "emergency", "overdose"),
            content = "Seek urgent medical care or emergency services immediately for hives, lip/tongue/throat swelling, difficulty breathing, chest pain, fainting, severe bleeding, or suspected overdose.",
            source = MedicalSourceLink(
                title = "Mayo Clinic: Drugs & Supplements",
                url = "https://www.mayoclinic.org/drugs-supplements",
                provider = "Mayo Clinic"
            )
        )
    )

    suspend fun retrieveContext(
        query: String,
        medicines: List<Medicine>,
        doseLogs: List<DoseLog>,
        userName: String
    ): RagRetrievalResult = withContext(Dispatchers.IO) {
        val patientContext = buildPatientContext(medicines, doseLogs, userName)
        val matchedClinicalDocs = retrieveLocalClinicalDocs(query)
        val drugTerm = detectDrugTerm(query, medicines)

        val (openFdaChunk, openFdaSource, medlineChunks, medlineSources) = coroutineScope {
            val fdaDeferred = async<Pair<String?, MedicalSourceLink?>> {
                if (drugTerm != null) fetchOpenFdaLabel(drugTerm) else Pair(null, null)
            }
            val medlineDeferred = async<Pair<List<String>, List<MedicalSourceLink>>> {
                val searchTopic = drugTerm ?: extractQueryTopic(query)
                if (searchTopic != null) fetchMedlinePlusTopics(searchTopic) else Pair(emptyList(), emptyList())
            }
            val (fdaText, fdaLink) = fdaDeferred.await()
            val (mlTexts, mlLinks) = medlineDeferred.await()
            Quad(fdaText, fdaLink, mlTexts, mlLinks)
        }

        val kbBuilder = StringBuilder()
        if (!openFdaChunk.isNullOrBlank()) {
            kbBuilder.appendLine("[Verified FDA Drug Label - OpenFDA]")
            kbBuilder.appendLine(openFdaChunk)
            kbBuilder.appendLine()
        }
        if (medlineChunks.isNotEmpty()) {
            kbBuilder.appendLine("[Verified NIH MedlinePlus Health Topics]")
            medlineChunks.forEach { kbBuilder.appendLine("- $it") }
            kbBuilder.appendLine()
        }
        if (matchedClinicalDocs.isNotEmpty()) {
            kbBuilder.appendLine("[CarePulse Clinical Knowledge Base]")
            matchedClinicalDocs.forEach { doc ->
                kbBuilder.appendLine("- ${doc.title}: ${doc.content}")
            }
        }

        val sources = linkedMapOf<String, MedicalSourceLink>()
        openFdaSource?.let { sources[it.url] = it }
        medlineSources.forEach { sources[it.url] = it }
        matchedClinicalDocs.forEach { sources[it.source.url] = it.source }

        if (drugTerm != null) {
            val encodedDrug = Uri.encode(drugTerm)
            val dailyMedUrl = "https://dailymed.nlm.nih.gov/dailymed/search.cfm?query=$encodedDrug"
            sources.putIfAbsent(
                dailyMedUrl,
                MedicalSourceLink(
                    title = "DailyMed FDA Label: $drugTerm",
                    url = dailyMedUrl,
                    provider = "NIH DailyMed"
                )
            )
            val drugsComUrl = "https://www.drugs.com/search.php?searchterm=$encodedDrug"
            sources.putIfAbsent(
                drugsComUrl,
                MedicalSourceLink(
                    title = "Drugs.com Reference: $drugTerm",
                    url = drugsComUrl,
                    provider = "Drugs.com"
                )
            )
        }

        if (sources.isEmpty()) {
            sources["https://medlineplus.gov/druginformation.html"] = MedicalSourceLink(
                title = "MedlinePlus Drugs, Herbs & Supplements",
                url = "https://medlineplus.gov/druginformation.html",
                provider = "NIH MedlinePlus"
            )
            sources["https://www.fda.gov/drugs"] = MedicalSourceLink(
                title = "FDA Drug Information",
                url = "https://www.fda.gov/drugs",
                provider = "U.S. FDA"
            )
        }

        RagRetrievalResult(
            patientContext = patientContext,
            medicalKnowledgeContext = kbBuilder.toString().trim(),
            sources = sources.values.take(5)
        )
    }

    private fun buildPatientContext(
        medicines: List<Medicine>,
        doseLogs: List<DoseLog>,
        userName: String
    ): String {
        val zone = ZoneId.systemDefault()
        val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.getDefault())
        val timeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.getDefault())

        val sb = StringBuilder()
        sb.appendLine("Patient Name: ${userName.ifBlank { "Friend" }}")
        sb.appendLine("Current Local Date/Time: ${Instant.now().atZone(zone).format(timeFmt)}")
        sb.appendLine()
        sb.appendLine("Saved Medicines (${medicines.size}):")
        if (medicines.isEmpty()) {
            sb.appendLine("- None currently saved.")
        } else {
            medicines.forEach { med ->
                val startStr = Instant.ofEpochMilli(med.startDate).atZone(zone).format(dateFmt)
                val endStr = med.endDate?.let { Instant.ofEpochMilli(it).atZone(zone).format(dateFmt) } ?: "Ongoing"
                val statusTag = if (med.isActive) "Active" else "Inactive"
                val stockFlag = when {
                    med.remainingStock == 0 -> " [OUT OF STOCK]"
                    med.remainingStock <= med.refillThreshold -> " [LOW STOCK]"
                    else -> ""
                }
                sb.appendLine(
                    "- [id=${med.id}] ${med.name} | Dosage: ${med.dosage} | Freq: ${med.frequency.displayName} | " +
                        "Times: ${med.scheduledTimes.joinToString(", ")} | Stock: ${med.remainingStock}/${med.totalStock} " +
                        "(refill<=${med.refillThreshold})$stockFlag | $statusTag | Dates: $startStr to $endStr" +
                        (med.notes?.let { " | Notes: $it" } ?: "")
                )
            }
        }

        sb.appendLine()
        val sortedLogs = doseLogs.sortedByDescending { it.scheduledTime }
        val taken = sortedLogs.count { it.status == DoseStatus.TAKEN }
        val missed = sortedLogs.count { it.status == DoseStatus.MISSED }
        val pending = sortedLogs.count { it.status == DoseStatus.PENDING }
        sb.appendLine("Dose Log Summary (total=${sortedLogs.size}): Taken=$taken, Missed=$missed, Pending=$pending")
        sb.appendLine("Recent Dose Logs (most recent up to 25):")
        if (sortedLogs.isEmpty()) {
            sb.appendLine("- No dose logs recorded yet.")
        } else {
            sortedLogs.take(25).forEach { log ->
                val schedStr = Instant.ofEpochMilli(log.scheduledTime).atZone(zone).format(timeFmt)
                val loggedStr = log.loggedTime?.takeIf { it > 0L }
                    ?.let { Instant.ofEpochMilli(it).atZone(zone).format(timeFmt) }
                    ?: "-"
                sb.appendLine("- $schedStr | ${log.medicineName} | Status: ${log.status.name} | Logged at: $loggedStr")
            }
        }
        return sb.toString().trim()
    }

    private fun retrieveLocalClinicalDocs(query: String): List<ClinicalDoc> {
        val tokens = query.lowercase()
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.length > 2 }
            .toSet()

        val scored = localClinicalKb.map { doc ->
            val overlap = doc.keywords.count { kw -> kw in tokens || query.lowercase().contains(kw) }
            doc to overlap
        }.filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }

        return if (scored.isNotEmpty()) scored.take(3) else listOf(localClinicalKb.first(), localClinicalKb[1])
    }

    private fun detectDrugTerm(query: String, medicines: List<Medicine>): String? {
        val qLower = query.lowercase()
        medicines.firstOrNull { med ->
            val clean = med.name.trim().lowercase()
            clean.isNotBlank() && qLower.contains(clean)
        }?.let { return it.name.trim() }

        val stopwords = setOf(
            "what", "when", "where", "which", "about", "check", "show", "tell", "give", "with",
            "from", "have", "does", "should", "could", "would", "there", "these", "those", "take",
            "taken", "taking", "medicine", "medicines", "pill", "pills", "dose", "doses", "tablet",
            "tablets", "capsule", "capsules", "syrup", "drops", "daily", "twice", "once", "morning",
            "evening", "night", "today", "yesterday", "logs", "history", "refill", "stock", "please",
            "hello", "friend", "help", "carepulse", "health", "missed", "skip", "side", "effect",
            "effects", "interactions", "interaction", "safe", "safety", "before", "after", "food"
        )
        val candidates = query.split(Regex("""[^A-Za-z0-9-]+"""))
            .map { it.trim() }
            .filter { word ->
                word.length >= 4 &&
                    word.lowercase() !in stopwords &&
                    word.any { it.isLetter() }
            }
        return candidates.firstOrNull()
    }

    private fun extractQueryTopic(query: String): String? {
        val cleaned = query.replace(Regex("""[^\w\s-]"""), " ").trim()
        if (cleaned.length < 4) return null
        return cleaned.split(Regex("""\s+""")).take(4).joinToString(" ")
    }

    private suspend fun fetchOpenFdaLabel(drugTerm: String): Pair<String?, MedicalSourceLink?> {
        return runCatching<Pair<String?, MedicalSourceLink?>> {
            val cleanTerm = drugTerm.replace("\"", "").trim()
            val searchExpr = "openfda.brand_name:\"$cleanTerm\"+openfda.generic_name:\"$cleanTerm\""
            val response = client.get("https://api.fda.gov/drug/label.json") {
                parameter("search", searchExpr)
                parameter("limit", 1)
            }
            if (!response.status.isSuccess()) return@runCatching Pair(null, null)

            val root = jsonParser.parseToJsonElement(response.bodyAsText()).jsonObject
            val firstResult = (root["results"] as? JsonArray)?.firstOrNull() as? JsonObject
                ?: return@runCatching Pair(null, null)

            fun firstSnippet(key: String, maxLen: Int = 380): String? {
                val arr = firstResult[key] as? JsonArray ?: return null
                val raw = arr.firstOrNull()?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (raw.isBlank()) return null
                return raw.replace(Regex("""\s+"""), " ").take(maxLen)
            }

            val openFda = firstResult["openfda"] as? JsonObject
            val generic = (openFda?.get("generic_name") as? JsonArray)
                ?.firstOrNull()?.jsonPrimitive?.contentOrNull ?: cleanTerm
            val brand = (openFda?.get("brand_name") as? JsonArray)
                ?.firstOrNull()?.jsonPrimitive?.contentOrNull

            val parts = listOfNotNull(
                "Drug: $generic" + (brand?.let { " ($it)" } ?: ""),
                firstSnippet("indications_and_usage")?.let { "Uses: $it" },
                firstSnippet("dosage_and_administration")?.let { "Dosage Guidance: $it" },
                (firstSnippet("warnings_and_cautions") ?: firstSnippet("warnings"))?.let { "Warnings: $it" },
                firstSnippet("drug_interactions")?.let { "Interactions: $it" },
                firstSnippet("adverse_reactions")?.let { "Common Reactions: $it" }
            )
            if (parts.size <= 1) return@runCatching Pair(null, null)

            val encoded = Uri.encode(generic)
            val link = MedicalSourceLink(
                title = "FDA / DailyMed Label: $generic",
                url = "https://dailymed.nlm.nih.gov/dailymed/search.cfm?query=$encoded",
                provider = "OpenFDA / NIH"
            )
            Pair(parts.joinToString("\n"), link)
        }.getOrElse { Pair(null, null) }
    }

    private suspend fun fetchMedlinePlusTopics(topic: String): Pair<List<String>, List<MedicalSourceLink>> {
        return runCatching<Pair<List<String>, List<MedicalSourceLink>>> {
            val response = client.get("https://wsearch.nlm.nih.gov/ws/query") {
                parameter("db", "healthTopics")
                parameter("term", topic)
                parameter("retmax", 2)
            }
            if (!response.status.isSuccess()) return@runCatching Pair(emptyList(), emptyList())

            val xml = response.bodyAsText()
            val docRegex = Regex("""<document[^>]*url="([^"]+)"[^>]*>(.*?)</document>""", RegexOption.DOT_MATCHES_ALL)
            val titleRegex = Regex("""<content name="title">(.*?)</content>""", RegexOption.DOT_MATCHES_ALL)
            val summaryRegex = Regex("""<content name="FullSummary">(.*?)</content>""", RegexOption.DOT_MATCHES_ALL)

            val summaries = mutableListOf<String>()
            val links = mutableListOf<MedicalSourceLink>()

            docRegex.findAll(xml).take(2).forEach { match ->
                val url = match.groupValues[1].trim()
                val body = match.groupValues[2]
                val title = stripHtml(titleRegex.find(body)?.groupValues?.get(1).orEmpty()).ifBlank { "MedlinePlus Topic" }
                val summary = stripHtml(summaryRegex.find(body)?.groupValues?.get(1).orEmpty()).take(320)
                if (summary.isNotBlank()) {
                    summaries += "$title: $summary"
                }
                if (url.startsWith("http")) {
                    links += MedicalSourceLink(title = title, url = url, provider = "NIH MedlinePlus")
                }
            }
            Pair(summaries.toList(), links.toList())
        }.getOrElse { Pair(emptyList(), emptyList()) }
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("""<[^>]+>"""), " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace(Regex("""\s+"""), " ")
            .trim()
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

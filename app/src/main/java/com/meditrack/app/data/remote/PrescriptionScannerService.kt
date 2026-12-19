package com.meditrack.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.meditrack.app.domain.model.Frequency
import com.meditrack.app.domain.model.Medicine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

data class ScannedMedicineDraft(
    val localId: String = UUID.randomUUID().toString(),
    val name: String,
    val dosage: String,
    val frequency: Frequency,
    val scheduledTimes: List<String>,
    val totalStock: Int,
    val refillThreshold: Int = 5,
    val durationDays: Int = 14,
    val notes: String = "",
    val selected: Boolean = true
) {
    fun toMedicine(ownerEmail: String?, color: Int): Medicine {
        val cleanTimes = scheduledTimes
            .map { it.trim() }
            .filter { Regex("""^\d{2}:\d{2}$""").matches(it) }
            .ifEmpty { defaultTimesFor(frequency) }
        val safeStock = totalStock.coerceIn(1, 500)
        val safeThreshold = refillThreshold.coerceIn(1, safeStock)
        val safeDays = durationDays.coerceIn(1, 365)
        val startMillis = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val endMillis = startMillis + safeDays * 86_400_000L

        return Medicine(
            name = name.trim(),
            dosage = dosage.trim().ifBlank { "1 tablet" },
            frequency = frequency,
            scheduledTimes = cleanTimes,
            startDate = startMillis,
            endDate = endMillis,
            totalStock = safeStock,
            remainingStock = safeStock,
            refillThreshold = safeThreshold,
            notes = notes.trim().ifBlank { null },
            color = color,
            isActive = true,
            ownerEmail = ownerEmail?.trim()?.lowercase()?.ifBlank { null }
        )
    }
}

data class PrescriptionScanResult(
    val rawOcrText: String,
    val medicines: List<ScannedMedicineDraft>,
    val extractionMethod: String
)

@Singleton
class PrescriptionScannerService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val MAX_IMAGE_DIM = 1600

        private val RX_FORM_PREFIX_REGEX = Regex(
            """^\s*(?:\d+\s*[.)\-]\s*|[-•*]\s*)?(?:tab(?:let)?s?\.?|cap(?:sule)?s?\.?|syp\.?|syrup|susp(?:ension)?\.?|inj(?:ection)?\.?|drops?|oint(?:ment)?\.?|cream|gel|inhaler|spray|lotion)\b\.?\s*""",
            RegexOption.IGNORE_CASE
        )

        private val LEADING_BULLET_REGEX = Regex("""^\s*(?:\d+\s*[.)\-]\s*|[-•*]\s*)""")

        private val HEADER_NOISE_REGEX = Regex(
            """\b(?:dr\.?|doctor|mbbs|md|ms|clinic|hospital|medical\s+centre|pharmacy|chemist|reg\.?\s*no|license|tel|phone|mob|mobile|email|www\.|http|address|patient\s+name|age\s*:|sex\s*:|gender\s*:|weight\s*:|date\s*:|signature|follow\s+up|diagnosis|chief\s+complaint|bp\s*:|pulse\s*:|temp\s*:)\b""",
            RegexOption.IGNORE_CASE
        )

        private val DOSAGE_REGEX = Regex(
            """\b(\d+(?:\.\d+)?\s*(?:mg|mcg|ug|g|gm|ml|iu|%|tab(?:let)?s?|cap(?:sule)?s?|drops?|puffs?|tsp|tbsp))\b""",
            RegexOption.IGNORE_CASE
        )

        private val NUMERIC_REGIMEN_REGEX = Regex("""\b([012])\s*[-–/]\s*([012])\s*[-–/]\s*([012])(?:\s*[-–/]\s*([012]))?\b""")
        private val CODE_REGIMEN_REGEX = Regex(
            """\b(once\s+daily|twice\s+daily|thrice\s+daily|three\s+times\s+daily|four\s+times\s+daily|every\s+morning|every\s+night|at\s+bedtime|od|qd|q24h|hs|qhs|bd|bid|q12h|tds|tid|q8h|qid|q6h|sos|prn)\b""",
            RegexOption.IGNORE_CASE
        )

        private val DURATION_REGEX = Regex(
            """(?:for|x|×)\s*(\d{1,3})\s*(days?|d|weeks?|wks?|w|months?|mos?|m)\b|\b(\d{1,3})\s*(days?|weeks?|months?)\b""",
            RegexOption.IGNORE_CASE
        )

        private val EXPLICIT_QTY_REGEX = Regex(
            """(?:qty|quantity|total|strip|pack|units?|tablets?|capsules?)\s*[:\-]?\s*(\d{1,3})\b|#\s*(\d{1,3})\b""",
            RegexOption.IGNORE_CASE
        )

        private val CLOCK_TIME_REGEX = Regex("""\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)\b|\b([01]?\d|2[0-3]):([0-5]\d)\b""", RegexOption.IGNORE_CASE)

        private val NOTES_REGEX = Regex(
            """\b(after\s+(?:food|meal|meals|breakfast|lunch|dinner)|before\s+(?:food|meal|meals|breakfast|lunch|dinner)|with\s+(?:food|meal|meals|milk|water)|empty\s+stomach|bedtime|if\s+needed|when\s+required|for\s+(?:fever|pain|cough|allergy|infection)|pc|ac)\b""",
            RegexOption.IGNORE_CASE
        )

        private val COMMON_MEDICINE_LEXICON = setOf(
            "paracetamol", "acetaminophen", "dolo", "crocin", "calpol", "tylenol",
            "ibuprofen", "brufen", "advil", "diclofenac", "aceclofenac", "naproxen", "aspirin",
            "amoxicillin", "augmentin", "azithromycin", "azithral", "cefixime", "cefuroxime",
            "ciprofloxacin", "levofloxacin", "ofloxacin", "doxycycline", "metronidazole",
            "metformin", "glycomet", "glimepiride", "sitagliptin", "empagliflozin", "insulin",
            "atorvastatin", "rosuvastatin", "amlodipine", "telmisartan", "losartan", "enalapril",
            "metoprolol", "atenolol", "clopidogrel", "furosemide", "torsemide",
            "pantoprazole", "pan", "omeprazole", "rabeprazole", "esomeprazole", "famotidine",
            "ranitidine", "domperidone", "ondansetron", "emeset",
            "cetirizine", "levocetirizine", "fexofenadine", "loratadine", "montelukast", "montair",
            "salbutamol", "albuterol", "budesonide", "fluticasone", "ambroxol", "dextromethorphan",
            "levothyroxine", "thyronorm", "eltroxin",
            "vitamin", "cholecalciferol", "d3", "calcium", "shelcal", "zinc", "iron", "folic",
            "pregabalin", "gabapentin", "sertraline", "escitalopram", "alprazolam", "clonazepam",
            "prednisolone", "methylprednisolone", "defcort", "hydroxychloroquine"
        )
    }

    suspend fun scanPrescription(imageUri: Uri): Result<PrescriptionScanResult> =
        withContext(Dispatchers.IO) {
            var uprightBitmap: Bitmap? = null
            try {
                uprightBitmap = decodeUprightBitmap(imageUri)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Unable to read the selected prescription image.")
                    )

                // Main (1): On-device Google ML Kit Text Recognition
                val visionText = recognizeTextOnDevice(uprightBitmap)
                val reconstructedRows = reconstructSpatialRows(visionText)
                val rawOcr = reconstructedRows.joinToString("\n")
                    .ifBlank { visionText.text.trim() }

                if (rawOcr.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("No readable text was found in this image. Try a sharper, well-lit photo.")
                    )
                }

                // Stage 1: Spatial row-based structured extraction from ML Kit bounding-box rows
                val primaryMedicines = extractFromSpatialRows(reconstructedRows)

                // Fallback (2): On-device Clinical Rule & Lexicon Fallback Parser
                if (primaryMedicines.isNotEmpty()) {
                    Result.success(
                        PrescriptionScanResult(
                            rawOcrText = rawOcr,
                            medicines = primaryMedicines,
                            extractionMethod = "ML Kit Spatial OCR"
                        )
                    )
                } else {
                    val fallbackMedicines = extractWithClinicalLexiconFallback(visionText.text, reconstructedRows)
                    Result.success(
                        PrescriptionScanResult(
                            rawOcrText = rawOcr,
                            medicines = fallbackMedicines,
                            extractionMethod = if (fallbackMedicines.isNotEmpty()) {
                                "Clinical Lexicon Fallback"
                            } else {
                                "Raw OCR Only"
                            }
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                uprightBitmap?.recycle()
            }
        }

    private suspend fun recognizeTextOnDevice(bitmap: Bitmap): Text =
        suspendCancellableCoroutine { continuation ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            continuation.invokeOnCancellation {
                runCatching { recognizer.close() }
            }
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    runCatching { recognizer.close() }
                    if (continuation.isActive) continuation.resume(result)
                }
                .addOnFailureListener { error ->
                    runCatching { recognizer.close() }
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
        }

    private data class SpatialLine(
        val text: String,
        val left: Int,
        val centerY: Int,
        val height: Int
    )

    private fun reconstructSpatialRows(visionText: Text): List<String> {
        val allLines = visionText.textBlocks
            .flatMap { it.lines }
            .mapNotNull { line ->
                val txt = line.text.trim()
                val box = line.boundingBox
                if (txt.isBlank() || box == null) null
                else SpatialLine(
                    text = txt,
                    left = box.left,
                    centerY = (box.top + box.bottom) / 2,
                    height = (box.bottom - box.top).coerceAtLeast(12)
                )
            }
            .sortedBy { it.centerY }

        if (allLines.isEmpty()) return emptyList()

        val rows = mutableListOf<MutableList<SpatialLine>>()
        for (line in allLines) {
            val matchingRow = rows.lastOrNull()?.takeIf { currentRow ->
                val avgY = currentRow.map { it.centerY }.average()
                val avgH = currentRow.map { it.height }.average()
                abs(line.centerY - avgY) <= maxOf(16.0, avgH * 0.65)
            }
            if (matchingRow != null) {
                matchingRow.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }

        return rows.map { row ->
            row.sortedBy { it.left }.joinToString("  ") { it.text }.trim()
        }.filter { it.isNotBlank() }
    }

    private fun extractFromSpatialRows(rows: List<String>): List<ScannedMedicineDraft> {
        val drafts = mutableListOf<ScannedMedicineDraft>()
        val seenNames = mutableSetOf<String>()

        var i = 0
        while (i < rows.size) {
            val row = rows[i].trim()
            if (isLikelyHeaderNoise(row)) {
                i++
                continue
            }

            val hasPrefix = RX_FORM_PREFIX_REGEX.containsMatchIn(row)
            val hasDosage = DOSAGE_REGEX.containsMatchIn(row)
            val hasSchedule = NUMERIC_REGIMEN_REGEX.containsMatchIn(row) || CODE_REGIMEN_REGEX.containsMatchIn(row)
            val hasLexiconHit = containsKnownMedicine(row)

            if (hasPrefix || hasLexiconHit || (hasDosage && row.any { it.isLetter() })) {
                // Attach next continuation line if it only holds timing/duration/notes (no new medicine prefix/lexicon)
                val combined = StringBuilder(row)
                if (i + 1 < rows.size) {
                    val nextRow = rows[i + 1].trim()
                    val nextStartsNewMed = RX_FORM_PREFIX_REGEX.containsMatchIn(nextRow) ||
                        LEADING_BULLET_REGEX.containsMatchIn(nextRow) ||
                        containsKnownMedicine(nextRow)
                    val nextIsContinuation = !nextStartsNewMed &&
                        !isLikelyHeaderNoise(nextRow) &&
                        (NUMERIC_REGIMEN_REGEX.containsMatchIn(nextRow) ||
                            CODE_REGIMEN_REGEX.containsMatchIn(nextRow) ||
                            DURATION_REGEX.containsMatchIn(nextRow) ||
                            NOTES_REGEX.containsMatchIn(nextRow))
                    if (nextIsContinuation) {
                        combined.append(" ").append(nextRow)
                        i++
                    }
                }

                parseMedicineCandidate(combined.toString())?.let { draft ->
                    val key = draft.name.lowercase(Locale.ROOT)
                    if (seenNames.add(key)) {
                        drafts.add(draft)
                    }
                }
            } else if (hasSchedule && row.split(Regex("""\s+""")).size >= 2) {
                parseMedicineCandidate(row)?.let { draft ->
                    val key = draft.name.lowercase(Locale.ROOT)
                    if (seenNames.add(key)) {
                        drafts.add(draft)
                    }
                }
            }
            i++
        }
        return drafts
    }

    private fun extractWithClinicalLexiconFallback(
        rawFullText: String,
        rows: List<String>
    ): List<ScannedMedicineDraft> {
        val candidateLines = (rows + rawFullText.lines())
            .map { it.trim() }
            .filter { it.length >= 3 && !isLikelyHeaderNoise(it) }
            .distinct()

        val drafts = mutableListOf<ScannedMedicineDraft>()
        val seenNames = mutableSetOf<String>()

        // Pass A: Look for any line containing lexicon words, Rx forms, dosage, or regimen codes
        candidateLines.forEachIndexed { idx, line ->
            val windowText = if (idx + 1 < candidateLines.size && !containsKnownMedicine(candidateLines[idx + 1])) {
                "$line ${candidateLines[idx + 1]}"
            } else {
                line
            }

            if (containsKnownMedicine(line) ||
                RX_FORM_PREFIX_REGEX.containsMatchIn(line) ||
                DOSAGE_REGEX.containsMatchIn(line) ||
                NUMERIC_REGIMEN_REGEX.containsMatchIn(line)
            ) {
                parseMedicineCandidate(windowText)?.let { draft ->
                    val key = draft.name.lowercase(Locale.ROOT)
                    if (draft.name.length >= 3 && seenNames.add(key)) {
                        drafts.add(draft)
                    }
                }
            }
        }

        return drafts
    }

    private fun parseMedicineCandidate(line: String): ScannedMedicineDraft? {
        val rawLine = line.trim()
        if (rawLine.length < 3) return null

        val dosage = DOSAGE_REGEX.find(rawLine)?.groupValues?.get(1)
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?: "1 tablet"

        val (frequency, scheduledTimes) = extractFrequencyAndTimes(rawLine)
        val durationDays = extractDurationDays(rawLine)
        val explicitQty = extractExplicitQty(rawLine)
        val dosesPerDay = scheduledTimes.size.coerceAtLeast(1)
        val totalStock = (explicitQty ?: (durationDays * dosesPerDay)).coerceIn(1, 500)
        val refillThreshold = minOf(5, maxOf(1, totalStock / 4)).coerceIn(1, totalStock)
        val notes = NOTES_REGEX.findAll(rawLine)
            .map { it.value.trim() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .joinToString(", ")

        val cleanedName = extractMedicineName(rawLine) ?: return null
        return ScannedMedicineDraft(
            name = cleanedName,
            dosage = dosage,
            frequency = frequency,
            scheduledTimes = scheduledTimes,
            totalStock = totalStock,
            refillThreshold = refillThreshold,
            durationDays = durationDays,
            notes = notes
        )
    }

    private fun extractMedicineName(rawLine: String): String? {
        var working = rawLine
            .replace(RX_FORM_PREFIX_REGEX, " ")
            .replace(LEADING_BULLET_REGEX, " ")
            .replace(DOSAGE_REGEX, " ")
            .replace(NUMERIC_REGIMEN_REGEX, " ")
            .replace(CODE_REGIMEN_REGEX, " ")
            .replace(DURATION_REGEX, " ")
            .replace(EXPLICIT_QTY_REGEX, " ")
            .replace(CLOCK_TIME_REGEX, " ")
            .replace(NOTES_REGEX, " ")
            .replace(Regex("""\b(?:x|for|take|oral|po|daily|day|days|times|per|only|sos)\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""[^\w\s\-+&/]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Trim dangling trailing numbers/dashes
        working = working.trim('-', ' ', ':', ',', '.', '/')
        if (working.length < 3 || working.none { it.isLetter() }) return null

        // Avoid absurdly long non-medicine sentences
        val tokens = working.split(" ").filter { it.isNotBlank() }.take(4)
        val clean = tokens.joinToString(" ").trim()
        if (clean.length < 3) return null

        return clean.split(" ").joinToString(" ") { word ->
            if (word.all { it.isUpperCase() } && word.length <= 4) word
            else word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
        }
    }

    private fun extractFrequencyAndTimes(line: String): Pair<Frequency, List<String>> {
        val explicitTimes = CLOCK_TIME_REGEX.findAll(line).mapNotNull { match ->
            val h12 = match.groupValues[1].toIntOrNull()
            val m12 = match.groupValues[2].toIntOrNull() ?: 0
            val amPm = match.groupValues[3].lowercase(Locale.ROOT)
            val h24 = match.groupValues[4].toIntOrNull()
            val m24 = match.groupValues[5].toIntOrNull()

            when {
                h12 != null && amPm.isNotEmpty() -> {
                    val converted = when {
                        amPm == "pm" && h12 < 12 -> h12 + 12
                        amPm == "am" && h12 == 12 -> 0
                        else -> h12
                    }
                    "%02d:%02d".format(converted.coerceIn(0, 23), m12.coerceIn(0, 59))
                }
                h24 != null && m24 != null -> {
                    "%02d:%02d".format(h24.coerceIn(0, 23), m24.coerceIn(0, 59))
                }
                else -> null
            }
        }.distinct().toList()

        val numMatch = NUMERIC_REGIMEN_REGEX.find(line)
        if (numMatch != null) {
            val morning = numMatch.groupValues[1].toIntOrNull() ?: 0
            val noon = numMatch.groupValues[2].toIntOrNull() ?: 0
            val night = numMatch.groupValues[3].toIntOrNull() ?: 0
            val extra = numMatch.groupValues[4].toIntOrNull() ?: 0

            val slots = mutableListOf<String>()
            if (morning > 0) slots.add("08:00")
            if (noon > 0) slots.add("14:00")
            if (night > 0) slots.add("20:00")
            if (extra > 0) slots.add("22:00")

            val freq = when (slots.size) {
                1 -> Frequency.ONCE_DAILY
                2 -> Frequency.TWICE_DAILY
                3 -> Frequency.THREE_TIMES_DAILY
                else -> Frequency.CUSTOM
            }
            return freq to (explicitTimes.ifEmpty { slots.ifEmpty { listOf("08:00") } })
        }

        val code = CODE_REGIMEN_REGEX.find(line)?.value?.lowercase(Locale.ROOT)?.trim().orEmpty()
        return when {
            code.contains("twice") || code == "bd" || code == "bid" || code == "q12h" ->
                Frequency.TWICE_DAILY to explicitTimes.ifEmpty { listOf("08:00", "20:00") }

            code.contains("thrice") || code.contains("three") || code == "tds" || code == "tid" || code == "q8h" ->
                Frequency.THREE_TIMES_DAILY to explicitTimes.ifEmpty { listOf("08:00", "14:00", "20:00") }

            code.contains("four") || code == "qid" || code == "q6h" ->
                Frequency.CUSTOM to explicitTimes.ifEmpty { listOf("08:00", "13:00", "18:00", "22:00") }

            code == "hs" || code == "qhs" || code.contains("night") || code.contains("bedtime") ->
                Frequency.ONCE_DAILY to explicitTimes.ifEmpty { listOf("21:00") }

            code == "sos" || code == "prn" ->
                Frequency.CUSTOM to explicitTimes.ifEmpty { listOf("08:00") }

            explicitTimes.size >= 4 -> Frequency.CUSTOM to explicitTimes
            explicitTimes.size == 3 -> Frequency.THREE_TIMES_DAILY to explicitTimes
            explicitTimes.size == 2 -> Frequency.TWICE_DAILY to explicitTimes
            else -> Frequency.ONCE_DAILY to explicitTimes.ifEmpty { listOf("08:00") }
        }
    }

    private fun extractDurationDays(line: String): Int {
        val match = DURATION_REGEX.find(line) ?: return 14
        val num = (match.groupValues[1].ifBlank { match.groupValues[3] }).toIntOrNull() ?: return 14
        val unit = (match.groupValues[2].ifBlank { match.groupValues[4] }).lowercase(Locale.ROOT)
        val days = when {
            unit.startsWith("w") -> num * 7
            unit.startsWith("m") -> num * 30
            else -> num
        }
        return days.coerceIn(1, 365)
    }

    private fun extractExplicitQty(line: String): Int? {
        val match = EXPLICIT_QTY_REGEX.find(line) ?: return null
        val qty = (match.groupValues[1].ifBlank { match.groupValues[2] }).toIntOrNull() ?: return null
        return qty.coerceIn(1, 500)
    }

    private fun containsKnownMedicine(text: String): Boolean {
        val words = text.lowercase(Locale.ROOT).split(Regex("""[^a-z0-9]+"""))
        return words.any { it.length >= 3 && it in COMMON_MEDICINE_LEXICON }
    }

    private fun isLikelyHeaderNoise(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.equals("rx", ignoreCase = true) || trimmed.equals("r/x", ignoreCase = true)) return true
        if (Regex("""^\+?\d[\d\s\-()]{6,}$""").matches(trimmed)) return true
        if (HEADER_NOISE_REGEX.containsMatchIn(trimmed) && !containsKnownMedicine(trimmed) && !RX_FORM_PREFIX_REGEX.containsMatchIn(trimmed)) {
            return true
        }
        return false
    }

    private fun decodeUprightBitmap(uri: Uri): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = context.contentResolver.openInputStream(uri)
        if (boundsStream != null) {
            boundsStream.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
        }

        val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        if (maxSide > 0) {
            while (maxSide / sampleSize > MAX_IMAGE_DIM) {
                sampleSize *= 2
            }
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        var decodedViaImageDecoder = false
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > MAX_IMAGE_DIM && longest > 0) {
                        val scale = MAX_IMAGE_DIM.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.isMutableRequired = true
                }.also { decodedViaImageDecoder = true }
            }.getOrNull()
        } else {
            null
        } ?: return null

        if (decodedViaImageDecoder) {
            return rawBitmap
        }

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val rotationDegrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        return if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val rotated = Bitmap.createBitmap(
                rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
            )
            if (rotated !== rawBitmap) rawBitmap.recycle()
            rotated
        } else {
            rawBitmap
        }
    }
}

private fun defaultTimesFor(frequency: Frequency): List<String> = when (frequency) {
    Frequency.ONCE_DAILY -> listOf("08:00")
    Frequency.TWICE_DAILY -> listOf("08:00", "20:00")
    Frequency.THREE_TIMES_DAILY -> listOf("08:00", "14:00", "20:00")
    Frequency.CUSTOM -> listOf("08:00")
}

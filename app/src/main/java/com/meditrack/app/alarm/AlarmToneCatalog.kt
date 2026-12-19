package com.meditrack.app.alarm

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

data class AlarmToneNote(
    val freqHz: Double,
    val startSec: Double,
    val durationSec: Double,
    val harmonicMix: Double = 0.25,
    val decayRate: Double = 5.5
)

data class AlarmToneSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: String,
    val totalDurationSec: Double,
    val notes: List<AlarmToneNote>
)

object AlarmToneCatalog {
    const val DEFAULT_TONE_ID = "carepulse_chime"
    private const val SAMPLE_RATE = 22050

    val tones: List<AlarmToneSpec> = listOf(
        AlarmToneSpec(
            id = "carepulse_chime",
            name = "CarePulse Signature",
            subtitle = "Warm ascending wellness chime",
            category = "Balanced",
            totalDurationSec = 2.4,
            notes = listOf(
                AlarmToneNote(523.25, 0.00, 0.45, 0.30, 5.0), // C5
                AlarmToneNote(659.25, 0.20, 0.45, 0.30, 5.0), // E5
                AlarmToneNote(783.99, 0.40, 0.50, 0.30, 4.5), // G5
                AlarmToneNote(1046.50, 0.62, 0.90, 0.25, 3.5), // C6
                AlarmToneNote(783.99, 1.35, 0.45, 0.25, 5.0),
                AlarmToneNote(1046.50, 1.55, 0.80, 0.25, 3.5)
            )
        ),
        AlarmToneSpec(
            id = "morning_dew",
            name = "Morning Dew Harp",
            subtitle = "Soft uplifting morning arpeggio",
            category = "Gentle",
            totalDurationSec = 2.4,
            notes = listOf(
                AlarmToneNote(698.46, 0.00, 0.60, 0.20, 4.5), // F5
                AlarmToneNote(880.00, 0.22, 0.60, 0.20, 4.5), // A5
                AlarmToneNote(1046.50, 0.44, 0.65, 0.20, 4.0), // C6
                AlarmToneNote(1396.91, 0.68, 1.10, 0.15, 3.0) // F6
            )
        ),
        AlarmToneSpec(
            id = "crystal_bell",
            name = "Crystal Bell",
            subtitle = "Clear shimmering bell shimmer",
            category = "Balanced",
            totalDurationSec = 2.5,
            notes = listOf(
                AlarmToneNote(880.00, 0.00, 0.85, 0.45, 4.2),
                AlarmToneNote(1318.51, 0.35, 0.85, 0.40, 4.2),
                AlarmToneNote(1760.00, 0.72, 1.10, 0.35, 3.2),
                AlarmToneNote(1760.00, 1.45, 0.95, 0.35, 3.4)
            )
        ),
        AlarmToneSpec(
            id = "calm_marimba",
            name = "Calm Marimba",
            subtitle = "Mellow woody melodic groove",
            category = "Gentle",
            totalDurationSec = 2.3,
            notes = listOf(
                AlarmToneNote(392.00, 0.00, 0.32, 0.18, 8.0), // G4
                AlarmToneNote(493.88, 0.20, 0.32, 0.18, 8.0), // B4
                AlarmToneNote(587.33, 0.40, 0.32, 0.18, 8.0), // D5
                AlarmToneNote(783.99, 0.62, 0.50, 0.15, 6.0), // G5
                AlarmToneNote(587.33, 0.96, 0.35, 0.18, 7.5),
                AlarmToneNote(783.99, 1.20, 0.75, 0.15, 5.0)
            )
        ),
        AlarmToneSpec(
            id = "sunrise_pulse",
            name = "Sunrise Pulse",
            subtitle = "Warm rising chord wave",
            category = "Gentle",
            totalDurationSec = 2.5,
            notes = listOf(
                AlarmToneNote(587.33, 0.00, 0.95, 0.22, 3.0), // D5
                AlarmToneNote(739.99, 0.18, 0.95, 0.22, 3.0), // F#5
                AlarmToneNote(880.00, 0.36, 1.05, 0.22, 2.8), // A5
                AlarmToneNote(1174.66, 0.95, 1.20, 0.18, 2.5) // D6
            )
        ),
        AlarmToneSpec(
            id = "zen_bowl",
            name = "Zen Singing Bowl",
            subtitle = "Deep 432 Hz mindful meditation tone",
            category = "Gentle",
            totalDurationSec = 2.8,
            notes = listOf(
                AlarmToneNote(432.00, 0.00, 2.50, 0.35, 1.6),
                AlarmToneNote(648.00, 0.05, 2.30, 0.20, 2.0),
                AlarmToneNote(864.00, 0.95, 1.50, 0.18, 2.4)
            )
        ),
        AlarmToneSpec(
            id = "gentle_radar",
            name = "Gentle Radar",
            subtitle = "Modern soft rhythmic double-pulse",
            category = "Balanced",
            totalDurationSec = 2.3,
            notes = listOf(
                AlarmToneNote(783.99, 0.00, 0.26, 0.25, 7.5),
                AlarmToneNote(1046.50, 0.22, 0.36, 0.25, 6.5),
                AlarmToneNote(783.99, 0.90, 0.26, 0.25, 7.5),
                AlarmToneNote(1046.50, 1.12, 0.45, 0.25, 5.5)
            )
        ),
        AlarmToneSpec(
            id = "clinical_alert",
            name = "Clinical Priority",
            subtitle = "Crisp reliable two-tone reminder",
            category = "Priority",
            totalDurationSec = 2.2,
            notes = listOf(
                AlarmToneNote(987.77, 0.00, 0.28, 0.35, 6.0), // B5
                AlarmToneNote(1318.51, 0.24, 0.42, 0.35, 5.0), // E6
                AlarmToneNote(987.77, 0.90, 0.28, 0.35, 6.0),
                AlarmToneNote(1318.51, 1.14, 0.55, 0.35, 4.5)
            )
        ),
        AlarmToneSpec(
            id = "vital_chime",
            name = "Vitality Spark",
            subtitle = "Bright upbeat major-7th melody",
            category = "Balanced",
            totalDurationSec = 2.4,
            notes = listOf(
                AlarmToneNote(523.25, 0.00, 0.34, 0.28, 6.0), // C5
                AlarmToneNote(659.25, 0.16, 0.34, 0.28, 6.0), // E5
                AlarmToneNote(783.99, 0.32, 0.34, 0.28, 6.0), // G5
                AlarmToneNote(987.77, 0.48, 0.45, 0.28, 5.0), // B5
                AlarmToneNote(1046.50, 0.72, 0.95, 0.25, 3.5) // C6
            )
        ),
        AlarmToneSpec(
            id = "urgent_beacon",
            name = "Urgent Dose Beacon",
            subtitle = "High-clarity triple alert for critical meds",
            category = "Priority",
            totalDurationSec = 2.3,
            notes = listOf(
                AlarmToneNote(1046.50, 0.00, 0.24, 0.40, 6.0),
                AlarmToneNote(1396.91, 0.22, 0.24, 0.40, 6.0),
                AlarmToneNote(1567.98, 0.44, 0.40, 0.40, 5.0),
                AlarmToneNote(1046.50, 1.05, 0.24, 0.40, 6.0),
                AlarmToneNote(1396.91, 1.27, 0.24, 0.40, 6.0),
                AlarmToneNote(1567.98, 1.49, 0.55, 0.40, 4.5)
            )
        )
    )

    fun findById(id: String?): AlarmToneSpec =
        tones.firstOrNull { it.id == id } ?: tones.first()

    fun ensureToneWavFile(context: Context, toneId: String?): File {
        val spec = findById(toneId)
        val dir = File(context.filesDir, "alarm_tones").apply { mkdirs() }
        val file = File(dir, "tone_${spec.id}.wav")
        if (!file.exists() || file.length() < 1024L) {
            val wavBytes = synthesizeWavBytes(spec)
            FileOutputStream(file).use { it.write(wavBytes) }
        }
        return file
    }

    private fun synthesizeWavBytes(spec: AlarmToneSpec): ByteArray {
        val totalSamples = (spec.totalDurationSec * SAMPLE_RATE).toInt().coerceAtLeast(SAMPLE_RATE)
        val mixBuffer = DoubleArray(totalSamples)

        for (note in spec.notes) {
            val startIdx = (note.startSec * SAMPLE_RATE).toInt().coerceIn(0, totalSamples - 1)
            val noteSamples = (note.durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val endIdx = min(totalSamples, startIdx + noteSamples)
            val attackSamples = min(noteSamples / 6, (0.018 * SAMPLE_RATE).toInt().coerceAtLeast(1))

            for (i in startIdx until endIdx) {
                val rel = i - startIdx
                val t = rel.toDouble() / SAMPLE_RATE
                val attack = if (rel < attackSamples) rel.toDouble() / attackSamples else 1.0
                val releaseTail = if (endIdx - i < attackSamples) (endIdx - i).toDouble() / attackSamples else 1.0
                val envelope = attack * releaseTail * exp(-note.decayRate * t)

                val fundamental = sin(2.0 * PI * note.freqHz * t)
                val harmonic = sin(2.0 * PI * (note.freqHz * 2.0) * t) * note.harmonicMix
                mixBuffer[i] += (fundamental + harmonic) * envelope * 0.45
            }
        }

        val maxAbs = mixBuffer.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1.0) ?: 1.0
        val scale = 28000.0 / maxAbs

        val dataSize = totalSamples * 2
        val out = ByteArrayOutputStream(44 + dataSize)

        // WAV Header (44 bytes, 16-bit mono PCM)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, 36 + dataSize)
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, 16) // PCM chunk size
        writeShortLE(out, 1) // AudioFormat = PCM
        writeShortLE(out, 1) // NumChannels = 1 (Mono)
        writeIntLE(out, SAMPLE_RATE)
        writeIntLE(out, SAMPLE_RATE * 2) // ByteRate
        writeShortLE(out, 2) // BlockAlign
        writeShortLE(out, 16) // BitsPerSample
        out.write("data".toByteArray(Charsets.US_ASCII))
        writeIntLE(out, dataSize)

        for (sampleVal in mixBuffer) {
            val pcm = (sampleVal * scale).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            writeShortLE(out, pcm)
        }
        return out.toByteArray()
    }

    private fun writeIntLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun writeShortLE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}

package nl.documind.app.ai

import android.Manifest
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Ingesproken vraag (6.6): opnemen met de microfoon, alleen in het werkgeheugen, en door het model laten uitschrijven.
 * Meteen laten beantwoorden kan ook, maar gaf slechte antwoorden (gemeten 12-12-2026); uitgeschreven kun je de vraag nakijken.
 */
object Spraak {
    /** Opdracht uit de Gemma-documentatie van Google; met een eigen opdracht in het Nederlands verstond het model de zinnen slechter. */
    const val OPDRACHT = "Transcribe the following speech segment in its original language. " +
        "Follow these specific instructions for formatting the answer:\n" +
        "* Only output the transcription, with no newlines.\n" +
        "* When transcribing numbers, write the digits, i.e. write 1.7 and not one point seven, and write 3 instead of three."

    /** Het model neemt hoogstens 30 seconden geluid aan. */
    const val MAX_SECONDEN = 29
    /** Het model wil 16.000 metingen per seconde, één kanaal. */
    const val PER_SECONDE = 16_000
    /** Gemiddelde luidheid (RMS) per 0,1 s; gemeten met stemmen op de achtergrond: 300 tot 800. */
    private const val STIL = 300

    /** Neemt op tot [stop] `true` geeft of de tijd om is. Annuleren gooit de opname weg. [geenMicrofoon] = melding als het niet lukt. */
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    suspend fun neemOp(geenMicrofoon: String, stop: () -> Boolean, onSeconde: (Int) -> Unit): ShortArray = withContext(Dispatchers.IO) {
        val buffer = maxOf(AudioRecord.getMinBufferSize(PER_SECONDE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), PER_SECONDE)
        val recorder = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, PER_SECONDE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, buffer)
        try {
            check(recorder.state == AudioRecord.STATE_INITIALIZED) { geenMicrofoon }
            recorder.startRecording()
            val alles = ShortArray(MAX_SECONDEN * PER_SECONDE)
            var n = 0
            while (n < alles.size && !stop()) {
                ensureActive()
                val gelezen = recorder.read(alles, n, minOf(PER_SECONDE / 10, alles.size - n))
                check(gelezen > 0) { geenMicrofoon }
                n += gelezen
                onSeconde(n / PER_SECONDE)
            }
            alles.copyOf(n)
        } finally {
            recorder.release()
        }
    }

    /**
     * Niets gezegd (minder dan 0,3 s geluid; een tikje telt niet)? Dan niet naar het model: dat verzint anders een zin.
     * shortcut: praten of een tv op de achtergrond telt ook als geluid; pas iets aan doen als dat in de praktijk stoort.
     */
    fun isStil(pcm: ShortArray): Boolean {
        val stap = PER_SECONDE / 10
        return (0 until pcm.size / stap).count { v ->
            sqrt((v * stap until (v + 1) * stap).sumOf { pcm[it].toDouble() * pcm[it] } / stap) > STIL
        } < 3
    }

    /** De opname als WAV-bestand (kop van 44 bytes + de metingen). */
    fun wav(pcm: ShortArray): ByteArray {
        val bytes = pcm.size * 2
        return ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVEfmt ".toByteArray()).putInt(16)
            putShort(1).putShort(1).putInt(PER_SECONDE).putInt(PER_SECONDE * 2).putShort(2).putShort(16)
            put("data".toByteArray()).putInt(bytes)
            pcm.forEach { putShort(it) }
        }.array()
    }
}

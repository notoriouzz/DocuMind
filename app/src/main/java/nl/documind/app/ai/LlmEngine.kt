package nl.documind.app.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Hoe het met het AI-model staat. */
enum class ModelStand {
    /** Er is geen modelbestand geïmporteerd. */
    GEEN_MODEL,
    /** Bestand is er, maar nog niet in het geheugen geladen (gebeurt bij het eerste gebruik). */
    NIET_GELADEN,
    LADEN,
    KLAAR,
    /** Laden mislukt; zie [ModelToestand.fout]. */
    FOUT,
}

data class ModelToestand(
    val stand: ModelStand = ModelStand.GEEN_MODEL,
    /** "GPU" of "CPU": waar het model op rekent (als het geladen is). */
    val rekenaar: String? = null,
    val laadtijdMs: Long? = null,
    val fout: String? = null,
)

/** Eén bericht uit een eerder deel van het gesprek. */
data class ChatBericht(val vanGebruiker: Boolean, val tekst: String)

/**
 * Gemeenschappelijke ingang voor een taalmodel.
 *
 * De rest van de app praat alleen met deze interface, nooit direct met LiteRT-LM.
 * Zo kan de app ook zonder model werken ([NoModelEngine]) en kunnen we later
 * een ander model of een andere engine kiezen zonder de schermen aan te passen.
 */
interface LlmEngine {
    val toestand: StateFlow<ModelToestand>

    /** `true` als er een modelbestand is (geladen wordt het vanzelf bij het eerste gebruik). */
    val isBeschikbaar: Boolean get() = toestand.value.stand != ModelStand.GEEN_MODEL

    /** Korte uitleg voor de gebruiker als [isBeschikbaar] `false` is. */
    val redenNietBeschikbaar: String?

    /** Laadt het model in het geheugen (duurt enkele seconden). Geeft `true` als het gelukt is. */
    suspend fun laad(): Boolean

    /** Haalt het model uit het geheugen (geeft ± 1–2 GB vrij). */
    suspend fun ontlaad()

    /**
     * Antwoord op [vraag], in stukjes zodra het model ze schrijft.
     * [systeem] = vaste instructie (bijv. "antwoord in het Nederlands"), [eerder] = het gesprek tot nu toe,
     * [temperatuur] = hoe vrij het model formuleert (0 = zo letterlijk/voorspelbaar mogelijk, 1 = creatief).
     * Antwoorden gaan om de beurt: is het model nog bezig (bijv. met een samenvatting), dan wacht de vraag.
     * [patroon] = reguliere expressie waar het antwoord altijd aan voldoet (behalve als het te lang wordt: dan is het afgekapt).
     * Geen JSON: gemeten 12-12-2026 schrijft het model daar soms honderden lege regels in (KaartjesKwaliteitTest).
     * [beeld] = afbeelding (JPEG) en [geluid] = opname (WAV) die bij de vraag horen; het model laadt daarvoor een extra deel
     * (± 5 s en ± 700 MB, gemeten 12-12-2026), dus alleen meegeven als het nodig is.
     * Stoppen = het verzamelen van de Flow annuleren.
     */
    fun antwoord(vraag: String, systeem: String? = null, eerder: List<ChatBericht> = emptyList(), temperatuur: Double = 0.6, patroon: String? = null,
        beeld: ByteArray? = null, geluid: ByteArray? = null): Flow<String>

    /** Opnieuw kijken of er een modelbestand is (na importeren of verwijderen). */
    suspend fun modelGewijzigd()
}

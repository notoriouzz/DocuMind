package nl.documind.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Keuze voor licht/donker. */
enum class ThemaKeuze { SYSTEEM, LICHT, DONKER }

/** Volgorde van de documentenlijst. */
enum class Sortering { NIEUWSTE, TITEL, LAATST_GEOPEND }

/** Hoe de documentenlijst eruitziet: regels met de gegevens onder de titel, of een lijst met kolommen. */
enum class Lijstvorm { REGELS, LIJST }

/** Kleur van de pagina's in de viewer (leesmodus). */
enum class LeesKleur { NORMAAL, BEIGE, NACHT }

/** Welke stem een taal voorleest: [naam] van het voorleesprogramma (pakketnaam) [programma]. Zonder programma kiest de app zelf. */
data class StemKeuze(val taal: String, val programma: String = "", val naam: String = "")

data class Instellingen(
    val thema: ThemaKeuze = ThemaKeuze.SYSTEEM,
    val sortering: Sortering = Sortering.NIEUWSTE,
    val lijstvorm: Lijstvorm = Lijstvorm.REGELS,
    val leesKleur: LeesKleur = LeesKleur.NORMAAL,
    /** Viewer toont alleen de tekst i.p.v. de PDF-pagina's. */
    val tekstWeergave: Boolean = false,
    /** Lettergrootte in de tekstweergave (sp). */
    val tekstGrootte: Int = 18,
    /** De kaart "Verder lezen" toont alleen een document dat na dit moment (ms) geopend is. */
    val verderLezenVanaf: Long = 0,
)

// Eén DataStore-bestand per app (instellingen.preferences_pb in de app-privé map).
private val Context.instellingenStore: DataStore<Preferences> by preferencesDataStore(name = "instellingen")

/**
 * Instellingen van de gebruiker, bewaard met DataStore.
 * DataStore is de moderne vervanger van SharedPreferences: veilig bij gelijktijdig gebruik en met Flow.
 */
class InstellingenRepository(private val context: Context) {

    private object Sleutels {
        val THEMA = stringPreferencesKey("thema")
        val SORTERING = stringPreferencesKey("sortering")
        val LIJSTVORM = stringPreferencesKey("lijstvorm")
        val STRUCTUUR_VERSIE = intPreferencesKey("structuur_versie")
        val LEES_KLEUR = stringPreferencesKey("lees_kleur")
        val TEKST_WEERGAVE = booleanPreferencesKey("tekst_weergave")
        val TEKST_GROOTTE = intPreferencesKey("tekst_grootte")
        val UITSPRAAK = stringPreferencesKey("uitspraak")
        val STEMMEN = stringPreferencesKey("stemmen")
        val VERDER_LEZEN_VANAF = longPreferencesKey("verder_lezen_vanaf")
    }

    suspend fun zetLeesKleur(kleur: LeesKleur) {
        context.instellingenStore.edit { it[Sleutels.LEES_KLEUR] = kleur.name }
    }

    suspend fun zetTekstWeergave(aan: Boolean) {
        context.instellingenStore.edit { it[Sleutels.TEKST_WEERGAVE] = aan }
    }

    suspend fun zetTekstGrootte(sp: Int) {
        context.instellingenStore.edit { it[Sleutels.TEKST_GROOTTE] = sp.coerceIn(MIN_TEKST, MAX_TEKST) }
    }

    /** Eigen uitspraak voor het voorlezen: woord (kleine letters) → wat de stem moet zeggen. */
    val uitspraak: Flow<Map<String, String>> = context.instellingenStore.data.map { lees(it[Sleutels.UITSPRAAK]) }

    suspend fun eigenUitspraak(): Map<String, String> = uitspraak.first()

    /** [gezegd] null = het woord uit de lijst halen. */
    suspend fun zetUitspraak(woord: String, gezegd: String?) {
        context.instellingenStore.edit { p ->
            val sleutel = woord.trim().lowercase()
            val lijst = lees(p[Sleutels.UITSPRAAK]) - sleutel + if (gezegd == null) emptyMap() else mapOf(sleutel to gezegd.replace(Regex("\\s+"), " ").trim())
            p[Sleutels.UITSPRAAK] = lijst.entries.joinToString("\n") { "${it.key}\t${it.value}" }
        }
    }

    /** Zelf gekozen stemmen per taal; een taal die er niet in staat, leest de app met de stem die hij zelf kiest. */
    val stemmen: Flow<Map<String, StemKeuze>> = context.instellingenStore.data.map { p ->
        lees(p[Sleutels.STEMMEN]).mapValues { (taal, stem) -> StemKeuze(taal, stem.substringBefore('\t'), stem.substringAfter('\t')) }
    }

    suspend fun stem(taal: String): StemKeuze = stemmen.first()[taal] ?: StemKeuze(taal)

    suspend fun zetStem(keuze: StemKeuze) {
        context.instellingenStore.edit { p ->
            val lijst = lees(p[Sleutels.STEMMEN]) - keuze.taal + if (keuze.programma.isEmpty()) emptyMap() else mapOf(keuze.taal to "${keuze.programma}\t${keuze.naam}")
            p[Sleutels.STEMMEN] = lijst.entries.joinToString("\n") { "${it.key}\t${it.value}" }
        }
    }

    /** Eén woord per regel, met een tab ertussen. */
    private fun lees(opgeslagen: String?): Map<String, String> =
        opgeslagen.orEmpty().lines().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }

    companion object {
        const val MIN_TEKST = 14
        const val MAX_TEKST = 30
    }

    /**
     * Is de koppen-/stukkenherkenning verbeterd sinds de laatste keer ([huidige] hoger dan opgeslagen)?
     * Dan wordt de nieuwe versie meteen opgeslagen en geeft dit `true` (één keer).
     */
    suspend fun structuurVerouderd(huidige: Int): Boolean {
        var verouderd = false
        context.instellingenStore.edit { p ->
            if ((p[Sleutels.STRUCTUUR_VERSIE] ?: 0) < huidige) {
                verouderd = true
                p[Sleutels.STRUCTUUR_VERSIE] = huidige
            }
        }
        return verouderd
    }

    val instellingen: Flow<Instellingen> = context.instellingenStore.data.map { p ->
        Instellingen(
            thema = p[Sleutels.THEMA]?.let { runCatching { ThemaKeuze.valueOf(it) }.getOrNull() } ?: ThemaKeuze.SYSTEEM,
            sortering = p[Sleutels.SORTERING]?.let { runCatching { Sortering.valueOf(it) }.getOrNull() } ?: Sortering.NIEUWSTE,
            lijstvorm = p[Sleutels.LIJSTVORM]?.let { runCatching { Lijstvorm.valueOf(it) }.getOrNull() } ?: Lijstvorm.REGELS,
            leesKleur = p[Sleutels.LEES_KLEUR]?.let { runCatching { LeesKleur.valueOf(it) }.getOrNull() } ?: LeesKleur.NORMAAL,
            tekstWeergave = p[Sleutels.TEKST_WEERGAVE] ?: false,
            tekstGrootte = p[Sleutels.TEKST_GROOTTE] ?: 18,
            verderLezenVanaf = p[Sleutels.VERDER_LEZEN_VANAF] ?: 0,
        )
    }

    suspend fun zetVerderLezenVanaf(tijd: Long) {
        context.instellingenStore.edit { it[Sleutels.VERDER_LEZEN_VANAF] = tijd }
    }

    suspend fun zetLijstvorm(vorm: Lijstvorm) {
        context.instellingenStore.edit { it[Sleutels.LIJSTVORM] = vorm.name }
    }

    suspend fun zetSortering(sortering: Sortering) {
        context.instellingenStore.edit { it[Sleutels.SORTERING] = sortering.name }
    }

    suspend fun zetThema(thema: ThemaKeuze) {
        context.instellingenStore.edit { it[Sleutels.THEMA] = thema.name }
    }
}

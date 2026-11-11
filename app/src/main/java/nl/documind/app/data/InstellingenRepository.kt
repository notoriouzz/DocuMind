package nl.documind.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Keuze voor licht/donker. */
enum class ThemaKeuze { SYSTEEM, LICHT, DONKER }

/** Volgorde van de documentenlijst. */
enum class Sortering { NIEUWSTE, TITEL, LAATST_GEOPEND }

/** Hoe de documentenlijst eruitziet: kaarten met miniatuur, of een compacte lijst met kolommen. */
enum class Lijstvorm { KAARTEN, LIJST }

data class Instellingen(
    val thema: ThemaKeuze = ThemaKeuze.SYSTEEM,
    val dynamischeKleuren: Boolean = false,
    val sortering: Sortering = Sortering.NIEUWSTE,
    val lijstvorm: Lijstvorm = Lijstvorm.KAARTEN,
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
        val DYNAMISCHE_KLEUREN = booleanPreferencesKey("dynamische_kleuren")
        val SORTERING = stringPreferencesKey("sortering")
        val LIJSTVORM = stringPreferencesKey("lijstvorm")
        val STRUCTUUR_VERSIE = intPreferencesKey("structuur_versie")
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
            dynamischeKleuren = p[Sleutels.DYNAMISCHE_KLEUREN] ?: false,
            sortering = p[Sleutels.SORTERING]?.let { runCatching { Sortering.valueOf(it) }.getOrNull() } ?: Sortering.NIEUWSTE,
            lijstvorm = p[Sleutels.LIJSTVORM]?.let { runCatching { Lijstvorm.valueOf(it) }.getOrNull() } ?: Lijstvorm.KAARTEN,
        )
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

    suspend fun zetDynamischeKleuren(aan: Boolean) {
        context.instellingenStore.edit { it[Sleutels.DYNAMISCHE_KLEUREN] = aan }
    }
}

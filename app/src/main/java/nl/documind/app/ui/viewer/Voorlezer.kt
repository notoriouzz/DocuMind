package nl.documind.app.ui.viewer

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nl.documind.app.ai.Taal
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.StemKeuze
import nl.documind.app.pdf.woorden
import java.util.Locale

/**
 * Tekst die geen document is: [route] = het scherm waar hij staat, [nr] = welke tekst op dat scherm, [soort] = de naam ervan.
 * [proef] = precies deze stem laten horen, in plaats van de stem die bij de taal van de tekst hoort.
 */
data class LosseTekst(val route: Any, @StringRes val soort: Int, val nr: Long = 0, val proef: StemKeuze? = null)

/** Wat de voorleesbalk en de melding moeten tonen. */
data class VoorleesStatus(
    val stand: Stand = Stand.UIT,
    val documentId: Long = 0,
    /** Er wordt geen document voorgelezen, maar deze tekst ([documentId] is dan 0). */
    val los: LosseTekst? = null,
    val titel: String = "",
    /** Pagina die nu voorgelezen wordt (0-based); -1 = geen. */
    val pagina: Int = -1,
    val snelheid: Float = 1f,
    /** Zin die nu uitgesproken wordt (leeg = geen), om te markeren. Alleen het stuk dat op [pagina] staat. */
    val zin: String = "",
    /** Hoeveelste zin van de pagina; -1 = het einde van een zin die op de vorige pagina begon. */
    val zinNr: Int = -1,
    /** Woord van [zin] (zie [woorden]) dat nu klinkt; -1 = onbekend, dan de hele zin markeren. */
    val woord: Int = -1,
    /** Vanzelf pauzeren na zoveel minuten; 0 = uit. */
    val timer: Int = 0,
) {
    enum class Stand {
        UIT,
        /** De stem wordt geladen. */
        STARTEN,
        LEZEN,
        GEPAUZEERD,
        /** Er staat geen voorleesprogramma op de telefoon. */
        GEEN_PROGRAMMA,
        /** Wel een programma, maar zonder stem (zonder internet) voor de taal van de tekst. */
        GEEN_STEM,
        /** Einde van het document bereikt. */
        KLAAR,
    }

    val speelt get() = stand == Stand.STARTEN || stand == Stand.LEZEN
    /** Er is iets om mee verder te gaan of te stoppen. */
    val bezig get() = speelt || stand == Stand.GEPAUZEERD
}

/** Iets dat zinnen kan uitspreken. */
interface Stem {
    /**
     * Spreekt [zinnen] achter elkaar uit op [snelheid] (1 = normaal). [onWoord] krijgt de zin en het woord dat nu klinkt
     * (-1 = onbekend), op de thread van de aanroeper. Keert terug als alles gespeeld is; annuleren breekt meteen af.
     * @return false = deze stem geeft geen geluid.
     */
    suspend fun spreek(zinnen: Flow<Voorleeszin>, snelheid: Float, onWoord: (Voorleeszin, Int) -> Unit): Boolean
    fun sluit()
}

/**
 * Leest een document voor. Eén voor de hele app, zodat het doorgaat als je het document verlaat; [VoorleesService] houdt
 * het geluid op de achtergrond in leven. Alle functies aanroepen vanaf het hoofdthread.
 * De taal van de tekst bepaalt de stem. shortcut: gekozen bij het begin van het voorlezen, dus een bijlage in een andere taal houdt dezelfde stem.
 * Eerst met de stem die de gebruiker voor die taal koos, dan de ingebouwde stem ([IngebouwdeStem], 5.8) en als laatste
 * de voorleesfunctie van Android ([SysteemStem]); de volgende is aan de beurt als een stem ontbreekt of geen geluid geeft.
 */
class Voorlezer(
    context: Context, private val repository: DocumentRepository,
    /** Woorden die de gebruiker zelf een uitspraak gaf (zie [Uitspraak.van]). */
    private val eigenUitspraak: suspend () -> Map<String, String> = { emptyMap() },
    /** De stem die de gebruiker voor een taal koos. */
    private val gekozenStem: suspend (String) -> StemKeuze = { StemKeuze(it) },
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _status = MutableStateFlow(VoorleesStatus())
    val status: StateFlow<VoorleesStatus> = _status.asStateFlow()

    private var tekst: Voorleestekst? = null
    /** Waar we zijn: na pauze of een andere snelheid gaat het hier verder. */
    private var plek: Voorleeszin? = null
    /** Zinnen die nog overgeslagen moeten worden: snel achter elkaar tikken telt op. */
    private var sprong = 0
    private var stem: Stem? = null
    /** De keuze waarvoor [stem] geladen is. */
    private var stemKeuze: StemKeuze? = null
    /** Een gekozen stem die ontbreekt of zwijgt: tot de app opnieuw start niet meer proberen. */
    private val werktNiet = mutableSetOf<StemKeuze>()
    private val stemSlot = Mutex()
    private var ingebouwdWerkt = true
    private var taak: Job? = null
    private var timer: Job? = null

    /** Begint op [pagina]; met [woord] ≥ 0 bij de zin waar dat woord van de pagina in staat. */
    fun start(documentId: Long, titel: String, aantalPaginas: Int, pagina: Int, woord: Int = -1) {
        val t = tekst?.takeIf { _status.value.documentId == documentId && _status.value.bezig }
            ?: Voorleestekst(aantalPaginas) { repository.paginaTekst(documentId, it) }.also { tekst = it }
        plek = null
        sprong = 0
        _status.update { it.copy(documentId = documentId, los = null, titel = titel, pagina = pagina, zin = "", zinNr = -1, woord = -1) }
        speel { if (woord < 0) t.start(pagina) else t.bij(pagina, woord) }
    }

    /** Leest [inhoud] voor; dat is geen document, dus er wordt geen leespositie bewaard. */
    fun startTekst(titel: String, inhoud: String, los: LosseTekst) {
        val t = Voorleestekst(1) { inhoud }.also { tekst = it }
        plek = null
        sprong = 0
        _status.update { it.copy(documentId = 0, los = los, titel = titel, pagina = 0, zin = "", zinNr = -1, woord = -1) }
        speel { t.start(0) }
    }

    /** Verder bij de zin waar je was. */
    fun hervat() {
        if (_status.value.stand == VoorleesStatus.Stand.GEPAUZEERD) speel(::huidig)
    }

    fun pauzeer() {
        if (!_status.value.speelt) return
        taak?.cancel()
        _status.update { it.copy(stand = VoorleesStatus.Stand.GEPAUZEERD) }
    }

    /** Eén zin terug (-1) of vooruit (1). Op pauze verspringt alleen de markering. */
    fun spring(stap: Int) {
        val t = tekst ?: return
        val s = _status.value
        if (!s.bezig) return
        sprong += stap
        val doel: suspend () -> Voorleeszin? = {
            while (sprong != 0) {
                val z = huidig()
                plek = z?.let { if (sprong < 0) t.vorige(it) else t.volgende(it) } ?: z
                sprong -= sprong.compareTo(0)
            }
            plek
        }
        if (s.speelt) speel(doel) else { taak?.cancel(); taak = scope.launch { doel()?.let { meld(it, -1) } } }
    }

    fun zetSnelheid(snelheid: Float) {
        _status.update { it.copy(snelheid = snelheid) }
        if (_status.value.stand == VoorleesStatus.Stand.LEZEN) speel(::huidig)
    }

    /** Pauzeert vanzelf na [minuten]; 0 = timer uit. */
    fun zetTimer(minuten: Int) {
        timer?.cancel()
        _status.update { it.copy(timer = minuten) }
        if (minuten > 0) timer = scope.launch {
            delay(minuten * 60_000L)
            _status.update { it.copy(timer = 0) }
            pauzeer()
        }
    }

    fun stop() {
        taak?.cancel()
        timer?.cancel()
        tekst = null
        plek = null
        _status.update { VoorleesStatus(snelheid = it.snelheid) }
    }

    /** Geheugen van de stem vrijgeven; de plek blijft bewaard. Doet niets terwijl er voorgelezen wordt. */
    fun geefStemVrij() {
        if (_status.value.speelt) return
        val oud = taak
        scope.launch {
            oud?.cancelAndJoin()
            stemSlot.withLock {
                if (_status.value.speelt) return@withLock
                val s = stem ?: return@withLock
                stem = null
                withContext(Dispatchers.IO) { s.sluit() }
            }
        }
    }

    /** Is er gepauzeerd voordat de eerste zin bekend was, dan alsnog bij het begin van de pagina. */
    private suspend fun huidig(): Voorleeszin? = plek ?: tekst?.start(_status.value.pagina.coerceAtLeast(0))

    private fun speel(vanaf: suspend () -> Voorleeszin?) {
        val oud = taak
        if (stem == null || _status.value.stand != VoorleesStatus.Stand.LEZEN) _status.update { it.copy(stand = VoorleesStatus.Stand.STARTEN) }
        taak = scope.launch {
            oud?.cancelAndJoin()
            val t = tekst ?: return@launch
            plek = vanaf() ?: return@launch einde()
            val proef = _status.value.los?.proef
            val taal = proef?.taal ?: t.taal(plek?.pagina ?: 0) ?: if (Locale.getDefault().language == Taal.NEDERLANDS) Taal.NEDERLANDS else Taal.ENGELS
            var keuze = proef ?: gekozenStem(taal).takeIf { it !in werktNiet } ?: StemKeuze(taal)
            while (true) {
                // Laden niet halverwege afbreken: dan blijft het geheugen van de stem bezet
                val s = stemSlot.withLock {
                    stem?.takeIf { stemKeuze != keuze }?.let { oude -> stem = null; withContext(NonCancellable + Dispatchers.IO) { oude.sluit() } }
                    stem ?: withContext(NonCancellable) { maakStem(keuze).also { stem = it; stemKeuze = keuze } }
                }
                ensureActive()
                if (s == null) {
                    if (keuze.programma.isEmpty()) return@launch // maakStem heeft gemeld wat er ontbreekt
                    if (proef != null) return@launch _status.update { it.copy(stand = VoorleesStatus.Stand.GEEN_STEM) }
                    werktNiet += keuze
                    keuze = StemKeuze(taal)
                    continue
                }
                plek?.let { meld(it, -1) }
                _status.update { it.copy(stand = VoorleesStatus.Stand.LEZEN) }
                val eigen = eigenUitspraak()
                val zinnen = flow {
                    var z = plek
                    while (z != null) {
                        emit(z.copy(gesproken = Uitspraak.van(z.tekst.woorden(), eigen, taal)))
                        z = t.volgende(z)
                    }
                }
                if (s.spreek(zinnen, _status.value.snelheid, ::meld)) { werktNiet -= keuze; break }
                when {
                    proef != null -> return@launch _status.update { it.copy(stand = VoorleesStatus.Stand.GEEN_STEM) }
                    keuze.programma.isNotEmpty() -> { werktNiet += keuze; keuze = StemKeuze(taal) }
                    s is IngebouwdeStem -> ingebouwdWerkt = false
                    else -> break
                }
                Log.w("DocuMindStem", "Geen geluid: verder met de volgende stem")
                stemSlot.withLock { stem = null; withContext(Dispatchers.IO) { s.sluit() } }
            }
            einde()
        }
    }

    private fun einde() {
        timer?.cancel()
        _status.update { it.copy(stand = VoorleesStatus.Stand.KLAAR, pagina = -1, zin = "", zinNr = -1, woord = -1, timer = 0) }
    }

    private suspend fun maakStem(keuze: StemKeuze): Stem? {
        if (keuze.programma.isNotEmpty()) return SysteemStem.maak(appContext, keuze)
        val taal = keuze.taal
        if (ingebouwdWerkt) IngebouwdeStem.maak(appContext, taal)?.let { return it }
        val (systeem, probleem) = SysteemStem.maak(appContext, taal)
        if (probleem != null) _status.update { it.copy(stand = probleem) }
        return systeem
    }

    private fun meld(z: Voorleeszin, woord: Int) {
        plek = z
        val alle = z.tekst.woorden()
        // Deel van de zin dat al op de volgende pagina staat
        val verder = z.vervolg == 0 || z.vervolg > 0 && woord >= z.vervolg
        val deel = when {
            verder -> alle.drop(z.vervolg)
            z.vervolg > 0 -> alle.take(z.vervolg)
            else -> alle
        }
        val pagina = if (verder) z.pagina + 1 else z.pagina
        val vorige = _status.value.pagina
        _status.update {
            it.copy(pagina = pagina, zin = deel.joinToString(" "), zinNr = if (verder) -1 else z.nr, woord = if (verder && woord >= 0) woord - z.vervolg else woord)
        }
        // Leespositie loopt mee, ook als het document niet open staat
        if (pagina != vorige) _status.value.documentId.takeIf { it != 0L }?.let { id -> scope.launch { repository.bewaarLeespositie(id, pagina, geopend = false) } }
    }

    companion object {
        /** Snelheden in de voorleesbalk. */
        val SNELHEDEN = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
        /** Keuzes voor de slaaptimer, in minuten. */
        val TIMERS = listOf(15, 30, 60)
    }
}

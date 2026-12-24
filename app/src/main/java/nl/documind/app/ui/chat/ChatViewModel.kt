package nl.documind.app.ui.chat

import android.Manifest
import android.graphics.Bitmap
import androidx.annotation.RequiresPermission
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.documind.app.DocuMindApp
import nl.documind.app.ai.ChatBericht
import nl.documind.app.ai.Gesprekregels
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelStand
import nl.documind.app.ai.ModelToestand
import nl.documind.app.ai.Spraak
import nl.documind.app.ai.Taal
import nl.documind.app.R
import nl.documind.app.study.Samenvatter
import nl.documind.app.data.ChatRepository
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.db.BerichtEntity
import nl.documind.app.data.db.GesprekEntity
import nl.documind.app.data.db.GesprekOverzicht
import nl.documind.app.navigation.Chat
import nl.documind.app.ui.viewer.Voorlezer
import nl.documind.app.pdf.PdfLezer
import nl.documind.app.rag.Bron
import nl.documind.app.rag.Bronvraag
import nl.documind.app.rag.Fragment
import nl.documind.app.rag.Ophalen
import nl.documind.app.rag.Ophaler
import java.io.ByteArrayOutputStream
import java.io.File

/** Waar de antwoorden vandaan komen: één pagina, één document, alle documenten of algemene kennis van het model. */
enum class Bereik { PAGINA, DOCUMENT, ALLE, ALGEMEEN }

/** Het antwoord dat nu geschreven wordt: tekst tot nu toe en de fragmenten die het model kreeg. */
data class LopendAntwoord(val tekst: String, val bronnen: List<Bron>, val zoekt: Boolean = false)

/** Een vraag inspreken: de seconden die al opgenomen zijn, of [schrijft] = het model schrijft de opname uit. */
data class Inspreken(val seconden: Int = 0, val schrijft: Boolean = false)

/**
 * Eén gesprek met de AI: berichten, het antwoord dat nu geschreven wordt, en stoppen.
 * Met "Mijn documenten" aan zoekt de app eerst de best passende stukken uit de documenten op (RAG)
 * en antwoordt het model alleen daarmee, met verwijzingen naar de pagina's.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val chat: ChatRepository,
    private val llm: LlmEngine,
    private val ophaler: Ophaler,
    private val documenten: DocumentRepository,
    private val voorlezer: Voorlezer,
    private val samenvatter: Samenvatter,
    /** Een melding in de taal van de app. */
    private val melding: (Int) -> String,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<Chat>()

    /** 0 = nog nieuw (het gesprek wordt pas gemaakt bij de eerste vraag). */
    private val gesprekId = MutableStateFlow(route.gesprekId)

    val berichten: StateFlow<List<BerichtEntity>> = gesprekId
        .flatMapLatest { id -> if (id == 0L) flowOf(emptyList()) else chat.volgBerichten(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gesprek: StateFlow<GesprekEntity?> = gesprekId
        .flatMapLatest { id -> if (id == 0L) flowOf(null) else chat.volgGesprek(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Titels van de documenten, voor de bronknoppen. */
    val titels: StateFlow<Map<Long, String>> = documenten.volgDocumenten()
        .map { l -> l.associate { it.id to it.titel } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Document waar het gesprek over gaat (vanuit de viewer of uit een bestaand gesprek); 0 = geen. */
    private val _documentId = MutableStateFlow(route.documentId)
    val documentId: StateFlow<Long> = _documentId.asStateFlow()

    /** Waar de antwoorden vandaan komen. Nieuw gesprek: vanuit de viewer dat document, anders alle documenten. */
    private val _bereik = MutableStateFlow(
        when {
            route.pagina >= 0 -> Bereik.PAGINA
            route.documentId != 0L -> Bereik.DOCUMENT
            else -> Bereik.ALLE
        }
    )
    val bereik: StateFlow<Bereik> = _bereik.asStateFlow()
    fun zetBereik(b: Bereik) { if (gesprekId.value == 0L) _bereik.value = b }

    /** De pagina waar het gesprek over gaat (0-based); -1 = geen. */
    private val _pagina = MutableStateFlow(route.pagina)
    val pagina: StateFlow<Int> = _pagina.asStateFlow()

    val model: StateFlow<ModelToestand> = llm.toestand

    /** null = niet bezig. */
    private val _lopend = MutableStateFlow<LopendAntwoord?>(null)
    val lopend: StateFlow<LopendAntwoord?> = _lopend.asStateFlow()

    private val _fout = MutableStateFlow<String?>(null)
    val fout: StateFlow<String?> = _fout.asStateFlow()

    private var taak: Job? = null
    @Volatile private var gestopt = false

    /** Vanuit een samenvatting: die staat boven aan het gesprek. Na de eerste vraag is hij het eerste bericht en is dit null. */
    private val _samenvatting = MutableStateFlow<String?>(null)
    val samenvatting: StateFlow<String?> = _samenvatting.asStateFlow()
    private var samenvattingNaam = ""

    init {
        if (route.samenvattingId != 0L) viewModelScope.launch {
            val s = samenvatter.haal(route.samenvattingId) ?: return@launch
            val tekst = samenvatter.kort(s.id) ?: return@launch
            _documentId.value = s.documentId
            _bereik.value = Bereik.DOCUMENT
            // Al eerder over doorgepraat? Dan verder in dat gesprek
            val eerder = chat.gesprekOver(s.documentId, tekst)
            if (eerder != null) gesprekId.value = eerder else { samenvattingNaam = s.naam; _samenvatting.value = tekst }
        }
        // Bestaand gesprek: de keuze komt uit het gesprek zelf
        if (route.gesprekId != 0L) viewModelScope.launch {
            chat.gesprek(route.gesprekId)?.let { g ->
                _documentId.value = g.documentId ?: 0L
                _pagina.value = g.pagina ?: -1
                _bereik.value = when {
                    g.pagina != null -> Bereik.PAGINA
                    !g.metDocumenten -> Bereik.ALGEMEEN
                    g.documentId != null -> Bereik.DOCUMENT
                    else -> Bereik.ALLE
                }
            }
        }
    }

    /** De vraag uit het zoekveld; één keer, ook als Android het scherm later opnieuw opbouwt. */
    fun stuurMeegegevenVraag() {
        if (route.vraag.isBlank() || savedStateHandle.get<Boolean>(GESTELD) == true || llm.toestand.value.stand == ModelStand.GEEN_MODEL) return
        savedStateHandle[GESTELD] = true
        stuur(route.vraag)
    }

    fun stuur(vraag: String) {
        val tekst = vraag.trim()
        if (tekst.isEmpty() || taak?.isActive == true || opname?.isActive == true) return
        _fout.value = null
        taak = viewModelScope.launch {
            val b = _bereik.value
            val opDocumenten = b != Bereik.ALGEMEEN
            val doc = _documentId.value.takeIf { (b == Bereik.DOCUMENT || b == Bereik.PAGINA) && it != 0L }
            val id = gesprekId.value.takeIf { it != 0L }
                ?: chat.nieuwGesprek(samenvattingNaam.ifBlank { tekst }, metDocumenten = opDocumenten, documentId = doc, pagina = _pagina.value.takeIf { b == Bereik.PAGINA }).also { nieuw ->
                    _samenvatting.value?.let { chat.voegToe(nieuw, vanGebruiker = false, tekst = it) }
                    gesprekId.value = nieuw
                    _samenvatting.value = null
                }
            val vorige = chat.berichten(id)
            chat.voegToe(id, vanGebruiker = true, tekst = tekst)
            val taal = Taal.vanAntwoord(tekst, vorige.filter { it.vanGebruiker }.map { it.tekst })
            when (b) {
                Bereik.PAGINA -> beantwoordUitPagina(id, tekst, vorige, taal)
                Bereik.ALGEMEEN -> beantwoordAlgemeen(id, tekst, vorige, taal)
                else -> beantwoordUitDocumenten(id, tekst, vorige, taal)
            }
        }
    }

    private suspend fun beantwoordAlgemeen(id: Long, tekst: String, vorige: List<BerichtEntity>, taal: String?) {
        val eerder = Gesprekregels.inkorten(vorige.map { ChatBericht(it.vanGebruiker, zichtbaar(it)) })
        schrijf(id, tekst, Gesprekregels.systeem(taal), eerder, emptyList())
    }

    /** De pagina gaat als afbeelding én als tekst mee, bij elke vraag opnieuw (het model onthoudt niets). */
    private suspend fun beantwoordUitPagina(id: Long, tekst: String, vorige: List<BerichtEntity>, taal: String?) {
        _lopend.value = LopendAntwoord("", emptyList())
        val documentId = _documentId.value
        val pagina = _pagina.value
        val paginaTekst = documenten.paginaTekst(documentId, pagina).orEmpty()
        val beeld = documenten.haalDocument(documentId)?.let { paginaBeeld(documenten.bestandVan(it), pagina) }
        if (beeld == null && paginaTekst.isBlank()) {
            _lopend.value = null
            _fout.value = melding(R.string.chat_pagina_dicht)
            return
        }
        val eerder = Gesprekregels.inkorten(vorige.map { ChatBericht(it.vanGebruiker, zichtbaar(it)) }, maxTekens = 1500)
        schrijf(id, Bronvraag.paginaBericht(tekst, paginaTekst, taal), Bronvraag.systeemPagina(taal), eerder, listOf(Bron(documentId, pagina, pagina)), Bronvraag.TEMPERATUUR, beeld)
    }

    private suspend fun paginaBeeld(bestand: File, pagina: Int): ByteArray? = withContext(Dispatchers.IO) {
        val lezer = runCatching { PdfLezer.open(bestand) }.getOrNull() ?: return@withContext null
        val bitmap = try { lezer.teken(pagina, BEELD_BREEDTE) } finally { lezer.sluit() }
        bitmap?.let { b -> ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray() }
    }

    private suspend fun beantwoordUitDocumenten(id: Long, tekst: String, vorige: List<BerichtEntity>, taal: String?) {
        _lopend.value = LopendAntwoord("", emptyList(), zoekt = true)
        // Korte vervolgvraag ("en artikel 5?")? Dan ook met de vorige vraag zoeken
        val vorigeVraag = vorige.lastOrNull { it.vanGebruiker }?.tekst
        val zoekvraag = if (Ophalen.termen(tekst).size < 3 && vorigeVraag != null) "$vorigeVraag $tekst" else tekst
        val doc = _documentId.value.takeIf { _bereik.value == Bereik.DOCUMENT && it != 0L }
        // Het gesprek begon met een samenvatting: die blijft bij elke vraag bekend, hoe lang het gesprek ook duurt
        val samenvatting = vorige.firstOrNull()?.takeIf { !it.vanGebruiker }
        val fragmenten: List<Fragment> = ophaler.fragmenten(inTaalVan(doc, zoekvraag), doc)
        if (fragmenten.isEmpty() && samenvatting == null) {
            chat.voegToe(id, vanGebruiker = false, tekst = melding(R.string.chat_niets_gevonden))
            _lopend.value = null
            return
        }
        // Alleen het laatste stukje van het gesprek gaat mee: de fragmenten nemen de meeste ruimte in
        val eerder = Gesprekregels.inkorten((vorige - setOfNotNull(samenvatting)).map { ChatBericht(it.vanGebruiker, zichtbaar(it)) }, maxTekens = 1500)
        val systeem = if (samenvatting == null) Bronvraag.systeem(taal) else Bronvraag.systeemSamenvatting(taal)
        schrijf(id, Bronvraag.bericht(tekst, fragmenten, taal, samenvatting?.tekst), systeem, eerder, fragmenten.map { Bron(it.documentId, it.paginaVan, it.paginaTot) }, Bronvraag.TEMPERATUUR)
    }

    /**
     * Zonder zoekmodel zoekt de app op woorden, en dan vindt een Engelse vraag niets in een Nederlands document: eerst laten vertalen.
     * shortcut: alleen bij één document; bij "alle documenten" kunnen er meer talen zijn, dat lost het zoekmodel op.
     */
    private suspend fun inTaalVan(documentId: Long?, vraag: String): String {
        if (documentId == null || ophaler.zoektOpBetekenis) return vraag
        val van = Taal.herken(vraag) ?: return vraag
        val naar = ophaler.taal(documentId)?.takeIf { it != van } ?: return vraag
        val opdracht = "Translate this question into ${Taal.naam(naar)}. Output only the translation.\n\n$vraag"
        return runCatching { llm.antwoord(opdracht, temperatuur = 0.0).toList().joinToString("").trim() }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()?.ifEmpty { null } ?: vraag
    }

    /** Laat het model schrijven en bewaart het antwoord (ook als het gestopt wordt). */
    private suspend fun schrijf(id: Long, bericht: String, systeem: String, eerder: List<ChatBericht>, bronnen: List<Bron>, temperatuur: Double = 0.6, beeld: ByteArray? = null) {
        val antwoord = StringBuilder()
        _lopend.value = LopendAntwoord("", bronnen)
        try {
            llm.antwoord(bericht, systeem = systeem, eerder = eerder, temperatuur = temperatuur, beeld = beeld).collect { stukje ->
                antwoord.append(stukje)
                _lopend.value = LopendAntwoord(antwoord.toString(), bronnen)
            }
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) _fout.value = e.message ?: e.javaClass.simpleName
        } finally {
            withContext(NonCancellable) {
                val klaar = antwoord.toString().trim()
                if (klaar.isNotEmpty()) chat.voegToe(id, vanGebruiker = false, tekst = klaar + if (gestopt) melding(R.string.chat_gestopt) else "", bronnen = Bronvraag.bewaar(bronnen))
                _lopend.value = null
                gestopt = false
            }
        }
    }

    fun stop() {
        if (taak?.isActive != true) return
        gestopt = true
        taak?.cancel()
    }

    // ---------- Vraag inspreken ----------

    /** null = niet bezig met inspreken. */
    private val _inspreken = MutableStateFlow<Inspreken?>(null)
    val inspreken: StateFlow<Inspreken?> = _inspreken.asStateFlow()

    /** De uitgeschreven vraag, voor het invoerveld; het scherm meldt met [vraagOvergenomen] dat hij erin staat. */
    private val _ingesproken = MutableStateFlow<String?>(null)
    val ingesproken: StateFlow<String?> = _ingesproken.asStateFlow()
    fun vraagOvergenomen() { _ingesproken.value = null }

    private var opname: Job? = null
    @Volatile private var klaarMetPraten = false

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun startInspreken() {
        if (taak?.isActive == true || opname?.isActive == true) return
        _fout.value = null
        voorlezer.pauzeer() // anders hoort de microfoon de stem
        klaarMetPraten = false
        _inspreken.value = Inspreken()
        opname = viewModelScope.launch {
            try {
                val pcm = Spraak.neemOp(melding(R.string.chat_microfoon), { klaarMetPraten }) { _inspreken.value = Inspreken(it) }
                if (Spraak.isStil(pcm)) { _fout.value = melding(R.string.chat_niets_gehoord); return@launch }
                _inspreken.value = Inspreken(schrijft = true)
                val tekst = llm.antwoord(Spraak.OPDRACHT, temperatuur = 0.0, geluid = Spraak.wav(pcm)).toList().joinToString("").trim()
                if (tekst.isEmpty()) _fout.value = melding(R.string.chat_niets_gehoord) else _ingesproken.value = tekst
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) _fout.value = e.message ?: e.javaClass.simpleName
            } finally {
                _inspreken.value = null
            }
        }
    }

    fun klaarMetInspreken() { klaarMetPraten = true }
    fun annuleerInspreken() { opname?.cancel() }

    companion object {
        /** Breder heeft geen zin: het model verkleint elke afbeelding zelf (896 en 1600 pixels maakten geen verschil). */
        private const val BEELD_BREEDTE = 1024
        private const val GESTELD = "gesteld"

        /** Tekst zoals de gebruiker hem ziet: [1] → (p. 12). */
        fun zichtbaar(b: BerichtEntity): String =
            if (b.bronnen.isEmpty()) b.tekst else Bronvraag.metPaginas(b.tekst, Bronvraag.lees(b.bronnen))

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DocuMindApp
                val c = app.container
                ChatViewModel(createSavedStateHandle(), c.chatRepository, c.llmEngine, c.ophaler, c.documentRepository, c.voorlezer, c.samenvatter, app::getString)
            }
        }
    }
}

/** Lijst met gesprekken. */
class ChatLijstViewModel(private val chat: ChatRepository, llm: LlmEngine) : ViewModel() {
    val gesprekken: StateFlow<List<GesprekOverzicht>?> = chat.volgGesprekken()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val model: StateFlow<ModelToestand> = llm.toestand

    fun verwijder(id: Long) { viewModelScope.launch { chat.verwijder(id) } }
    fun hernoem(id: Long, titel: String) { viewModelScope.launch { chat.hernoem(id, titel) } }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                ChatLijstViewModel(c.chatRepository, c.llmEngine)
            }
        }
    }
}

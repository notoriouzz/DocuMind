package nl.documind.app.ai

import java.util.Locale

/**
 * In welke taal een tekst staat en in welke taal de AI moet antwoorden. Zonder model en zonder internet: op de kleine
 * woordjes die in elke zin staan, en bij een ander schrift op de letters. Talen zijn codes zoals "nl"; null = niet te zeggen.
 */
object Taal {
    const val NEDERLANDS = "nl"
    const val ENGELS = "en"

    /** Veelgebruikte woordjes, plus woorden waar een korte vraag uit kan bestaan ("vat samen", "explain"). */
    private val WOORDEN: Map<String, Set<String>> = mapOf(
        "nl" to "de het een en van ik je jij u mijn jouw uw dit deze dat die wat wie waar wanneer hoe hoeveel welke welk waarom is zijn was wordt worden moet moeten kan kun mag niet geen ook met voor naar op aan om bij uit over door te er als maar nog wel hebben heeft staat vat samen samenvatting samenvatten leg uitleggen korter makkelijke taal vertaal betekent betalen bedankt graag alsjeblieft",
        "en" to "the a an and of i you my your this that these those what who where when how much many which why is are was were be been do does did must should can could may not no also with for to on at by from about it its if but have has will would there we they please summarize summary explain shorter simple translate mean pay thanks thank",
        "de" to "der die das ein eine einen einem und von ich du sie mein ihr dieser diese dieses was wer wo wann wie viel welche warum ist sind war wird werden muss müssen kann darf nicht kein keine auch mit für nach auf an zu im bei aus über durch als aber noch haben hat steht es den dem des fasse zusammen zusammenfassung erkläre erklär kürzer einfach übersetze bedeutet bezahlen danke bitte",
        "fr" to "le la les un une et de des du je tu vous mon ma mes votre ce cette ces que qui quoi où quand comment combien quel quelle pourquoi est sont était être doit dois peut peux ne pas aussi avec pour sur dans par au aux il elle nous ils mais ont se sa son qu résume résumé explique expliquer traduis signifie payer merci plaît",
        "es" to "el la los las un una y de del yo tú usted mi su este esta esto estos que qué quién dónde cuándo cómo cuánto cuál por es son era ser debe debo puede puedo no también con para en al lo se si pero ha han hay resume resumen explica traduce significa pagar gracias favor",
        "it" to "il lo la gli le un una e di del della dei delle io tu mio questo questa questi che chi dove quando come quanto quale perché è sono era essere deve devo può posso non anche con per su nel nella da al si ma ha hanno cosa riassumi riassunto spiega traduci significa pagare grazie favore",
        "pt" to "o a os as um uma e de do da dos das eu você meu minha este esta isto que quem onde quando como quanto qual por é são era ser deve devo pode posso não também com para em no na ao se mas há tem resuma resumo explique traduza significa pagar obrigado obrigada favor",
        "tr" to "ve bir bu şu o ben sen siz benim ne kim nerede zaman nasıl kaç kadar hangi neden niçin mı mi mu mü değil da de için ile gibi daha çok en olan olarak var yok ama ise bunu özetle özet açıkla çevir ödemem gerekiyor lütfen teşekkürler",
        "pl" to "i w z na do ja ty mój moja ten ta to te co kto gdzie kiedy jak ile który która dlaczego jest są był być musi muszę może mogę nie tak też od po dla przez przy się o ale czy ma mam streść streszczenie wyjaśnij przetłumacz znaczy zapłacić dziękuję proszę",
    ).mapValues { it.value.split(' ').toSet() }

    /** Hoe meer talen een woordje delen, hoe minder het zegt. */
    private val GEWICHT: Map<String, Double> = WOORDEN.values.flatten().groupingBy { it }.eachCount().mapValues { 1.0 / it.value }

    /** Letters die (bijna) alleen in die taal voorkomen. */
    private val LETTERS = mapOf("de" to "ß", "es" to "ñ¿¡", "pt" to "ãõ", "tr" to "ğış", "pl" to "łąęśżźćń")

    /** Vanaf zoveel woorden moet een flink deel een bekend woordje zijn; anders is het een taal die hier niet bij staat. */
    private const val LANG = 25
    private const val MIN_DEEL = 0.2

    fun herken(tekst: String): String? {
        val begin = tekst.take(4000).lowercase(Locale.ROOT)
        anderSchrift(begin)?.let { return it.ifEmpty { null } }
        val woorden = Regex("\\p{L}+").findAll(begin).map { it.value }.toList()
        if (woorden.isEmpty()) return null
        val scores = WOORDEN.map { (taal, lijst) ->
            taal to woorden.sumOf { if (it in lijst) GEWICHT.getValue(it) else 0.0 } + begin.count { it in LETTERS[taal].orEmpty() }
        }.sortedByDescending { it.second }
        val (taal, score) = scores.first()
        if (score == 0.0 || score < scores[1].second * 1.2) return null
        if (woorden.size >= LANG && woorden.count { it in WOORDEN.getValue(taal) } < woorden.size * MIN_DEEL) return null
        return taal
    }

    /** Taal bij een niet-Latijns schrift; leeg = wel een ander schrift, maar meer talen mogelijk; null = Latijns. */
    private fun anderSchrift(tekst: String): String? {
        val letters = tekst.filter { it.isLetter() }
        fun deel(vararg blokken: Character.UnicodeScript) = letters.count { Character.UnicodeScript.of(it.code) in blokken } > letters.length / 2
        if (letters.isEmpty()) return null
        return when {
            letters.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HIRAGANA } -> "ja"
            deel(Character.UnicodeScript.HAN) -> "zh"
            deel(Character.UnicodeScript.HANGUL) -> "ko"
            deel(Character.UnicodeScript.GREEK) -> "el"
            deel(Character.UnicodeScript.HEBREW) -> "he"
            deel(Character.UnicodeScript.DEVANAGARI) -> "hi"
            deel(Character.UnicodeScript.THAI) -> "th"
            deel(Character.UnicodeScript.ARABIC) -> if (letters.any { it in "پچژگ" }) "fa" else "ar"
            deel(Character.UnicodeScript.CYRILLIC) -> if (letters.any { it in "їєіґ" }) "uk" else if (letters.any { it in "ыэ" }) "ru" else ""
            else -> null
        }
    }

    /** Talen waar iemand om kan vragen ("vertaal naar het Arabisch"): alles waarvoor het model volgens Google goed werkt. */
    private val VRAAGBAAR = "nl en de fr es it pt tr pl ar fa he hi ur bn ta te mr zh ja ko vi th id ms ru uk bg cs sk sl hr sr hu ro el sv da nb fi et lv lt".split(' ')

    /** "engels", "english", "englisch", "anglais" … → "en". */
    private val NAMEN: Map<String, String> by lazy {
        val in_ = listOf("nl", "en", "de", "fr", "es", "it", "pt", "tr", "pl").map(Locale::forLanguageTag)
        VRAAGBAAR.flatMap { code ->
            val taal = Locale.forLanguageTag(code)
            (in_ + taal).map { taal.getDisplayLanguage(it).lowercase(it) to code }
        }.toMap()
    }

    /** Iemand vraagt om een taal; "is deze brief in het Engels?" is geen verzoek. */
    private val VERZOEK = Regex(
        "\\b(?:antwoord|vertaal|vertal|schrijf|geef|vat|samenvatting|leg|zeg|vertel|doe|liever|terug|graag|" +
            "answer|reply|respond|translate|write|give|summari[sz]e|summary|explain|say|tell|switch|back|please|" +
            "antworte|übersetze?|schreib|erklär|fasse|sag|bitte|réponds|répondez|traduis|traduisez|écris|explique|résume|" +
            "responde|traduce|escribe|explica|resume|rispondi|traduci|scrivi|spiega|responda|traduza|escreva|cevap|özet|çevir|yaz|açıkla|odpowiedz|przetłumacz|napisz)",
        RegexOption.IGNORE_CASE,
    )
    private val VOORTAAN = Regex("\\b(?:voortaan|vanaf nu|altijd|from now on|always|ab jetzt|immer|désormais|toujours|a partir de ahora|siempre)\\b", RegexOption.IGNORE_CASE)

    /** De taal waar [vraag] uitdrukkelijk om vraagt. */
    fun gevraagd(vraag: String): String? {
        if (!VERZOEK.containsMatchIn(vraag)) return null
        val w = Regex("\\p{L}+").findAll(vraag.lowercase(Locale.ROOT).replace("\u0307", "")).map { it.value }.toList() // "İ" wordt i + los puntje
        // "in het Engels", "English please", "Engelse vertaling", maar niet "tell me about the Dutch government". De laatste taal telt.
        return w.indices.mapNotNull { i ->
            val taal = NAMEN[w[i]] ?: NAMEN[w[i].removeSuffix("e")] ?: return@mapNotNull null
            val voor = w.getOrNull(if (w.getOrNull(i - 1) in TUSSEN) i - 2 else i - 1)
            taal.takeIf { voor in NAAR || w.getOrNull(i + 1)?.let { v -> ERNA.any(v::startsWith) } == true }
        }.lastOrNull()
    }
    private val NAAR = setOf("in", "into", "to", "naar", "nach", "auf", "ins", "en", "al", "em", "para", "na", "po")
    private val TUSSEN = setOf("het", "l", "le", "el", "il", "o", "plain", "simple", "gewoon", "makkelijk", "eenvoudig", "simpel", "einfachem")
    private val ERNA = listOf("vertal", "translation", "versi", "samenvatting", "summary", "please", "alsjeblieft", "graag", "bitte", "cevap", "çevir", "yaz", "açıkla", "özet")

    /**
     * De taal voor het antwoord op [vraag]: waar uitdrukkelijk om gevraagd is, anders de taal van de vraag zelf. Zegt de vraag te
     * weinig ("ok?", "p. 5"), dan de taal van de vorige vraag. [eerder] = de eerdere vragen van de gebruiker, oudste eerst.
     */
    fun vanAntwoord(vraag: String, eerder: List<String> = emptyList()): String? =
        gevraagd(vraag)
            ?: eerder.lastOrNull { gevraagd(it) != null && VOORTAAN.containsMatchIn(it) }?.let(::gevraagd)
            ?: herken(vraag)
            ?: eerder.asReversed().firstNotNullOfOrNull(::herken)

    /** Voor de paar teksten die niet uit strings.xml kunnen komen: staan de knoppen in het Nederlands, dan [nl], anders [en]. */
    fun scherm(nl: String, en: String): String = if (Locale.getDefault().language == NEDERLANDS) nl else en

    /** Naam in het Engels, voor de opdracht aan het model: "nl" → "Dutch". */
    fun naam(taal: String): String = Locale.forLanguageTag(taal).getDisplayLanguage(Locale.ENGLISH)
}

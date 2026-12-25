package nl.documind.app.work

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.DocumentVerwerker
import nl.documind.app.data.db.VerwerkStatus
import nl.documind.app.ocr.TesseractOcr

/**
 * Leest op de achtergrond de tekst van alle documenten die nog niet klaar zijn.
 * - Draait als "voorgronddienst" met een melding, zodat Android hem niet halverwege stopt.
 * - Pakt ook documenten op die tijdens het werk geïmporteerd worden.
 * - Afgebroken (telefoon herstart, app gestopt)? WorkManager start hem opnieuw; de verwerker gaat verder waar hij was.
 */
class TekstLeesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DocuMindApp).container
        val verwerker = container.documentVerwerker
        val repository = container.documentRepository
        val zoekModel = container.zoekModel
        suspend fun vectorenNodig() = zoekModel.beschikbaar && verwerker.aantalZonderVector() > 0

        // Niets te doen? Dan meteen klaar, zonder melding.
        if (repository.nogTeVerwerken().isEmpty() && !vectorenNodig()) return Result.success()

        toonMelding(foregroundInfo(applicationContext.getString(R.string.melding_starten), 0, 0))
        do {
            // Wat na het lezen nog in de rij staat, lukt nu niet: daar niet op wachten
            val blijftLiggen = leesDocumenten(verwerker, repository).intersect(repository.nogTeVerwerken().toSet())
            // 4. Zoeken op betekenis: vectoren voor nieuwe stukken (alleen als het zoekmodel er is).
            // Bij een dik boek duurt dat minuten; een document dat intussen toegevoegd wordt, gaat voor.
            val titel = applicationContext.getString(R.string.melding_vectoren)
            val opnieuw = vectorenNodig() &&
                verwerker.maakVectoren(zoekModel, ietsAnders = { repository.nogTeVerwerken().any { it !in blijftLiggen } }) { klaar, totaal -> toonMelding(foregroundInfo(titel, klaar, totaal)) }
        } while (opnieuw)
        return Result.success()
    }

    /** Tekst, OCR en indeling van alles wat wacht, elk document één keer; geeft terug welke het waren. */
    private suspend fun leesDocumenten(verwerker: DocumentVerwerker, repository: DocumentRepository): Set<Long> {
        val geprobeerd = mutableSetOf<Long>()
        // OCR-motor pas starten als hij nodig is, en na afloop altijd weer opruimen (geheugen)
        val ocr = lazy { TesseractOcr(applicationContext) }
        try {
            while (true) {
                val volgende = repository.nogTeVerwerken().firstOrNull { it !in geprobeerd } ?: break
                geprobeerd += volgende
                val document = repository.haalDocument(volgende) ?: continue
                val titel = document.titel

                // 1. Echte PDF-tekst lezen
                if (document.verwerkStatus in listOf(VerwerkStatus.WACHT.name, VerwerkStatus.BEZIG.name)) {
                    verwerker.leesTekst(volgende) { klaar, totaal -> toonMelding(foregroundInfo(titel, klaar, totaal)) }
                }
                // 2. Pagina's zonder tekst met OCR herkennen
                if (repository.haalDocument(volgende)?.verwerkStatus == VerwerkStatus.OCR.name) {
                    val ocrTitel = applicationContext.getString(R.string.melding_ocr, titel)
                    // Een scan van een dik boek duurt lang: een korter document dat erbij komt, gaat voor
                    val korter: suspend () -> Boolean = { repository.nogTeVerwerken().takeWhile { it != volgende }.any { it !in geprobeerd } }
                    verwerker.herkenLegePaginas(volgende, herken = { ocr.value.herken(it) }, ietsAnders = korter) { klaar, totaal ->
                        toonMelding(foregroundInfo(ocrTitel, klaar, totaal))
                    }
                    if (repository.haalDocument(volgende)?.verwerkStatus == VerwerkStatus.OCR.name) geprobeerd -= volgende // straks verder
                }
                // 3. Inhoudsopgave en tekststukken
                if (repository.haalDocument(volgende)?.verwerkStatus == VerwerkStatus.STRUCTUUR.name) {
                    toonMelding(foregroundInfo(applicationContext.getString(R.string.melding_structuur, titel), 0, 0))
                    verwerker.bouwStructuur(volgende)
                }
            }
        } finally {
            if (ocr.isInitialized()) ocr.value.close()
        }
        return geprobeerd
    }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        foregroundInfo(applicationContext.getString(R.string.melding_starten), 0, 0)

    private fun foregroundInfo(titel: String, klaar: Int, totaal: Int): ForegroundInfo {
        val ctx = applicationContext
        val tekst = if (totaal > 0) ctx.getString(R.string.melding_voortgang, titel, klaar, totaal) else titel
        return werkMelding(ctx, MELDING_ID, R.drawable.ic_onderdeel_documenten, ctx.getString(R.string.melding_titel), tekst, klaar, totaal)
    }

    companion object {
        private const val WERK_NAAM = "tekst-lezen"
        internal const val KANAAL = "verwerking"
        private const val MELDING_ID = 1001

        /** Meldingskanaal aanmaken (één keer; daarna doet Android niets). */
        fun maakKanaal(context: Context) {
            val kanaal = NotificationChannel(KANAAL, context.getString(R.string.melding_kanaal), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.melding_kanaal_uitleg)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(kanaal)
        }

        /**
         * Start het tekst lezen (of zet het achter een lopende ronde).
         * Veilig om vaak aan te roepen: is er niets te doen, dan stopt de taak meteen.
         */
        fun start(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                WERK_NAAM,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<TekstLeesWorker>().build(),
            )
        }
    }
}

/** Stille melding met voortgangsbalk voor lang werk op de achtergrond ([totaal] 0 = nog onbekend). */
internal fun werkMelding(ctx: Context, id: Int, @DrawableRes icoon: Int, titel: String, tekst: String, klaar: Int, totaal: Int): ForegroundInfo {
    val melding: Notification = NotificationCompat.Builder(ctx, TekstLeesWorker.KANAAL)
        .setSmallIcon(icoon)
        .setContentTitle(titel)
        .setContentText(tekst)
        .setProgress(totaal, klaar, totaal == 0)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .build()
    return ForegroundInfo(id, melding, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
}

/**
 * Als [CoroutineWorker.setForeground], maar werkt door als Android de melding weigert. Dat gebeurt na 6 uur
 * achter elkaar, of als het werk herstart terwijl de app dicht is. Zonder melding krijgt het werk ± 10 minuten
 * per keer; daarna plant WorkManager het opnieuw en gaat het verder waar het was.
 */
internal suspend fun CoroutineWorker.toonMelding(melding: ForegroundInfo) {
    try {
        setForeground(melding)
    } catch (e: ForegroundServiceStartNotAllowedException) {
        Log.i("DocuMindWerk", "Verder zonder melding: ${e.message}")
    }
}

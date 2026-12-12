package nl.documind.app.work

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import nl.documind.app.DocuMindApp
import nl.documind.app.R

/** Wat de app van een document kan maken. Staat in een route, dus de naam moet bij verkleinen (R8) blijven bestaan. */
@Keep
enum class Studiesoort { SAMENVATTING, FLASHCARDS }

/** Maakt op de achtergrond één samenvatting (6.1) of stapel flashcards (6.2), met een melding. Afgebroken? Dan later verder waar het was. */
class StudieWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val id = inputData.getLong(ID, 0)
    private val soort = Studiesoort.entries[inputData.getInt(SOORT, 0)]

    override suspend fun doWork(): Result {
        val container = (applicationContext as DocuMindApp).container
        val titel = when (soort) {
            Studiesoort.SAMENVATTING -> container.samenvatter.naam(id)
            Studiesoort.FLASHCARDS -> container.kaartjes.naam(id)
        } ?: return Result.success() // intussen verwijderd
        setForeground(melding(titel, 0, 0))
        return try {
            val voortgang: suspend (Int, Int) -> Unit = { klaar, totaal ->
                setProgress(workDataOf(KLAAR to klaar, TOTAAL to totaal))
                setForeground(melding(titel, klaar, totaal))
            }
            when (soort) {
                Studiesoort.SAMENVATTING -> container.samenvatter.maak(id, voortgang)
                Studiesoort.FLASHCARDS -> container.kaartjes.maak(id, voortgang)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("DocuMindStudie", "$soort gestopt", e)
            Result.failure(workDataOf(FOUT to (e.message ?: e.javaClass.simpleName)))
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = melding("", 0, 0)

    private fun melding(titel: String, klaar: Int, totaal: Int): ForegroundInfo {
        val ctx = applicationContext
        val tekst = if (totaal > 0) ctx.getString(R.string.melding_studie_stap, titel, klaar, totaal) else titel
        val (icoon, kop) = when (soort) {
            Studiesoort.SAMENVATTING -> R.drawable.ic_onderdeel_samenvatting to R.string.melding_samenvatten
            Studiesoort.FLASHCARDS -> R.drawable.ic_onderdeel_flashcards to R.string.melding_flashcards
        }
        // Even en oneven nummers, zodat een samenvatting en een stapel elkaars melding niet overschrijven
        return werkMelding(ctx, MELDING_ID + id.toInt() * 2 + soort.ordinal, icoon, ctx.getString(kop), tekst, klaar, totaal)
    }

    companion object {
        private const val ID = "id"
        private const val SOORT = "soort"
        const val KLAAR = "klaar"
        const val TOTAAL = "totaal"
        const val FOUT = "fout"
        private const val MELDING_ID = 2000

        private fun naam(soort: Studiesoort, id: Long) = "$soort-$id"

        fun start(context: Context, soort: Studiesoort, id: Long) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                naam(soort, id), ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<StudieWorker>().setInputData(workDataOf(ID to id, SOORT to soort.ordinal)).build(),
            )
        }

        fun stop(context: Context, soort: Studiesoort, id: Long) {
            WorkManager.getInstance(context).cancelUniqueWork(naam(soort, id))
        }

        fun volg(context: Context, soort: Studiesoort, id: Long): Flow<WorkInfo?> =
            WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(naam(soort, id)).map { it.lastOrNull() }
    }
}

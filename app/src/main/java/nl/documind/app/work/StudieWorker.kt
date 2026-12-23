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

/** Wat je van een document kunt maken. Staat in een route, dus de naam moet bij verkleinen (R8) blijven bestaan. */
@Keep
enum class Studiesoort { SAMENVATTING, FLASHCARDS }

/** Maakt op de achtergrond één samenvatting (6.1), met een melding. Afgebroken? Dan later verder waar het was. */
class StudieWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val id = inputData.getLong(ID, 0)

    override suspend fun doWork(): Result {
        val container = (applicationContext as DocuMindApp).container
        // Oude taak uit versie 1.0: de app maakt geen kaartjes meer met AI
        if (inputData.getInt(SOORT, 0) != Studiesoort.SAMENVATTING.ordinal) return Result.success()
        val titel = container.samenvatter.naam(id) ?: return Result.success() // intussen verwijderd
        setForeground(melding(titel, 0, 0))
        return try {
            container.samenvatter.maak(id) { klaar, totaal ->
                setProgress(workDataOf(KLAAR to klaar, TOTAAL to totaal))
                setForeground(melding(titel, klaar, totaal))
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("DocuMindStudie", "Samenvatten gestopt", e)
            Result.failure(workDataOf(FOUT to (e.message ?: e.javaClass.simpleName)))
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = melding("", 0, 0)

    private fun melding(titel: String, klaar: Int, totaal: Int): ForegroundInfo {
        val ctx = applicationContext
        val tekst = if (totaal > 0) ctx.getString(R.string.melding_studie_stap, titel, klaar, totaal) else titel
        return werkMelding(ctx, MELDING_ID + id.toInt(), R.drawable.ic_onderdeel_samenvatting, ctx.getString(R.string.melding_samenvatten), tekst, klaar, totaal)
    }

    companion object {
        private const val ID = "id"
        private const val SOORT = "soort"
        const val KLAAR = "klaar"
        const val TOTAAL = "totaal"
        const val FOUT = "fout"
        private const val MELDING_ID = 2000

        private fun naam(id: Long) = "${Studiesoort.SAMENVATTING}-$id"

        fun start(context: Context, id: Long) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                naam(id), ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<StudieWorker>().setInputData(workDataOf(ID to id)).build(),
            )
        }

        fun stop(context: Context, id: Long) {
            WorkManager.getInstance(context).cancelUniqueWork(naam(id))
        }

        fun volg(context: Context, id: Long): Flow<WorkInfo?> =
            WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(naam(id)).map { it.lastOrNull() }
    }
}

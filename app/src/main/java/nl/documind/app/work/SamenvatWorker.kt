package nl.documind.app.work

import android.content.Context
import android.util.Log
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

/** Vat op de achtergrond één document samen (6.1), met een melding. Afgebroken? Dan later verder waar het was. */
class SamenvatWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as DocuMindApp).container
        val documentId = inputData.getLong(DOCUMENT, 0)
        val titel = container.documentRepository.haalDocument(documentId)?.titel ?: return Result.success()
        setForeground(melding(titel, 0, 0))
        return try {
            container.samenvatter.maak(documentId) { klaar, totaal ->
                setProgress(workDataOf(KLAAR to klaar, TOTAAL to totaal))
                setForeground(melding(titel, klaar, totaal))
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("DocuMindSamenvatten", "Samenvatten gestopt", e)
            Result.failure(workDataOf(FOUT to (e.message ?: e.javaClass.simpleName)))
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = melding("", 0, 0)

    private fun melding(titel: String, klaar: Int, totaal: Int): ForegroundInfo {
        val ctx = applicationContext
        val tekst = if (totaal > 0) ctx.getString(R.string.melding_samenvatten_stap, titel, klaar, totaal) else titel
        return werkMelding(ctx, MELDING_ID, R.drawable.ic_onderdeel_samenvatting, ctx.getString(R.string.melding_samenvatten), tekst, klaar, totaal)
    }

    companion object {
        private const val DOCUMENT = "documentId"
        const val KLAAR = "klaar"
        const val TOTAAL = "totaal"
        const val FOUT = "fout"
        private const val MELDING_ID = 1002

        private fun naam(documentId: Long) = "samenvatten-$documentId"

        fun start(context: Context, documentId: Long) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                naam(documentId), ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<SamenvatWorker>().setInputData(workDataOf(DOCUMENT to documentId)).build(),
            )
        }

        fun stop(context: Context, documentId: Long) {
            WorkManager.getInstance(context).cancelUniqueWork(naam(documentId))
        }

        fun volg(context: Context, documentId: Long): Flow<WorkInfo?> =
            WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(naam(documentId)).map { it.lastOrNull() }
    }
}

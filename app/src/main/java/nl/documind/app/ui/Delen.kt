package nl.documind.app.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.documind.app.R
import nl.documind.app.data.db.NotitieEntity
import java.io.File

/**
 * Delen via het Android-deelmenu (mail, WhatsApp, Drive, Bluetooth …).
 * PDF's staan in de privé map van de app; voor het delen maken we een kopie met een leesbare naam
 * ("Omgevingsbesluit.pdf" in plaats van "3f2a….pdf") en geven die door via een FileProvider:
 * de andere app krijgt alleen tijdelijk leesrecht op precies dat bestand.
 */
object Delen {

    private const val MAP = "delen"

    /** Deelt één of meer PDF's: [documenten] = (bestand, titel). */
    suspend fun pdfs(context: Context, documenten: List<Pair<File, String>>) {
        if (documenten.isEmpty()) return
        val uris = withContext(Dispatchers.IO) {
            val map = File(context.cacheDir, MAP).apply { mkdirs() }
            // Oude kopieën (ouder dan een uur) opruimen; nieuwere kan een andere app nog aan het lezen zijn
            val uurGeleden = System.currentTimeMillis() - 60 * 60 * 1000
            map.listFiles()?.filter { it.lastModified() < uurGeleden }?.forEach { it.deleteRecursively() }
            // Elke deelactie een eigen submap, zodat dezelfde naam twee keer kan
            val doel = File(map, System.nanoTime().toString()).apply { mkdirs() }
            val gebruikt = mutableSetOf<String>()
            documenten.mapNotNull { (bestand, titel) ->
                if (!bestand.exists()) return@mapNotNull null
                val naam = uniek(bestandsnaam(titel), gebruikt)
                val kopie = File(doel, naam)
                bestand.copyTo(kopie, overwrite = true)
                FileProvider.getUriForFile(context, context.packageName + ".bestanden", kopie)
            }
        }
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(uris))
        }.apply {
            type = "application/pdf"
            // ClipData zorgt dat de leesrechten echt meegaan naar de gekozen app
            clipData = ClipData.newUri(context.contentResolver, documenten.first().second, uris.first()).also { c ->
                uris.drop(1).forEach { c.addItem(ClipData.Item(it)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        start(context, intent)
    }

    /** Deelt gewone tekst (bijv. notities, later samenvattingen). */
    fun tekst(context: Context, onderwerp: String, tekst: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, onderwerp)
            putExtra(Intent.EXTRA_TEXT, tekst)
        }
        start(context, intent)
    }

    private fun start(context: Context, intent: Intent) {
        val kiezer = Intent.createChooser(intent, context.getString(R.string.delen_via))
        if (context !is android.app.Activity) kiezer.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(kiezer)
    }

    /** Veilige bestandsnaam uit een titel: geen tekens die Android/Windows niet toestaan, hoogstens 80 tekens. */
    fun bestandsnaam(titel: String): String {
        val schoon = titel.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim().take(80).trim()
        return (schoon.ifEmpty { "document" }) + ".pdf"
    }

    private fun uniek(naam: String, gebruikt: MutableSet<String>): String {
        var kandidaat = naam
        var i = 2
        while (!gebruikt.add(kandidaat.lowercase())) kandidaat = naam.removeSuffix(".pdf") + " ($i).pdf".also { i++ }
        return kandidaat
    }

    /**
     * Bladwijzers en notities als leesbare tekst, op paginavolgorde.
     * [pagina] maakt het label ("Pagina 3"), [bladwijzer] het woord voor een bladwijzer.
     */
    fun notitiesAlsTekst(
        titel: String,
        bladwijzers: Set<Int>,
        notities: List<NotitieEntity>,
        pagina: (Int) -> String,
        bladwijzer: String,
    ): String = buildString {
        append(titel).append('\n')
        val regels = (bladwijzers.map { it to null } + notities.map { it.paginaNr to it }).sortedBy { it.first }
        regels.forEach { (p, notitie) ->
            append('\n').append(pagina(p))
            if (notitie == null) append(" – ").append(bladwijzer).append('\n')
            else append(":\n").append(notitie.tekst.trim()).append('\n')
        }
    }.trimEnd()
}

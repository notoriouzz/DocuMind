package nl.documind.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// DAO = "Data Access Object": de vragen (queries) die de app aan de database stelt.
// Een Flow geeft automatisch een nieuwe lijst zodra de gegevens veranderen; het scherm volgt vanzelf.

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documenten ORDER BY toegevoegdOp DESC")
    fun volgAlle(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documenten WHERE id = :id")
    fun volg(id: Long): Flow<DocumentEntity?>

    @Query("SELECT * FROM documenten WHERE id = :id")
    suspend fun haal(id: Long): DocumentEntity?

    @Query("SELECT * FROM documenten WHERE hash = :hash LIMIT 1")
    suspend fun zoekOpHash(hash: String): DocumentEntity?

    @Insert
    suspend fun voegToe(document: DocumentEntity): Long

    @Update
    suspend fun werkBij(document: DocumentEntity)

    @Delete
    suspend fun verwijder(document: DocumentEntity)

    @Query("UPDATE documenten SET titel = :titel WHERE id = :id")
    suspend fun zetTitel(id: Long, titel: String)

    @Query("UPDATE documenten SET favoriet = :favoriet WHERE id = :id")
    suspend fun zetFavoriet(id: Long, favoriet: Boolean)

    @Query("UPDATE documenten SET mapId = :mapId WHERE id = :id")
    suspend fun zetMap(id: Long, mapId: Long?)

    /** [geopendOp] null = het document is niet geopend, alleen de plek verandert (voorlezen). */
    @Query("UPDATE documenten SET laatstePagina = :pagina, laatstGeopendOp = COALESCE(:geopendOp, laatstGeopendOp) WHERE id = :id")
    suspend fun zetLeespositie(id: Long, pagina: Int, geopendOp: Long?)

    @Query("SELECT COALESCE(SUM(grootteBytes), 0) FROM documenten")
    fun volgTotaleGrootte(): Flow<Long>

    /** Alle klaar-documenten opnieuw laten indelen (na een betere koppen-/stukkenherkenning). */
    @Query("UPDATE documenten SET verwerkStatus = 'STRUCTUUR' WHERE verwerkStatus = 'KLAAR'")
    suspend fun allesOpnieuwIndelen(): Int

    @Query("UPDATE documenten SET verwerkStatus = :status, verwerktePaginas = :aantal WHERE id = :id")
    suspend fun zetVerwerking(id: Long, status: String, aantal: Int)

    /** Documenten die nog (verder) gelezen moeten worden, het kortste eerst: een brief wacht niet op een boek. Mislukte (FOUT) niet automatisch opnieuw. */
    @Query("SELECT id FROM documenten WHERE verwerkStatus IN ('WACHT', 'BEZIG', 'OCR', 'STRUCTUUR') ORDER BY aantalPaginas, toegevoegdOp")
    suspend fun nogTeVerwerken(): List<Long>

    /** Hoeveel documenten nog niet (helemaal) gelezen zijn, dus ook nog niet helemaal te doorzoeken. */
    @Query("SELECT COUNT(*) FROM documenten WHERE verwerkStatus != 'KLAAR'")
    fun volgNietGelezen(): Flow<Int>
}

@Dao
interface PaginaDao {
    /** Toevoegen of bijwerken. (Niet REPLACE: dan houdt SQLite de zoekindex niet goed bij.) */
    @Upsert
    suspend fun bewaar(paginas: List<PaginaEntity>)

    @Query("SELECT COUNT(*) FROM paginas WHERE documentId = :documentId")
    suspend fun aantal(documentId: Long): Int

    /** Hoogste opgeslagen paginanummer, of -1 als er nog niets is (om te hervatten). */
    @Query("SELECT COALESCE(MAX(paginaNr), -1) FROM paginas WHERE documentId = :documentId")
    suspend fun laatstePagina(documentId: Long): Int

    @Query("SELECT * FROM paginas WHERE documentId = :documentId AND paginaNr = :paginaNr")
    suspend fun pagina(documentId: Long, paginaNr: Int): PaginaEntity?

    @Query("SELECT paginaNr FROM paginas WHERE documentId = :documentId AND bron = 'LEEG' ORDER BY paginaNr")
    suspend fun legePaginas(documentId: Long): List<Int>
}

@Dao
interface StructuurDao {
    @Query("SELECT * FROM koppen WHERE documentId = :documentId ORDER BY volgorde")
    fun volgKoppen(documentId: Long): Flow<List<KopEntity>>

    @Query("SELECT * FROM stukken WHERE documentId = :documentId ORDER BY volgorde")
    suspend fun stukken(documentId: Long): List<StukEntity>

    @Insert
    suspend fun voegKoppenToe(koppen: List<KopEntity>)

    @Insert
    suspend fun voegStukkenToe(stukken: List<StukEntity>)

    @Query("DELETE FROM koppen WHERE documentId = :documentId")
    suspend fun wisKoppen(documentId: Long)

    @Query("DELETE FROM stukken WHERE documentId = :documentId")
    suspend fun wisStukken(documentId: Long)

    /** Pagina's in volgorde, in porties (om geheugen te sparen bij grote documenten). */
    @Query("SELECT * FROM paginas WHERE documentId = :documentId AND paginaNr >= :vanaf ORDER BY paginaNr LIMIT :aantal")
    suspend fun paginas(documentId: Long, vanaf: Int, aantal: Int): List<PaginaEntity>
}

/** Eén zoektreffer: een pagina met een stukje tekst eromheen (treffers tussen [Zoektreffer.BEGIN] en [Zoektreffer.EIND]). */
data class Zoektreffer(
    val documentId: Long,
    val paginaNr: Int,
    val titel: String,
    val fragment: String,
) {
    companion object {
        const val BEGIN = "\u0002"
        const val EIND = "\u0003"
    }
}

data class DocumentAantal(val documentId: Long, val aantal: Int)

@Dao
interface ZoekDao {
    /**
     * Zoeken in alle documenten: van elk document de eerste [perDocument] pagina's, zodat één dik boek de rest niet verdringt.
     * [vraag] is een FTS-vraag, zie [nl.documind.app.data.ZoekVraag].
     */
    @Query(
        """SELECT p.documentId AS documentId, p.paginaNr AS paginaNr, d.titel AS titel,
                  snippet(paginas_fts, char(2), char(3), '…', -1, 16) AS fragment
           FROM paginas_fts
           JOIN paginas p ON p.rowid = paginas_fts.docid
           JOIN documenten d ON d.id = p.documentId
           WHERE paginas_fts MATCH :vraag AND paginas_fts.docid IN (
               SELECT rij FROM (
                   SELECT q.rowid AS rij, ROW_NUMBER() OVER (PARTITION BY q.documentId ORDER BY q.paginaNr) AS nr
                   FROM paginas_fts JOIN paginas q ON q.rowid = paginas_fts.docid WHERE paginas_fts MATCH :vraag
               ) WHERE nr <= :perDocument)
           ORDER BY d.titel COLLATE NOCASE, p.documentId, p.paginaNr"""
    )
    suspend fun zoek(vraag: String, perDocument: Int): List<Zoektreffer>

    /** Op hoeveel pagina's van elk document alle zoekwoorden voorkomen. */
    @Query(
        """SELECT p.documentId AS documentId, COUNT(*) AS aantal FROM paginas_fts
           JOIN paginas p ON p.rowid = paginas_fts.docid
           WHERE paginas_fts MATCH :vraag GROUP BY p.documentId"""
    )
    suspend fun tel(vraag: String): List<DocumentAantal>

    /** Paginanummers (0-based) binnen één document waarop alle zoekwoorden voorkomen. */
    @Query(
        """SELECT p.paginaNr FROM paginas_fts
           JOIN paginas p ON p.rowid = paginas_fts.docid
           WHERE paginas_fts MATCH :vraag AND p.documentId = :documentId
           ORDER BY p.paginaNr"""
    )
    suspend fun paginasMetTreffer(documentId: Long, vraag: String): List<Int>
}

@Dao
interface MapDao {
    @Query("SELECT * FROM mappen ORDER BY naam COLLATE NOCASE")
    fun volgAlle(): Flow<List<MapEntity>>

    @Query("SELECT * FROM mappen WHERE naam = :naam COLLATE NOCASE LIMIT 1")
    suspend fun zoekOpNaam(naam: String): MapEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun voegToe(map: MapEntity): Long

    @Query("UPDATE mappen SET naam = :naam WHERE id = :id")
    suspend fun zetNaam(id: Long, naam: String)

    @Query("DELETE FROM mappen WHERE id = :id")
    suspend fun verwijder(id: Long)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY naam COLLATE NOCASE")
    fun volgAlle(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE naam = :naam COLLATE NOCASE LIMIT 1")
    suspend fun zoekOpNaam(naam: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun voegToe(tag: TagEntity): Long

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun verwijder(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun koppel(koppeling: DocumentTagEntity)

    @Query("DELETE FROM document_tags WHERE documentId = :documentId AND tagId = :tagId")
    suspend fun ontkoppel(documentId: Long, tagId: Long)

    @Query("SELECT t.* FROM tags t JOIN document_tags dt ON dt.tagId = t.id WHERE dt.documentId = :documentId ORDER BY t.naam COLLATE NOCASE")
    fun volgTagsVan(documentId: Long): Flow<List<TagEntity>>

    /** Alle koppelingen; handig om de bibliotheek op tag te filteren. */
    @Query("SELECT * FROM document_tags")
    fun volgKoppelingen(): Flow<List<DocumentTagEntity>>
}

@Dao
interface NotitieDao {
    // ---------- Bladwijzers ----------
    @Query("SELECT * FROM bladwijzers WHERE documentId = :documentId ORDER BY paginaNr")
    fun volgBladwijzers(documentId: Long): Flow<List<BladwijzerEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun voegBladwijzerToe(bladwijzer: BladwijzerEntity)

    @Query("DELETE FROM bladwijzers WHERE documentId = :documentId AND paginaNr = :paginaNr")
    suspend fun verwijderBladwijzer(documentId: Long, paginaNr: Int)

    // ---------- Notities ----------
    @Query("SELECT * FROM notities WHERE documentId = :documentId ORDER BY paginaNr, aangemaaktOp")
    fun volgNotities(documentId: Long): Flow<List<NotitieEntity>>

    @Insert
    suspend fun voegNotitieToe(notitie: NotitieEntity): Long

    @Query("UPDATE notities SET tekst = :tekst, gewijzigdOp = :tijd WHERE id = :id")
    suspend fun werkNotitieBij(id: Long, tekst: String, tijd: Long)

    @Query("DELETE FROM notities WHERE id = :id")
    suspend fun verwijderNotitie(id: Long)

    // ---------- Markeerwoorden ----------
    @Query("SELECT * FROM markeerwoorden WHERE documentId = :documentId ORDER BY woord COLLATE NOCASE")
    fun volgMarkeerwoorden(documentId: Long): Flow<List<MarkeerwoordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun voegMarkeerwoordToe(woord: MarkeerwoordEntity)

    @Query("DELETE FROM markeerwoorden WHERE id = :id")
    suspend fun verwijderMarkeerwoord(id: Long)

}

/** Gesprek met het laatste bericht, voor de lijst. */
data class GesprekOverzicht(
    val id: Long,
    val titel: String,
    val gewijzigdOp: Long,
    val aantal: Int,
    val laatste: String?,
)

@Dao
interface ChatDao {
    @Query(
        "SELECT g.id, g.titel, g.gewijzigdOp, " +
            "(SELECT COUNT(*) FROM berichten b WHERE b.gesprekId = g.id) AS aantal, " +
            "(SELECT b.tekst FROM berichten b WHERE b.gesprekId = g.id ORDER BY b.id DESC LIMIT 1) AS laatste " +
            "FROM gesprekken g ORDER BY g.gewijzigdOp DESC"
    )
    fun volgGesprekken(): Flow<List<GesprekOverzicht>>

    @Query("SELECT * FROM gesprekken WHERE id = :id")
    suspend fun gesprek(id: Long): GesprekEntity?

    @Query("SELECT * FROM gesprekken WHERE id = :id")
    fun volgGesprek(id: Long): Flow<GesprekEntity?>

    @Query("SELECT * FROM berichten WHERE gesprekId = :gesprekId ORDER BY id")
    fun volgBerichten(gesprekId: Long): Flow<List<BerichtEntity>>

    @Query("SELECT * FROM berichten WHERE gesprekId = :gesprekId ORDER BY id")
    suspend fun berichten(gesprekId: Long): List<BerichtEntity>

    /** Het laatste gesprek dat met deze samenvatting begon. */
    @Query("SELECT g.id FROM gesprekken g JOIN berichten b ON b.gesprekId = g.id WHERE g.documentId = :documentId AND b.vanGebruiker = 0 AND b.tekst = :samenvatting ORDER BY g.gewijzigdOp DESC LIMIT 1")
    suspend fun gesprekOver(documentId: Long, samenvatting: String): Long?

    @Insert
    suspend fun voegGesprekToe(gesprek: GesprekEntity): Long

    @Insert
    suspend fun voegBerichtToe(bericht: BerichtEntity): Long

    @Query("UPDATE gesprekken SET gewijzigdOp = :tijd WHERE id = :id")
    suspend fun raakAan(id: Long, tijd: Long)

    @Query("UPDATE gesprekken SET titel = :titel WHERE id = :id")
    suspend fun zetTitel(id: Long, titel: String)

    @Query("DELETE FROM gesprekken WHERE id = :id")
    suspend fun verwijderGesprek(id: Long)
}

/** Treffer in de stukken-index: id + ruwe matchinfo (zie [nl.documind.app.rag.Ophalen]). */
data class StukInfo(val id: Long, val documentId: Long, val info: ByteArray)

@Dao
interface OphaalDao {
    /** Stukken met minstens één zoekwoord, met matchinfo('pcnalx') om zelf te rangschikken. */
    @Query(
        """SELECT s.id AS id, s.documentId AS documentId, matchinfo(stukken_fts, 'pcnalx') AS info
           FROM stukken_fts JOIN stukken s ON s.id = stukken_fts.docid
           WHERE stukken_fts MATCH :vraag LIMIT :max"""
    )
    suspend fun treffers(vraag: String, max: Int): List<StukInfo>

    @Query(
        """SELECT s.id AS id, s.documentId AS documentId, matchinfo(stukken_fts, 'pcnalx') AS info
           FROM stukken_fts JOIN stukken s ON s.id = stukken_fts.docid
           WHERE stukken_fts MATCH :vraag AND s.documentId = :documentId LIMIT :max"""
    )
    suspend fun treffersIn(vraag: String, documentId: Long, max: Int): List<StukInfo>

    @Query("SELECT * FROM stukken WHERE id IN (:ids)")
    suspend fun stukken(ids: List<Long>): List<StukEntity>

    @Query("SELECT id, titel FROM documenten")
    suspend fun titels(): List<DocumentTitel>
}

data class DocumentTitel(val id: Long, val titel: String)

/** Samenvattingen in lagen (6.1). */
@Dao
interface SamenvattingDao {
    @Query("SELECT s.*, d.titel AS document FROM samenvattingen s JOIN documenten d ON d.id = s.documentId ORDER BY s.aangemaaktOp DESC")
    fun volgAlle(): Flow<List<SamenvattingRegel>>

    @Query("SELECT s.*, d.titel AS document FROM samenvattingen s JOIN documenten d ON d.id = s.documentId WHERE s.id = :id")
    fun volg(id: Long): Flow<SamenvattingRegel?>

    @Query("SELECT * FROM samenvatting_delen WHERE samenvattingId = :id ORDER BY laag, volgorde")
    fun volgDelen(id: Long): Flow<List<SamenvattingDeel>>

    @Query("SELECT * FROM samenvatting_delen WHERE samenvattingId = :id")
    suspend fun delen(id: Long): List<SamenvattingDeel>

    @Query("SELECT * FROM samenvattingen WHERE id = :id")
    suspend fun haal(id: Long): SamenvattingEntity?

    @Insert
    suspend fun voegToe(samenvatting: SamenvattingEntity): Long

    @Upsert
    suspend fun bewaar(deel: SamenvattingDeel)

    @Query("UPDATE samenvattingen SET naam = :naam WHERE id = :id")
    suspend fun hernoem(id: Long, naam: String)

    @Query("UPDATE samenvattingen SET klaar = 1 WHERE id = :id")
    suspend fun isKlaar(id: Long)

    @Query("DELETE FROM samenvatting_delen WHERE samenvattingId = :id")
    suspend fun wisDelen(id: Long)

    @Query("DELETE FROM samenvattingen WHERE id = :id")
    suspend fun verwijder(id: Long)
}

/** Flashcards (6.2). Een nieuw kaartje heeft volgende = 0 en is dus meteen aan de beurt. */
@Dao
interface KaartjeDao {
    @Query(STAPELS + "GROUP BY s.id ORDER BY s.aangemaaktOp DESC")
    fun volgStapels(nu: Long): Flow<List<StapelRegel>>

    @Query(STAPELS + "WHERE s.id = :id GROUP BY s.id")
    fun volgStapel(id: Long, nu: Long): Flow<StapelRegel?>

    @Insert
    suspend fun voegStapelToe(stapel: StapelEntity): Long

    @Query("UPDATE stapels SET naam = :naam WHERE id = :id")
    suspend fun hernoem(id: Long, naam: String)

    @Query("UPDATE stapels SET score = :score WHERE id = :id")
    suspend fun zetScore(id: Long, score: Int)

    @Query("DELETE FROM stapels WHERE id = :id")
    suspend fun verwijder(id: Long)

    @Query("SELECT * FROM kaartjes WHERE stapelId = :stapelId ORDER BY id")
    fun volgKaartjes(stapelId: Long): Flow<List<KaartjeEntity>>

    /** Aan de beurt, eerst wat je al kent en dan nieuwe; [stapelId] 0 = alle stapels. */
    @Query("SELECT k.*, s.documentId FROM kaartjes k JOIN stapels s ON s.id = k.stapelId WHERE k.volgende <= :nu AND (:stapelId = 0 OR k.stapelId = :stapelId) ORDER BY k.laatst = 0, k.volgende, k.id LIMIT :max")
    suspend fun aanDeBeurt(stapelId: Long, nu: Long, max: Int): List<KaartjeRegel>

    @Insert
    suspend fun voegToe(kaartjes: List<KaartjeEntity>)

    @Update
    suspend fun werkBij(kaartje: KaartjeEntity)

    @Query("UPDATE kaartjes SET vraag = :vraag, antwoord = :antwoord WHERE id = :id")
    suspend fun wijzigTekst(id: Long, vraag: String, antwoord: String)

    @Query("DELETE FROM kaartjes WHERE id = :id")
    suspend fun verwijderKaartje(id: Long)

    private companion object {
        const val STAPELS = "SELECT s.*, d.titel AS document, COUNT(k.id) AS totaal, COALESCE(SUM(k.volgende <= :nu), 0) AS aanDeBeurt " +
            "FROM stapels s LEFT JOIN documenten d ON d.id = s.documentId LEFT JOIN kaartjes k ON k.stapelId = s.id "
    }
}

/** Stapel met de titel van het document (null = hoort niet bij een document) en hoeveel kaartjes er zijn en nu aan de beurt zijn. */
data class StapelRegel(@Embedded val stapel: StapelEntity, val document: String?, val totaal: Int, val aanDeBeurt: Int)

data class KaartjeRegel(@Embedded val kaartje: KaartjeEntity, val documentId: Long?)

/** Samenvatting met de titel van het document erbij. */
data class SamenvattingRegel(@Embedded val samenvatting: SamenvattingEntity, val document: String)

/** Betekenis-vectoren van de tekststukken (5.7). */
@Dao
interface VectorDao {
    /** Stukken die nog geen vector hebben (nieuw document, of zoekmodel net geïmporteerd). */
    @Query("SELECT s.id AS id, s.context AS context, s.tekst AS tekst FROM stukken s LEFT JOIN stukvectoren v ON v.stukId = s.id WHERE v.stukId IS NULL ORDER BY s.id LIMIT :max")
    suspend fun zonderVector(max: Int): List<StukTekst>

    @Query("SELECT COUNT(*) FROM stukken s LEFT JOIN stukvectoren v ON v.stukId = s.id WHERE v.stukId IS NULL")
    suspend fun aantalZonderVector(): Int

    @Query("SELECT COUNT(*) FROM stukvectoren")
    fun volgAantal(): Flow<Int>

    @Query("SELECT COUNT(*) FROM stukken")
    fun volgAantalStukken(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun voegToe(vectoren: List<StukVectorEntity>)

    /** Alle vectoren, in porties: [na] = het laatste stukId van de vorige portie. */
    @Query("SELECT * FROM stukvectoren WHERE stukId > :na ORDER BY stukId LIMIT :max")
    suspend fun portie(na: Long, max: Int): List<StukVectorEntity>

    @Query("SELECT v.* FROM stukvectoren v JOIN stukken s ON s.id = v.stukId WHERE s.documentId = :documentId")
    suspend fun van(documentId: Long): List<StukVectorEntity>

    /** Ander zoekmodel = andere getallen: alles opnieuw berekenen. */
    @Query("DELETE FROM stukvectoren")
    suspend fun wisAlles()
}

data class StukTekst(val id: Long, val context: String, val tekst: String)

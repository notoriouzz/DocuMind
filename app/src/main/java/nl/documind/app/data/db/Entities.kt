package nl.documind.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey
import nl.documind.app.study.Geheugen

// Tabellen van de database. Elke klasse met @Entity is één tabel; elk veld is een kolom.

/** Een geïmporteerde PDF. Het bestand zelf staat in de app-privé map ([bestandspad]). */
@Entity(
    tableName = "documenten",
    foreignKeys = [
        ForeignKey(
            entity = MapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.SET_NULL // map weg → document blijft, zonder map
        )
    ],
    indices = [Index("mapId"), Index(value = ["hash"], unique = true)]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titel: String,
    /** Oorspronkelijke bestandsnaam, bijv. "Burgerlijk Wetboek Boek 1.pdf". */
    val oorspronkelijkeNaam: String,
    /** Pad binnen de app-privé map, bijv. "documenten/3f2a….pdf". */
    val bestandspad: String,
    /** SHA-256 van de inhoud: dezelfde PDF wordt niet twee keer geïmporteerd. */
    val hash: String,
    val grootteBytes: Long,
    val aantalPaginas: Int,
    /** Tijdstippen in milliseconden sinds 1-1-1970 (System.currentTimeMillis). */
    val toegevoegdOp: Long,
    val laatstGeopendOp: Long? = null,
    /** Laatst gelezen pagina (0 = eerste pagina). */
    val laatstePagina: Int = 0,
    val favoriet: Boolean = false,
    val mapId: Long? = null,
    /** Stand van het tekst lezen (zie [VerwerkStatus]); als tekst opgeslagen. */
    @ColumnInfo(defaultValue = "WACHT") val verwerkStatus: String = VerwerkStatus.WACHT.name,
    /** Aantal pagina's waarvan de tekst al gelezen is. */
    @ColumnInfo(defaultValue = "0") val verwerktePaginas: Int = 0,
)

/** Stand van het tekst lezen van een document. */
enum class VerwerkStatus {
    WACHT, BEZIG,
    /** PDF-tekst gelezen; pagina's zonder tekst worden nu met OCR herkend. */
    OCR,
    /** Alle tekst is er; nu inhoudsopgave en tekststukken maken. */
    STRUCTUUR,
    KLAAR, FOUT,
}

/** Een kop uit de inhoudsopgave van een document (bijv. "Afdeling 10.3 Omgevingsvisies"). */
@Entity(
    tableName = "koppen",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("documentId")],
)
data class KopEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    /** Volgorde in het document. */
    val volgorde: Int,
    /** 1 = Boek … 6 = Artikel (zie KopHerkenner). */
    val niveau: Int,
    val titel: String,
    /** 0-based. */
    val paginaNr: Int,
)

/** Bladwijzer op een pagina. */
@Entity(
    tableName = "bladwijzers",
    primaryKeys = ["documentId", "paginaNr"],
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE)],
)
data class BladwijzerEntity(
    val documentId: Long,
    val paginaNr: Int,
    val aangemaaktOp: Long,
)

/** Notitie bij een pagina. */
@Entity(
    tableName = "notities",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("documentId")],
)
data class NotitieEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val paginaNr: Int,
    val tekst: String,
    val aangemaaktOp: Long,
    val gewijzigdOp: Long,
)

/** Woord dat in een document overal gekleurd wordt (eigen woordenlijst). */
@Entity(
    tableName = "markeerwoorden",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["documentId", "woord"], unique = true)],
)
data class MarkeerwoordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val woord: String,
    /** Kleur als ARGB-getal (zie Markeerkleur). */
    val kleur: Long,
    /** Gekozen door de AI (zo kun je die in één keer wissen, zonder je eigen woorden). */
    @ColumnInfo(defaultValue = "0") val doorAi: Boolean = false,
)

/** Een stuk tekst van ± 400 woorden, voor de AI (fase 5), met de pagina's waar het staat. */
@Entity(
    tableName = "stukken",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("documentId")],
)
data class StukEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val volgorde: Int,
    /** Eerste en laatste pagina (0-based) waar dit stuk op staat. */
    val paginaVan: Int,
    val paginaTot: Int,
    /** Kop-context, bijv. "Hoofdstuk 10 › Afdeling 10.3 › Artikel 10.7"; leeg als er geen kop is. */
    val context: String,
    val tekst: String,
)

/**
 * Betekenis-vector van een tekststuk (5.7, zoeken op betekenis): [ZoekModel.DIMENSIE] getallen als bytes.
 * Gaat automatisch mee weg als het stuk verdwijnt (bijv. bij opnieuw indelen).
 */
@Entity(
    tableName = "stukvectoren",
    foreignKeys = [ForeignKey(entity = StukEntity::class, parentColumns = ["id"], childColumns = ["stukId"], onDelete = ForeignKey.CASCADE)],
)
class StukVectorEntity(
    @PrimaryKey val stukId: Long,
    val vector: ByteArray,
)

/**
 * Zoekindex op de tekststukken (voor de AI, fase 5.3): kop-context en tekst.
 * Inhoud komt uit de tabel "stukken" (geen dubbele opslag); Room houdt hem bij met triggers.
 */
@Fts4(contentEntity = StukEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61, tokenizerArgs = ["remove_diacritics=1"])
@Entity(tableName = "stukken_fts")
data class StukFts(val context: String, val tekst: String)

/** Een samenvatting met een eigen naam (6.1). [keuze] = waarvan hij gemaakt is, zie [nl.documind.app.study.Keuze]. */
@Entity(
    tableName = "samenvattingen",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("documentId")],
)
data class SamenvattingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val naam: String,
    val keuze: String,
    /** 0-based. */
    val paginaVan: Int,
    val paginaTot: Int,
    val klaar: Boolean = false,
    val aangemaaktOp: Long,
)

/**
 * Eén stuk tekst van een samenvatting. [laag] 0 = het geheel, 1 = hoofdstuk, 2 = deel van een hoofdstuk.
 * [hoofdstuk] = [volgorde] van het hoofdstuk waar een deel bij hoort.
 */
@Entity(
    tableName = "samenvatting_delen",
    primaryKeys = ["samenvattingId", "laag", "volgorde"],
    foreignKeys = [ForeignKey(entity = SamenvattingEntity::class, parentColumns = ["id"], childColumns = ["samenvattingId"], onDelete = ForeignKey.CASCADE)],
)
data class SamenvattingDeel(
    val samenvattingId: Long,
    val laag: Int,
    val volgorde: Int,
    val hoofdstuk: Int,
    val titel: String,
    val paginaVan: Int,
    val paginaTot: Int,
    val tekst: String,
)

/** Een stapel flashcards met een eigen naam (6.2). [keuze] = waarvan hij gemaakt is, zie [nl.documind.app.study.Keuze]. */
@Entity(
    tableName = "stapels",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("documentId")],
)
data class StapelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val naam: String,
    val keuze: String,
    /** Beide niet meer in gebruik sinds de AI geen kaartjes meer maakt (12-2026). */
    val delenKlaar: Int = 0,
    val klaar: Boolean = false,
    val aangemaaktOp: Long,
    /** Percentage goed in de laatste quiz over deze stapel; null = nog niet gedaan. */
    val score: Int? = null,
)

/** Eén flashcard. [bronzin] staat letterlijk in het document, op pagina [paginaNr] (0-based); leeg als het antwoord zelf uit het document komt. */
@Entity(
    tableName = "kaartjes",
    foreignKeys = [ForeignKey(entity = StapelEntity::class, parentColumns = ["id"], childColumns = ["stapelId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("stapelId"), Index("volgende")],
)
data class KaartjeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stapelId: Long,
    val vraag: String,
    val antwoord: String,
    val bronzin: String,
    val paginaNr: Int,
    @Embedded val geheugen: Geheugen = Geheugen(),
)

/** Waar de tekst van een pagina vandaan komt. */
enum class TekstBron {
    /** Echte tekst uit de PDF. */
    PDF,
    /** Herkend met OCR (gescande pagina). */
    OCR,
    /** Nog geen tekst gevonden; kandidaat voor OCR. */
    LEEG,
}

/**
 * Zoekindex (FTS4) over de paginatekst. Room houdt hem met triggers vanzelf gelijk met [PaginaEntity].
 * unicode61 + remove_diacritics: "cafe" vindt ook "café", hoofdletters maken niet uit.
 */
@Fts4(contentEntity = PaginaEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61, tokenizerArgs = ["remove_diacritics=1"])
@Entity(tableName = "paginas_fts")
data class PaginaFts(val tekst: String)

/** De tekst van één pagina. Wordt verwijderd als het document verwijderd wordt. */
@Entity(
    tableName = "paginas",
    primaryKeys = ["documentId", "paginaNr"],
    foreignKeys = [
        ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class PaginaEntity(
    val documentId: Long,
    /** 0 = eerste pagina. */
    val paginaNr: Int,
    val tekst: String,
    /** Zie [TekstBron]. */
    val bron: String,
)

@Entity(tableName = "mappen", indices = [Index(value = ["naam"], unique = true)])
data class MapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val naam: String,
    val aangemaaktOp: Long,
)

@Entity(tableName = "tags", indices = [Index(value = ["naam"], unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val naam: String,
)

/** Koppeltabel: welk document heeft welke tag (veel-op-veel). */
@Entity(
    tableName = "document_tags",
    primaryKeys = ["documentId", "tagId"],
    foreignKeys = [
        ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TagEntity::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("tagId")]
)
data class DocumentTagEntity(
    val documentId: Long,
    @ColumnInfo(name = "tagId") val tagId: Long,
)

/**
 * Een AI-gesprek. [documentId] = gesprek over één document (fase 5.4); null = algemeen of over alle documenten.
 * [metDocumenten] = antwoorden met fragmenten uit de documenten (RAG, fase 5.3).
 */
@Entity(
    tableName = "gesprekken",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("documentId")],
)
data class GesprekEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titel: String,
    val aangemaaktOp: Long,
    val gewijzigdOp: Long,
    @ColumnInfo(defaultValue = "0") val metDocumenten: Boolean = false,
    val documentId: Long? = null,
    /** Gesprek over één pagina van het document (0-based); null = het hele document. */
    val pagina: Int? = null,
)

/** Eén bericht in een gesprek. [bronnen] = "documentId:pagina" gescheiden door ";" (fase 5.3), leeg = geen. */
@Entity(
    tableName = "berichten",
    foreignKeys = [ForeignKey(entity = GesprekEntity::class, parentColumns = ["id"], childColumns = ["gesprekId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("gesprekId")],
)
data class BerichtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gesprekId: Long,
    val vanGebruiker: Boolean,
    val tekst: String,
    val tijd: Long,
    @ColumnInfo(defaultValue = "") val bronnen: String = "",
)

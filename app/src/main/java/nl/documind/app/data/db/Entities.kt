package nl.documind.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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

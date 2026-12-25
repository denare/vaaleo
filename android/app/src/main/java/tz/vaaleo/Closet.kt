package tz.vaaleo

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID
import kotlinx.coroutines.flow.Flow

fun uuid() = UUID.randomUUID().toString()

@Entity
data class Piece(
    @PrimaryKey val id: String = uuid(),
    val name: String = "",
    val kind: Int = 0,
    val color: String = "",
    val print: Int = 0,
    val warmth: Int = 0,
    val dress: Int = 0,
    val status: Int = 0,
    val price: String = "",
    val photo: String = "",
    val coverage: Int = 0,
    val created: Long = System.currentTimeMillis(),
    val updated: Long = created,
    val subcategory: String = "",
    val secondaryColors: String = "",
    val material: String = "",
    val style: String = "",
    val weatherFit: String = "",
    val occasions: String = "",
) : java.io.Serializable

@Entity
data class Plan(
    @PrimaryKey val id: String = uuid(),
    val label: String = "",
    val start: String = "",
    val end: String = "",
    val city: String = "",
    val occasion: Int = 0,
    val code: Int = 0,
    val outside: Boolean = false,
    val notes: String = "",
) : java.io.Serializable

@Entity
data class Record(
    @PrimaryKey val key: String,
    val ids: String,
    val date: String,
    val worn: Boolean,
    val reason: String,
    val context: String,
    val time: Long = System.currentTimeMillis(),
) {
    fun contains(id: String) = id in ids.split(",")
}

@Entity
data class PreferenceSignal(
    @PrimaryKey val key: String,
    val score: Int,
    val updated: Long = System.currentTimeMillis(),
)

val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE Piece ADD COLUMN subcategory TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE Piece ADD COLUMN secondaryColors TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE Piece ADD COLUMN material TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE Piece ADD COLUMN style TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE Piece ADD COLUMN weatherFit TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE Piece ADD COLUMN occasions TEXT NOT NULL DEFAULT ''")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS PreferenceSignal (`key` TEXT NOT NULL, `score` INTEGER NOT NULL, `updated` INTEGER NOT NULL, PRIMARY KEY(`key`))"
            )
        }
    }

@Dao
abstract class Closet {
    @Query("SELECT * FROM Piece ORDER BY created DESC,id") abstract fun pieces(): Flow<List<Piece>>

    @Query("SELECT * FROM Plan ORDER BY start") abstract fun plans(): Flow<List<Plan>>

    @Query("SELECT * FROM Record ORDER BY time DESC") abstract fun records(): Flow<List<Record>>

    @Query("SELECT * FROM PreferenceSignal ORDER BY updated DESC")
    abstract fun signals(): Flow<List<PreferenceSignal>>

    @Query("SELECT * FROM PreferenceSignal WHERE `key` = :key LIMIT 1")
    protected abstract suspend fun signalByKey(key: String): PreferenceSignal?

    @Upsert abstract suspend fun saveSignal(s: PreferenceSignal)

    @Delete abstract suspend fun removeSignal(s: PreferenceSignal)

    @Query("DELETE FROM PreferenceSignal") abstract suspend fun clearSignals()

    @Upsert abstract suspend fun save(p: Piece)

    @Upsert abstract suspend fun save(p: Plan)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertLog(r: Record): Long

    @Query("SELECT * FROM Piece WHERE id IN (:ids) AND status = 0")
    protected abstract suspend fun available(ids: List<String>): List<Piece>

    // A click can arrive while Room is publishing a changed wardrobe.
    @Transaction
    open suspend fun log(r: Record) {
        val ids = r.ids.split(",")
        require(ids.size in 1..5 && ids.none { it.isBlank() })
        val matched = available(ids)
        require(matched.size == ids.size)
        if (insertLog(r) == -1L) return
        val delta = if (r.worn) 1 else -1
        for (p in matched) {
            val c = p.color.trim().lowercase()
            if (c.isNotEmpty() && r.worn) adjustSignal("color:$c", 1)
            val st = p.style.trim().lowercase()
            if (st.isNotEmpty()) adjustSignal("style:$st", delta)
            adjustSignal("item:${p.id}", delta)
        }
    }

    open suspend fun adjustSignal(key: String, delta: Int) {
        val existing = signalByKey(key)
        val next = ((existing?.score ?: 0) + delta).coerceIn(-3, 3)
        if (next == 0) {
            if (existing != null) removeSignal(existing)
        } else {
            saveSignal(PreferenceSignal(key, next))
        }
    }

    @Delete abstract suspend fun remove(r: Record)

    @Delete abstract suspend fun remove(p: Plan)

    @Delete protected abstract suspend fun drop(p: Piece)

    @Query("DELETE FROM Record WHERE instr(',' || ids || ',', ',' || :id || ',') > 0")
    protected abstract suspend fun scrub(id: String)

    @Query("DELETE FROM PreferenceSignal WHERE `key` = 'item:' || :id")
    protected abstract suspend fun scrubSignal(id: String)

    @Transaction
    open suspend fun remove(p: Piece) {
        scrub(p.id)
        scrubSignal(p.id)
        drop(p)
    }
}

@Database(
    entities = [Piece::class, Record::class, Plan::class, PreferenceSignal::class],
    version = 2,
    exportSchema = true,
)
abstract class Store : RoomDatabase() {
    abstract fun closet(): Closet
}

package tz.vaaleo

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID
import org.json.JSONObject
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
    val status: Int = CLEAN,
    @ColumnInfo(defaultValue = "0") val archived: Boolean = false,
    @ColumnInfo(defaultValue = "0") val initial: Boolean = false,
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
    @ColumnInfo(defaultValue = "0") val total: Int = 0,
    @ColumnInfo(defaultValue = "0") val sinceWash: Int = 0,
    @ColumnInfo(defaultValue = "0") val lastWorn: Long = 0,
    @ColumnInfo(defaultValue = "0") val lastWashed: Long = 0,
    @ColumnInfo(defaultValue = "0") val threshold: Int = 0,
    @ColumnInfo(defaultValue = "0") val changed: Long = 0,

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
    @ColumnInfo(defaultValue = "''") val prior: String = "",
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

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (column in listOf("archived", "initial", "total", "sinceWash", "lastWorn", "lastWashed", "threshold", "changed")) {
            db.execSQL("ALTER TABLE Piece ADD COLUMN $column INTEGER NOT NULL DEFAULT 0")
        }
        db.execSQL("ALTER TABLE Record ADD COLUMN prior TEXT NOT NULL DEFAULT ''")
        // Old unavailable and archived items remain out of circulation.
        db.execSQL("UPDATE Piece SET archived = (status IN (2,3)), initial = (status != 1), status = 1")
        val worn = "FROM Record WHERE worn = 1 AND instr(',' || ids || ',', ',' || Piece.id || ',') > 0"
        db.execSQL("UPDATE Piece SET total = (SELECT count(*) $worn), lastWorn = (SELECT coalesce(max(time),0) $worn)")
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

    @Query("SELECT * FROM Piece WHERE id IN (:ids)")
    protected abstract suspend fun selected(ids: List<String>): List<Piece>

    @Query("SELECT * FROM Record WHERE `key` = :key")
    protected abstract suspend fun record(key: String): Record?

    @Transaction
    open suspend fun change(ids: List<String>, next: Int) {
        val now = System.currentTimeMillis()
        val batch = ids.chunked(500).flatMap { selected(it) }
        require(batch.size == ids.size)
        batch.forEach { save(it.change(next, now)) }
    }

    // A click can arrive while Room is publishing a changed wardrobe.
    @Transaction
    open suspend fun log(r: Record, defaults: List<Int> = categoryLimits) {
        if (record(r.key) != null) return
        val ids = r.ids.split(",")
        require(ids.size in 1..5 && ids.none { it.isBlank() })
        val matched = selected(ids)
        require(matched.size == ids.size && matched.all { it.ready() })
        // Store the applied (clamped) preference deltas, not garment metadata.
        // This makes undo independent of later edits and saturated scores.
        val applied = JSONObject()
        suspend fun learn(key: String, delta: Int) {
            val before = signalByKey(key)?.score ?: 0
            val actual = (before + delta).coerceIn(-3, 3) - before
            if (actual != 0) {
                adjustSignal(key, actual)
                applied.put(key, applied.optInt(key) + actual)
            }
        }
        val delta = if (r.worn) 1 else -1
        for (p in matched) {
            if (r.worn) save(p.wear(r.time, defaults))
            val c = p.color.trim().lowercase()
            if (c.isNotEmpty() && r.worn) learn("color:$c", 1)
            val st = p.style.trim().lowercase()
            if (st.isNotEmpty()) learn("style:$st", delta)
            learn("item:${p.id}", delta)
        }
        check(insertLog(r.copy(prior = applied.toString())) != -1L)
    }

    @Transaction
    open suspend fun edit(piece: Piece, existing: Boolean) {
        if (!existing) return save(piece)
        val row = selected(listOf(piece.id)).single()
        save(piece.copy(status = row.status, total = row.total, sinceWash = row.sinceWash,
            lastWorn = row.lastWorn, lastWashed = row.lastWashed, initial = row.initial,
            archived = row.archived, threshold = row.threshold, changed = row.changed))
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

    @Delete protected abstract suspend fun deleteLog(r: Record)

    @Query("SELECT max(time) FROM Record WHERE worn = 1 AND instr(',' || ids || ',', ',' || :id || ',') > 0")
    protected abstract suspend fun latest(id: String): Long?

    @Transaction
    open suspend fun remove(r: Record, defaults: List<Int> = categoryLimits) {
        val event = record(r.key) ?: return
        deleteLog(event)
        val ids = event.ids.split(",")
        if (event.prior.isNotEmpty()) {
            val applied = JSONObject(event.prior)
            applied.keys().forEach { adjustSignal(it, -applied.getInt(it)) }
        }
        for (p in selected(ids)) {
            if (event.worn) {
                val inCycle = event.time > p.lastWashed && event.prior.isNotEmpty()
                val count = maxOf(0, p.sinceWash - if (inCycle) 1 else 0)
                val restore = inCycle && p.changed < event.time && count < p.limit(defaults)
                save(p.copy(total = maxOf(0, p.total - 1), sinceWash = count,
                    lastWorn = latest(p.id) ?: 0,
                    status = if (restore) CLEAN else p.status))
            }
        }
    }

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
    version = 3,
    exportSchema = true,
)
abstract class Store : RoomDatabase() {
    abstract fun closet(): Closet
}

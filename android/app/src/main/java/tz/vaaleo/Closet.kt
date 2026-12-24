package tz.vaaleo

import androidx.room.*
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

@Dao
abstract class Closet {
    @Query("SELECT * FROM Piece ORDER BY created DESC,id") abstract fun pieces(): Flow<List<Piece>>

    @Query("SELECT * FROM Plan ORDER BY start") abstract fun plans(): Flow<List<Plan>>

    @Query("SELECT * FROM Record ORDER BY time DESC") abstract fun records(): Flow<List<Record>>

    @Upsert abstract suspend fun save(p: Piece)

    @Upsert abstract suspend fun save(p: Plan)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertLog(r: Record)

    @Query("SELECT * FROM Piece WHERE id IN (:ids) AND status = 0")
    protected abstract suspend fun available(ids: List<String>): List<Piece>

    // A click can arrive while Room is publishing a changed wardrobe.
    @Transaction
    open suspend fun log(r: Record) {
        val ids = r.ids.split(",")
        require(ids.size in 1..5 && available(ids).size == ids.size)
        insertLog(r)
    }

    @Delete abstract suspend fun remove(r: Record)

    @Delete abstract suspend fun remove(p: Plan)

    @Delete protected abstract suspend fun drop(p: Piece)

    @Query("DELETE FROM Record WHERE instr(',' || ids || ',', ',' || :id || ',') > 0")
    protected abstract suspend fun scrub(id: String)

    @Transaction
    open suspend fun remove(p: Piece) {
        scrub(p.id)
        drop(p)
    }
}

@Database(entities = [Piece::class, Record::class, Plan::class], version = 1, exportSchema = true)
abstract class Store : RoomDatabase() {
    abstract fun closet(): Closet
}

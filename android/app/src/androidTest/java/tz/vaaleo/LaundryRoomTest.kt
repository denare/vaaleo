package tz.vaaleo

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LaundryRoomTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext

    @Test fun offlineRescheduleAndSnooze() {
        val previous = app.prefs().laundry()
        val receiver = WashReminder()
        val now = System.currentTimeMillis()
        try {
            app.configureWash(LaundrySettings(days = setOf(2,5)))
            for (action in listOf(android.content.Intent.ACTION_BOOT_COMPLETED,
                    android.content.Intent.ACTION_TIMEZONE_CHANGED, android.content.Intent.ACTION_TIME_CHANGED)) {
                app.prefs().edit().remove("washDue").apply()
                receiver.onReceive(app, android.content.Intent(action))
                assertTrue(app.prefs().getLong("washDue",0) > now)
            }
            receiver.onReceive(app, android.content.Intent("tz.vaaleo.LATER"))
            assertTrue(app.prefs().getLong("later",0) > now)
            val dirty = Piece(status=NEEDS_WASHING)
            assertTrue(app.washMessage(listOf(dirty),emptyList(),previous).isNotEmpty())
            assertEquals("",app.washMessage(emptyList(),emptyList(),previous))
        } finally { app.configureWash(previous) }
    }

    @Test fun betaThreeUpgrade() = runBlocking {
        val name = "upgrade-" + uuid()
        val schema = instrumentation.context.assets.open("tz.vaaleo.Store/2.json").bufferedReader().use { it.readText() }
        val tables = JSONObject(schema).getJSONObject("database").getJSONArray("entities")
        SQLiteDatabase.openOrCreateDatabase(app.getDatabasePath(name), null).use { raw ->
            for (index in 0 until tables.length()) {
                val entity = tables.getJSONObject(index)
                raw.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
            }
            for (status in 0..3) raw.execSQL("INSERT INTO Piece VALUES ('p$status','Kanzu',2,'white',0,0,0,$status,'','photo.jpg',0,1,1,'','','','','','')")
            raw.execSQL("INSERT INTO Record VALUES ('w','p0,p1','2026-01-01',1,'','',123)")
            raw.execSQL("INSERT INTO PreferenceSignal VALUES ('item:p0',2,123)")
            raw.version = 2
        }
        val db = Room.databaseBuilder(app, Store::class.java, name).addMigrations(MIGRATION_2_3).build()
        try {
            val dao = db.closet()
            val rows = dao.pieces().first()
            assertEquals(4,rows.size)
            assertTrue(rows.none { it.ready() })
            assertEquals(2,rows.count { it.archived })
            assertEquals("photo.jpg",rows.first().photo)
            assertEquals(123L,rows.first().lastWorn)
            assertEquals(1,rows.first().total)
            assertTrue(rows.first().initial)
            assertFalse(rows[1].initial)
            assertEquals(2,dao.signals().first().single().score)
            dao.change(listOf("p0"),CLEAN)
            assertEquals(0L,dao.pieces().first().first().lastWashed)
            assertEquals(1,dao.records().first().size)
        } finally { db.close(); app.deleteDatabase(name) }
        Unit
    }

    @Test fun undoAfterEditPreservesSaturatedSignalsAndLatestWear() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, Store::class.java).build()
        try {
            val dao = db.closet()
            val p = Piece("x","Tee",color="blue",threshold=2)
            dao.save(p)
            dao.saveSignal(PreferenceSignal("color:blue",3))
            val first = Record("one","x","",true,"","",10)
            dao.log(first)
            dao.log(first.copy(key="two",time=20))
            dao.edit(p.copy(color="red"),true)
            assertFalse(dao.pieces().first().single().ready())
            dao.remove(first)
            val row = dao.pieces().first().single()
            assertTrue(row.ready())
            assertEquals(1,row.sinceWash)
            assertEquals(20L,row.lastWorn)
            assertEquals(3,dao.signals().first().single { it.key=="color:blue" }.score)
            assertTrue(dao.signals().first().none { it.key=="color:red" })
        } finally { db.close() }
    }

    @Test fun atomicBatchWearUndoAndHistory() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, Store::class.java).build()
        try {
            val dao = db.closet()
            val ids = listOf("a","b")
            dao.save(Piece("a","Shirt"))
            dao.save(Piece("b","Jeans",1))
            val r = Record("day","a,b","2026-12-26",true,"","")
            dao.log(r)
            dao.log(r)
            assertEquals(1,dao.pieces().first().count { it.ready() })
            assertTrue(dao.pieces().first().all { it.total==1 && it.sinceWash==1 })
            dao.remove(r)
            dao.remove(r)
            assertTrue(dao.pieces().first().all { it.ready() && it.total==0 && it.lastWorn==0L })
            dao.log(r)
            assertTrue(runCatching { dao.change(ids+"missing", CLEAN) }.isFailure)
            assertEquals(1,dao.pieces().first().count { it.ready() })
            dao.change(ids,CLEAN)
            assertTrue(dao.pieces().first().all { it.ready() && it.sinceWash==0 && it.lastWashed>0 && it.total==1 })
            dao.change(ids,NEEDS_WASHING)
            dao.remove(r)
            assertTrue(dao.pieces().first().none { it.ready() })
        } finally { db.close() }
    }
}

package tz.vaaleo

import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    private val clothes = (0..5).map { Piece(id = "p$it", kind = it, name = "N$it") }

    private fun looks(items: List<Piece>) = Engine.suggest(items, ContextRules())

    @Test
    fun templates() {
        assertEquals(2, looks(clothes).size)
        assertTrue(looks(clothes.take(3)).isEmpty())
        assertTrue(looks(emptyList()).isEmpty())
        assertEquals(2, looks(clothes + clothes).size)
    }

    @Test
    fun availability() {
        for (status in 1..3) assertTrue(
            looks(clothes.map { if (it.kind == 3) it.copy(status = status) else it }).isEmpty()
        )
    }

    @Test
    fun locks() {
        assertEquals(1, Engine.suggest(clothes, ContextRules(), locked = setOf("p1")).size)
        assertTrue(Engine.suggest(clothes, ContextRules(), locked = setOf("missing")).isEmpty())
        assertTrue(Engine.suggest(clothes, ContextRules(), avoid = setOf("p3")).isEmpty())
    }

    @Test
    fun prospective() {
        for (i in 0..5) {
            val result =
                Engine.suggest(
                    clothes + Piece(id = "new", kind = i),
                    ContextRules(),
                    locked = setOf("new"),
                )
            assertEquals(if (i < 3) 1 else 2, result.size)
            assertTrue(result.all { "new" in it.ids && it.ids.distinct() == it.ids })
        }
    }

    @Test
    fun filters() {
        assertTrue(Engine.suggest(clothes, ContextRules(code = 3)).isEmpty())
        assertTrue(Engine.suggest(clothes, ContextRules(covered = true)).isEmpty())
        assertEquals(2, Engine.suggest(clothes.take(3), ContextRules(indoorsBarefoot = true)).size)
    }

    @Test
    fun recency() {
        val r = Record("1", "p2", "2026-10-12", true, "", "")
        assertFalse("p2" in Engine.suggest(clothes, ContextRules(), listOf(r)).first().ids)
    }

    @Test
    fun limited() {
        val items = List(500) { Piece(id = it.toString(), kind = it % 4) }
        val result = looks(items)
        assertEquals(4352, result.size)
        assertEquals(result, looks(items.reversed()))
        assertTrue(result.flatMap { it.ids }.all { id -> items.any { it.id == id } })
    }

    @Test
    fun similarity() {
        val p = Piece(name = "kanga", color = "red")
        assertFalse(Engine.similar(p, p.copy(name = "shirt")))
        assertTrue(Engine.similar(p, p.copy(color = " RED ")))
    }

    @Test
    fun gapAgreesWithEnumeration() {
        for (mask in 0..63) for (code in 0..3) {
            val sample = clothes.filter { mask and (1 shl it.kind) != 0 }
            val rules = ContextRules(code = code)
            assertEquals(Engine.suggest(sample, rules).isNotEmpty(), Engine.complete(sample, rules))
        }
    }

    @Test
    fun weatherAndColorChangeOrder() {
        val light = Piece("a", "Kitenge", 2, color = "yellow", warmth = 1)
        val warm = Piece("b", "Kanzu", 2, color = "green", warmth = 2)
        val sample = listOf(light, warm, clothes[3])
        assertEquals("a", Engine.suggest(sample, ContextRules(hot = true)).first().ids.first())
        assertEquals("b", Engine.suggest(sample, ContextRules(hot = false)).first().ids.first())
        assertEquals(
            "b",
            Engine.suggest(sample, ContextRules(favorite = " Green ")).first().ids.first(),
        )
    }

    @Test
    fun weatherExpires() {
        val observation = Weather("Dodoma", 29.0, 100)
        assertFalse(observation.fresh(-300000))
        assertTrue(observation.fresh(99))
        assertTrue(observation.fresh(3600100))
        assertFalse(observation.fresh(3600101))
    }

    @Test
    fun noLeakingDirtyPins() {
        val dirty = clothes[0].copy(status = 1)
        val result =
            Engine.suggest(clothes.drop(1) + dirty, ContextRules(), locked = setOf(dirty.id))
        assertTrue(result.isEmpty())
    }

    @Test
    fun recentlyUsedPiecesRotateBeyondCap() {
        val sample = List(17) { Piece("dress%02d".format(it), "Dress", 2) } + clothes[3]
        val first = looks(sample)
        val record = Record("1", first.first().ids.joinToString(","), "2026-12-24", true, "", "")
        val second = Engine.suggest(sample, ContextRules(), listOf(record))
        assertTrue(second.any { it !in first && "dress16" in it.ids })
    }

    @Test
    fun shoppingIgnoresUnavailableSimilarity() {
        val item = Piece(name = "Kanzu", kind = 2, print = 1, color = "white")
        for (status in 1..3) assertFalse(
            Engine.similar(item, item.copy(id = "old", status = status))
        )
        val archived = item.copy(id = "old", status = 3)
        assertFalse(Engine.complete(listOf(archived, clothes[3]), ContextRules()))
        assertTrue(
            Engine.suggest(
                    listOf(item, clothes[3]),
                    ContextRules(code = 3),
                    locked = setOf(item.id),
                )
                .isEmpty()
        )
    }

    @Test
    fun excellentMatchBeyondCap() {
        val sample =
            List(36) { Piece("dress$it", kind = 2) } +
                clothes[3] +
                Piece("z", kind = 2, color = "orange")
        assertTrue("z" in Engine.suggest(sample, ContextRules(favorite = "orange")).first().ids)
    }

    @Test
    fun reminderRollsToNextLocalDay() {
        val early = java.time.ZonedDateTime.parse("2026-12-24T06:59:59+03:00[Africa/Dar_es_Salaam]")
        assertEquals(24, nextReminder(early, 7, false).dayOfMonth)
        assertEquals(25, nextReminder(early, 7, true).dayOfMonth)
        assertEquals(7, nextReminder(early.plusHours(2), 7, false).hour)
    }

    @Test
    fun everyResultUsesCurrentAvailableObjects() {
        val items =
            List(60) { Piece(id = uuid(), kind = it % 6, status = if (it % 7 == 0) 3 else 0) }
        val eligible = items.filter { it.status == 0 }.associateBy { it.id }
        val results = looks(items)
        assertTrue(results.isNotEmpty())
        results.forEach { look ->
            assertEquals(look.ids.size, look.ids.distinct().size)
            look.pieces.forEach { assertSame(eligible[it.id], it) }
        }
        val deleted = results.first().ids.first()
        assertTrue(looks(items.filterNot { it.id == deleted }).none { deleted in it.ids })
    }
}

package tz.vaaleo

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class LaundryTest {
    @Test fun thresholdAndManualConfirmation() {
        val start = Piece(kind = 1)
        val first = start.wear(1, categoryLimits)
        assertTrue(first.ready())
        val second = first.wear(2, listOf(1,2,1,1,1,1))
        assertFalse(second.ready())
        assertEquals(2, second.sinceWash)
        val washed = second.change(CLEAN, 3)
        assertEquals(0, washed.sinceWash)
        assertEquals(2, washed.total)
        assertEquals(2L, washed.lastWorn)
        assertEquals(3L, washed.lastWashed)
        assertEquals(washed, washed.change(CLEAN, 4))
        assertFalse(washed.copy(threshold = 1).wear(5, categoryLimits).ready())
        assertFalse(start.change(NEEDS_WASHING, 8).ready())
    }

    @Test fun allPathsRejectDirtyItemsEvenWithStaleSelection() {
        val items = (0..4).map { Piece("p$it","piece",it) }
        val rules = ContextRules()
        val old = Engine.suggest(items,rules)
        val dirty = items.map { if (it.kind in listOf(0,2)) it.copy(status=NEEDS_WASHING) else it }
        assertTrue(Engine.suggest(dirty,rules,locked=setOf("p2")).isEmpty())
        assertTrue(Engine.suggest(dirty,rules).isEmpty())
        val studio = Studio(dirty,rules,emptyList(),old,listOf("p2","p3"),emptySet(),true)
        assertNull(studio.look)
        assertNull(studio.another())
        assertFalse(studio.replace(items[0]).contains("p0"))
        assertTrue(Engine.evaluateShop(Piece(kind=1),dirty,rules).matches.isEmpty())
        for (tool in listOf("get_outfit_suggestions","explain_outfit")) {
            val answer = AssistantEngine.execute(RemoteAssistantPlan(tool=tool),old.first(),dirty,
                rules,emptyList(),emptySet(),false)
            assertNull(answer.look)
        }
    }

    @Test fun estimateUsesOnlyWornEventsAndActualRemainingBudget() {
        val p = Piece(kind=1).wear(10,categoryLimits)
        val r = Record("1",p.id,"",true,"","",10)
        assertEquals(Supply(1,1,14),supply(listOf(p),listOf(r,r.copy(worn=false)),LaundrySettings(),20).single())
        assertNull(supply(listOf(p),listOf(r),LaundrySettings(),8*86400000L).single().days)
        assertTrue(supply(emptyList(),emptyList(),LaundrySettings(),20).isEmpty())
    }

    @Test fun rebootTimezoneSnoozeQuietHoursAndDeduplication() {
        val now = ZonedDateTime.parse("2026-12-26T07:30+03:00[Africa/Dar_es_Salaam]")
        val settings = LaundrySettings(days=setOf(6),minute=495)
        assertNull(nextWashReminder(now,LaundrySettings()))
        val alarm = nextWashReminder(now,settings)!!
        assertEquals(alarm,nextWashReminder(now.plusMinutes(5),settings))
        assertEquals(LocalTime.of(8,15),nextWashReminder(now.withZoneSameInstant(ZoneId.of("Europe/London")),settings)!!.toLocalTime())
        assertEquals(alarm.plusWeeks(1),nextWashReminder(alarm,settings))
        val later = alarm.plusHours(1)
        assertEquals(later,nextWashReminder(alarm,settings,later.toInstant().toEpochMilli()))
        assertFalse(shouldNotify(later,alarm.toInstant().toEpochMilli(),false))
        assertTrue(shouldNotify(later,alarm.toInstant().toEpochMilli(),true))
        assertFalse(shouldNotify(now.withHour(22),0,true))
    }
}

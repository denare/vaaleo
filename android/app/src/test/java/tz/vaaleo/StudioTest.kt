package tz.vaaleo

import org.junit.Assert.*
import org.junit.Test

class StudioTest {
    private val closet = listOf(Piece("a","Oxford"), Piece("b","Tee"), Piece("c","Jeans",1),
        Piece("d","Chinos",1), Piece("e","Loafers",3), Piece("f","Boots",3))
    private fun deck(items:List<Piece> = closet, ids:List<String> = emptyList(),
                     pins:Set<String> = emptySet(), rules:ContextRules = ContextRules()) =
        Studio(items,rules,emptyList(),Engine.suggest(items,rules,locked=pins),ids,pins,null)

    @Test fun independentSwapsAndLocks() {
        val initial = deck()
        assertEquals(initial.ranked.first(), initial.look)
        for (kind in listOf(0,1,3)) {
            val alternate = closet.single { it.kind == kind && it.id !in initial.ids }
            val swapped = initial.replace(alternate)
            assertEquals(setOf(alternate.id), swapped.toSet() - initial.ids.toSet())
            assertEquals(swapped, deck(ids=swapped).look!!.ids)
            val locked = deck(ids=initial.ids,pins=setOf(initial.pieces.single { it.kind==kind }.id))
            assertEquals(initial.ids, locked.replace(alternate))
            assertTrue(locked.another()!!.containsAll(locked.pins))
        }
        assertNull(deck(pins=initial.ids.toSet()).another())
    }

    @Test fun onePiecePreservesShoesAndHonoursBodyPin() {
        val items = closet + Piece("k","Kanzu",2)
        val ids = listOf("b","c","f")
        assertEquals(listOf("k","f"),deck(items,ids,setOf("f")).switch())
        assertNull(deck(items,ids,setOf("b")).switch())
        val single = deck(items,listOf("k","f"))
        assertEquals(listOf(2,3),single.tracks)
        assertTrue(single.switch()!!.contains("f"))
        assertFalse(single.another()!!.contains("a"))
    }

    @Test fun partialAndUnavailableCannotBeWorn() {
        val missing = closet.filter { it.kind != 3 }
        val deck = deck(missing,listOf("a","c","e"))
        assertNull(deck.look)
        assertEquals(listOf("b","c"),deck.replace(closet[1]))
        assertNull(deck(closet.map { if(it.kind==1) it.copy(status=1) else it }).look)
        assertNull(deck(rules=ContextRules(covered=true)).look)
        assertNotNull(deck(missing,rules=ContextRules(indoorsBarefoot=true)).look)
    }

    @Test fun manualChoiceBeyondShortlistIsScoredWithoutSubstitution() {
        val items = closet + (1..30).map { Piece("z$it","Tee $it") }
        val ids = listOf("z9","d","f")
        val result = deck(items,ids)
        assertEquals(ids,result.look!!.ids)
        assertEquals(Engine.suggest(items,ContextRules(),locked=ids.toSet()).single(),result.look)
    }

    @Test fun unavailableBodyFallsBackAndOptionalTracksStayPresent() {
        val robe = Piece("k","Kanzu",2)
        val selected = listOf("k","e")
        val restored = Studio(closet,ContextRules(),emptyList(),Engine.suggest(closet,ContextRules()),selected,emptySet(),true)
        assertFalse(restored.single)
        assertNotNull(restored.look)
        val one = deck(closet.filter{it.kind!=1}+robe,listOf("a","c","e"))
        assertEquals(listOf("k","e"),one.ids)
        val coat = Piece("l","Coat",4)
        val jacket = Piece("j","Jacket",4)
        val items = closet + coat + jacket
        val present = deck(items,listOf("b","d","e","l"))
        assertTrue("j" in present.another()!!)
        assertEquals(listOf("b","d","e","j"),replacement(present.look!!,jacket,ContextRules(),emptyList())!!.ids)
        val response = AssistantEngine.execute(RemoteAssistantPlan(tool="replace_garment",kind=4),
            present.look,items,ContextRules(),emptyList(),emptySet(),false)
        assertEquals(listOf("b","d","e","j"),response.look!!.ids)
    }
}

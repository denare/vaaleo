package tz.vaaleo

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.runBlocking
import org.junit.*

class StudioJourneyTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun ready(text:String) {
        ui.waitUntil(10000) { ui.onAllNodesWithText(text).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
    }

    @Test fun independentTracksSurviveRecreationAndLogExactly() {
        if (ui.onAllNodesWithText("English").fetchSemanticsNodes().isNotEmpty()) {
            val first = ui.activity
            ui.onNodeWithText("English").performClick()
            ui.waitUntil(10000) { first.isDestroyed }
        }
        ready("Wardrobe")
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[Model::class.java] }
        val pieces = listOf(0,1,3).flatMap { kind ->
            listOf("A","B").map { Piece("deck-$kind-$it","Slot $kind $it",kind) }
        }
        try {
            runBlocking { pieces.forEach { vm.dao.save(it) } }
            ready("Wear this")
            val expected = mutableMapOf<Int,String>()
            for (kind in listOf(0,1,3)) {
                val track = ui.onNodeWithTag("track-$kind")
                track.performTouchInput { swipeLeft() }
                ready("Slot $kind B")
                track.performTouchInput { swipeRight() }
                ready("Slot $kind A")
                expected[kind] = "deck-$kind-A"
            }
            ui.onNodeWithContentDescription("Next · Top").performClick()
            ready("Slot 0 B")
            ui.onNodeWithContentDescription("Keep this item · Top").performClick()
            ui.onNodeWithTag("track-0").performTouchInput { swipeLeft() }
            ui.onNodeWithText("Try another").performClick()
            ready("Slot 0 B")
            ui.waitForIdle()
            for (kind in expected.keys) {
                if (ui.onAllNodesWithText("Slot $kind B").fetchSemanticsNodes().isNotEmpty())
                    expected[kind] = "deck-$kind-B"
            }
            Assert.assertEquals("deck-0-B",expected[0])
            ui.onNodeWithText("Wardrobe").performClick()
            ready("Search clothing")
            ui.onNodeWithText("Today").performClick()
            ready("Wear this")
            ui.activityRule.scenario.recreate()
            ready("Wear this")
            expected.forEach { (kind,id) -> ready("Slot $kind ${id.last()}") }
            ui.onNodeWithText("Wear this").performClick()
            ui.waitUntil(10000) { vm.history.value.any { it.worn && it.ids.split(",").toSet()==expected.values.toSet() } }
        } finally {
            runBlocking { pieces.forEach { vm.dao.remove(it) } }
        }
    }

    @Test fun missingShoesPrefillAndExplicitKanzuMode() {
        if (ui.onAllNodesWithText("English").fetchSemanticsNodes().isNotEmpty()) {
            val first = ui.activity
            ui.onNodeWithText("English").performClick()
            ui.waitUntil(10000) { first.isDestroyed }
        }
        ready("Wardrobe")
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[Model::class.java] }
        val pieces = listOf(Piece("v2-shirt","Oxford"),Piece("v2-jeans","Denim",1))
        val robe = Piece("v2-robe","Kanzu",2)
        try {
            runBlocking { pieces.forEach { vm.dao.save(it) } }
            ready("Add shoes")
            ui.onNodeWithText("Wear this").assertDoesNotExist()
            ui.onNodeWithText("Add shoes").performClick()
            ready("Add without photo")
            ui.onNodeWithText("Add without photo").performClick()
            ready("Save clothing")
            ready("Shoes")
            ui.onAllNodes(hasSetTextAction())[0].performTextReplacement("Studio sandals")
            // The keyboard may still be animating over the bottom button; use its accessible click action.
            ui.onNodeWithText("Save clothing").assertIsEnabled()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            ready("Wear this")
            ready("Studio sandals")
            runBlocking { vm.dao.save(robe) }
            ready("One-piece")
            ui.onNode(hasText("One-piece") and hasClickAction()).performClick()
            ready("Kanzu")
            ready("Studio sandals")
            ui.onNodeWithText("Oxford").assertDoesNotExist()
            ui.onNodeWithText("Top + bottom").performClick()
            ready("Oxford")
            ready("Denim")
        } finally {
            runBlocking {
                (pieces+robe+vm.items.value.filter { it.name=="Studio sandals" }).forEach { vm.dao.remove(it) }
            }
        }
    }
}

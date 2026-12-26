package tz.vaaleo

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class LaundryUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) {
        val matcher = hasText(text) and hasClickAction()
        ui.waitUntil(10000) { ui.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(matcher).performClick()
    }

    @Test fun firstManualAdditionCanReturnToToday() {
        if (ui.onAllNodesWithText("English").fetchSemanticsNodes().isNotEmpty()) tap("English")
        ui.waitUntil(10000) { ui.onAllNodesWithText("Wardrobe").fetchSemanticsNodes().isNotEmpty() }
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[Model::class.java] }
        try {
            tap("Add clothing")
            tap("Add without photo")
            ui.waitUntil(10000) { ui.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            ui.onAllNodes(hasSetTextAction())[0].performTextReplacement("First shirt")
            ui.onNodeWithText("Save clothing")
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            ui.waitUntil(10000) { ui.onAllNodesWithText("My wardrobe").fetchSemanticsNodes().isNotEmpty() }
            tap("Today")
            ui.waitUntil(10000) { ui.onAllNodesWithText("Add shoes").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("First shirt").assertExists()
        } finally {
            runBlocking { vm.items.value.filter { it.name=="First shirt" }.forEach { vm.dao.remove(it) } }
        }
    }

    @Test fun wearRecreateReturnBatchToToday() {
        if (ui.onAllNodesWithText("English").fetchSemanticsNodes().isNotEmpty()) tap("English")
        ui.waitUntil(10000) { ui.onAllNodesWithText("Wardrobe").fetchSemanticsNodes().isNotEmpty() }
        val vm = ui.runOnIdle { ViewModelProvider(ui.activity)[Model::class.java] }
        val clothes = listOf(Piece(name="Kitenge",kind=2),Piece(name="Viatu",kind=3,threshold=1))
        try {
            runBlocking { clothes.forEach { vm.dao.save(it) } }
            tap("Wear this")
            ui.waitUntil(10000) { vm.items.value.count { !it.ready() } == 2 }
            ui.activityRule.scenario.recreate()
            ui.waitUntil(10000) { ui.onAllNodesWithText("Wardrobe").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Wear this").assertDoesNotExist()
            tap("Wardrobe")
            ui.onNode(hasText("Needs washing") and hasAnySibling(hasText("Clean"))).performClick()
            tap("Select")
            tap("Select all")
            ui.onNode(hasText("Viatu") and isSelected()).assertExists()
            tap("Mark clean")
            ui.waitUntil(10000) { ui.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(hasText("Mark clean") and hasAnyAncestor(isDialog())).performClick()
            ui.waitUntil(10000) { vm.items.value.count { it.ready() && it.total==1 && it.sinceWash==0 }==2 }
            tap("Today")
            ui.waitUntil(10000) { ui.onAllNodesWithText("Kitenge").fetchSemanticsNodes().isNotEmpty() }
        } finally { runBlocking { clothes.forEach { vm.dao.remove(it) } } }
    }
}

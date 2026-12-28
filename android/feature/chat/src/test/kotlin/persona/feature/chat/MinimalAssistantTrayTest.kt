package persona.feature.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Text
import persona.core.designsystem.JPage
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import persona.core.designsystem.AppStyle
import persona.core.designsystem.PersonaTheme

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en-w400dp-h900dp")
class MinimalAssistantTrayTest {
    @get:Rule val rule = createComposeRule()

    @Test fun emptyEntriesDisappearOnlyInMinimalMode() {
        val empty = AssistantTrayBarItems(held = 0)
        assertEquals(
            listOf(AssistantTray.NeedsYou, AssistantTray.Running, AssistantTray.HeldPushes),
            AssistantTray.entries.filter { empty.visible(it, null, minimal = false) },
        )
        for (tray in AssistantTray.entries) {
            assertFalse(empty.visible(tray, null, minimal = true))
            assertTrue(empty.visible(tray, tray, minimal = true))
        }
        assertFalse(AssistantTrayBarItems().visible(AssistantTray.HeldPushes, AssistantTray.HeldPushes, minimal = true))
    }

    @Test fun uncountedRowsAndRecoverableErrorsStayReachable() {
        val items = AssistantTrayBarItems(
            hasRunningDetails = true, hasParkedDetails = true, held = 0, heldFailed = true,
        )
        for (tray in listOf(AssistantTray.Running, AssistantTray.Parked, AssistantTray.HeldPushes)) {
            assertTrue(items.visible(tray, null, minimal = true))
            assertEquals(0, items.count(tray))
        }
    }

    @Test fun taskBarDoesNotOverlayTranscriptWhenKeyboardAndQuoteChangeHeight() {
        val state = AssistantTrayState()
        var compact by mutableStateOf(false)
        rule.setContent {
            PersonaTheme(darkTheme = compact, reduceMotion = true, style = AppStyle.Brief, minimal = true) {
                JPage(
                    title = "Chat",
                    modifier = Modifier.width(360.dp).height(if (compact) 380.dp else 740.dp),
                    topBar = { Text("Assistant", Modifier.testTag("header")) },
                    bottomBar = {
                        Column {
                            AssistantTrayEntries(state, AssistantTrayBarItems(needs = 1, running = 1, held = 11))
                            if (compact) MinimalQuoteCard("Sender", "First line\nSecond line", "", false, 2) {}
                            Text("Draft", Modifier.testTag("input"))
                        }
                    },
                ) {
                    Box(Modifier.fillMaxSize().testTag("transcript"))
                }
            }
        }
        fun bounds(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        fun checkLayout() {
            val lines = bounds("transcript")
            val bar = bounds("assistant-tray-bar")
            assertTrue(lines.height > 0f)
            assertTrue(bounds("header").bottom <= lines.top)
            assertTrue(lines.bottom <= bar.top)
            assertTrue(bar.bottom <= bounds("input").top)
            for (tag in listOf("needs", "running", "held-pushes")) {
                rule.onNodeWithTag("assistant-entry-$tag").assertIsDisplayed()
            }
        }
        checkLayout()
        val full = bounds("transcript").height
        rule.runOnIdle { compact = true }
        checkLayout()
        assertTrue(bounds("transcript").height < full)
    }

    @Test fun narrowBarScrollsToEachEntryAndAnnouncesTheBellsFullCount() {
        val state = AssistantTrayState()
        var dark by mutableStateOf(false)
        var items by mutableStateOf(AssistantTrayBarItems(needs = 1, running = 2, parked = 3, finished = 4, held = 105))
        rule.setContent {
            PersonaTheme(darkTheme = dark, reduceMotion = true, style = AppStyle.Brief, minimal = true) {
                Box(Modifier.width(180.dp)) {
                    AssistantTrayEntries(state, items, onOpenBoard = {})
                }
            }
        }
        rule.onNodeWithTag("assistant-task-board").assertDoesNotExist()
        rule.onNodeWithText("Held pushes").assertDoesNotExist()
        for (tray in AssistantTray.entries) {
            rule.onNodeWithTag("assistant-entry-${tray.tag}").performScrollTo().assertIsDisplayed().performClick()
            rule.runOnIdle { assertEquals(tray, state.expanded) }
        }
        val bell = rule.onNodeWithTag("assistant-entry-held-pushes")
        bell.assert(hasContentDescription("Held pushes")).assert(hasContentDescription("105"))
        val spoken = bell.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        assertTrue(spoken.contains("Expanded"))
        rule.runOnIdle {
            dark = true
            items = items.copy(held = 0)
        }
        bell.performScrollTo().assertIsDisplayed().performClick()
        rule.runOnIdle { assertNull(state.expanded) }
        bell.assertDoesNotExist()
    }

    @Test fun anEmptyBarTakesNoSpaceAndOlderResultsCanStillOpenTheBoard() {
        val state = AssistantTrayState()
        var hasHistory by mutableStateOf(false)
        var opened = false
        rule.setContent {
            PersonaTheme(style = AppStyle.Brief, minimal = true) {
                AssistantTrayEntries(
                    state, AssistantTrayBarItems(),
                    onOpenBoard = if (hasHistory) ({ opened = true }) else null,
                )
            }
        }
        rule.onNodeWithTag("assistant-tray-bar").assertDoesNotExist()
        rule.runOnIdle { hasHistory = true }
        rule.onNodeWithTag("assistant-task-board").assertIsDisplayed().performClick()
        rule.runOnIdle { assertTrue(opened) }
    }
}

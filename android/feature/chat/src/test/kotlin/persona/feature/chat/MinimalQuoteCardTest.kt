package persona.feature.chat

import androidx.compose.ui.unit.width
import androidx.compose.ui.unit.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import persona.core.contracts.SessionKey
import persona.core.designsystem.AppStyle
import persona.core.designsystem.PersonaTheme
import persona.core.designsystem.Tokens
import persona.core.navigation.MessageJumps

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w360dp-h720dp-xhdpi")
class MinimalQuoteCardTest {
    @get:Rule val rule = createComposeRule()

    private val key = SessionKey("computer", "current-chat")
    private val actions = ChatRowActions(
        session = key, fullText = { it.text.orEmpty() }, openPath = null, photos = null,
        pictures = { emptyList() }, openImages = { _, _ -> }, menu = null, retryLineId = null, onRetry = {},
    )
    private val quote = ChatLinkContext.quote("First line\nSecond line\nThird line", "Codex", "message-7")

    @After fun clearJump() { MessageJumps.take(key.machineId, key.sessionId) }

    @Test fun draftShowsTwoLinesWithSeparateJumpAndRemoveTargets() {
        var removed = emptyList<ChatLinkContext>()
        rule.setContent {
            PersonaTheme(darkTheme = false, style = AppStyle.Brief, minimal = true) {
                CompositionLocalProvider(LocalChatRowActions provides actions) {
                    ForwardComposerCards(listOf(quote), singleLines = 4) { removed = it }
                }
            }
        }
        val body = rule.onNodeWithText("First line", substring = true, useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        assertTrue(body.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts))
        assertEquals(2, layouts.single().lineCount)
        val jump = rule.onNodeWithText("Quoting Codex").assertIsDisplayed()
        assertEquals("Go to original message", jump.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        jump.performClick()
        assertEquals(quote.msg, MessageJumps.take(key.machineId, key.sessionId))
        assertTrue(removed.isEmpty())
        val close = rule.onNodeWithContentDescription("Remove quote").assertIsDisplayed()
        val bounds = close.getUnclippedBoundsInRoot()
        assertTrue(bounds.width >= Tokens.MinTouch.android && bounds.height >= Tokens.MinTouch.android)
        close.performClick()
        assertEquals(listOf(quote), removed)
        assertNull(MessageJumps.pending)
    }

    @Test fun sentSelectionKeepsItsMessageLinkAndHasNoRemoveButton() {
        val selection = quote.copy(part = ChatLinkContext.PART_SELECTION)
        rule.setContent {
            PersonaTheme(darkTheme = true, style = AppStyle.Brief, minimal = true) {
                CompositionLocalProvider(LocalChatRowActions provides actions) {
                    UserBubble(selection.xml() + "\n\nMy reply", "sent")
                }
            }
        }
        rule.onNodeWithText("My reply").assertIsDisplayed()
        rule.onNodeWithContentDescription("Remove quote").assertDoesNotExist()
        rule.onNodeWithText("Quoting selected text · Codex").performClick()
        assertEquals(quote.msg, MessageJumps.take(key.machineId, key.sessionId))
    }

    @Test fun draftWithoutSourceDoesNotOfferJump() {
        rule.setContent {
            PersonaTheme(style = AppStyle.Brief, minimal = true) {
                CompositionLocalProvider(LocalChatRowActions provides actions) {
                    ChatContextCard(quote.copy(msg = "")) {}
                }
            }
        }
        rule.onNodeWithText("Quoting Codex").assertHasNoClickAction()
        rule.onNodeWithContentDescription("Remove quote").assertIsDisplayed()
    }

    @Test fun regularBriefKeepsTheTextButton() {
        rule.setContent {
            PersonaTheme(style = AppStyle.Brief, minimal = false) { ChatContextCard(quote) {} }
        }
        rule.onNodeWithText("Remove").assertIsDisplayed()
        rule.onNodeWithContentDescription("Remove quote").assertDoesNotExist()
    }
}

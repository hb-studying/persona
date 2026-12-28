package persona.feature.chat

import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import persona.core.contracts.Session
import persona.core.designsystem.AppStyle
import persona.core.designsystem.PersonaTheme
import persona.core.designsystem.icons.PersonaIcons
import persona.core.moduleapi.ComposerStarterAction

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-xhdpi")
class MinimalComposerTest {
    @get:Rule val rule = createComposeRule()
    private val session = Session(machineId = "box", sessionId = "s", agent = "claude", status = "idle",
        paneId = "w1:p1", permissionMode = "default")
    private val draft = ChatComposerState()
    private fun words(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)
    private fun button(id: Int) = rule.onNodeWithContentDescription(words(id))

    @Test fun typingKeepsOneRowWithDictationAndSendAndMovesTheStarterToPlus() {
        var calls = 0
        var dictated = 0
        var sent = ""
        val starter = ComposerStarterAction("call", "Call Persona", PersonaIcons.voiceChannel, { calls++ },
            testTag = "call", primary = true)
        rule.setContent {
            PersonaTheme(style = AppStyle.Brief, minimal = true, reduceMotion = true, darkTheme = false) {
                ChatComposer(session.key, draft, working = false, sending = false, canClear = false, service = null,
                    onSend = { sent = draft.value.text }, onCommand = {}, onNotice = {}, assistantChat = true,
                    dictate = DictationControl(null) { dictated++ }, trailingAction = starter)
            }
        }
        rule.onNodeWithTag("call").assertIsDisplayed()
        rule.onNode(hasSetTextAction()).performTextInput("Keep this draft")
        rule.onNodeWithTag("call").assertDoesNotExist()
        val add = button(R.string.chat_composer_add)
        val mic = button(R.string.chat_composer_dictate)
        val send = button(persona.core.designsystem.R.string.designsystem_send)
        assertEquals(add.fetchSemanticsNode().boundsInRoot.center.y, mic.fetchSemanticsNode().boundsInRoot.center.y, 2f)
        mic.performClick()
        add.performClick()
        rule.onNodeWithText(words(R.string.chat_composer_files)).assertExists()
        rule.onNodeWithText(starter.label).performClick()
        send.performClick()
        rule.runOnIdle {
            assertEquals(1, calls)
            assertEquals(1, dictated)
            assertEquals("Keep this draft", sent)
        }
    }

    @Test fun plusOpensModelAndPermissionPickersWithoutASecondToolbarOrLosingTheDraft() {
        var opens = 0
        rule.setContent {
            PersonaTheme(style = AppStyle.Brief, minimal = true, reduceMotion = true, darkTheme = true) {
                val scope = rememberCoroutineScope()
                val res = LocalResources.current
                val chrome = remember { ChatChromeState(res, null, scope, {}, {}) }
                ChatComposer(session.key, draft, working = false, sending = false, canClear = false, service = null,
                    onSend = {}, onCommand = {}, onNotice = {}, dictate = null,
                    leading = { HeaderModeButton(session, chrome, online = true) {} },
                    modelPill = {
                        val access = requireNotNull(LocalComposerModelAccess.current)
                        check(!access.show)
                        LaunchedEffect(access.openRequested) {
                            if (access.openRequested) { opens++; access.onOpenHandled() }
                        }
                    })
            }
        }
        rule.onNode(hasSetTextAction()).performTextInput("In progress")
        rule.onNodeWithTag("chat-mode").assertDoesNotExist()
        button(R.string.chat_composer_add).performClick()
        rule.onNodeWithText(words(R.string.chat_layout_model)).performClick()
        rule.runOnIdle { assertEquals(1, opens) }
        button(R.string.chat_composer_add).performClick()
        rule.onNodeWithText(words(R.string.chat_info_permission)).performClick()
        rule.onNode(isPopup()).assertExists()
        rule.runOnIdle { assertEquals("In progress", draft.value.text) }
    }
}

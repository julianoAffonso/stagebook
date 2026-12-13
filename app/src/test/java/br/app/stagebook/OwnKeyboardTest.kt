package br.app.stagebook

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import br.app.stagebook.ui.components.LocalHardKeyboard
import br.app.stagebook.ui.components.OWN_KEYBOARD_TAG
import br.app.stagebook.ui.components.OwnKeyboardHost
import br.app.stagebook.ui.components.SearchField
import br.app.stagebook.ui.theme.StagebookTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The app's own keyboard (user, 13/12): with a page pedal connected Android hides its keyboard, and this one writes in
 * whatever text field has the focus. Without a physical keyboard it never shows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w800dp-h1200dp", application = android.app.Application::class)
class OwnKeyboardTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var search by mutableStateOf("")
    private var lyrics by mutableStateOf(TextFieldValue(""))

    private fun show(pedal: Boolean) = compose.setContent {
        StagebookTheme {
            CompositionLocalProvider(LocalHardKeyboard provides pedal) {
                Column {
                    Box(Modifier.weight(1f)) {
                        Column {
                            SearchField(search, { search = it }, "Buscar", Modifier.testTag("search"))
                            SearchField(search, { search = it }, "Buscar", Modifier.testTag("labeled"), label = "Busca")
                            OutlinedTextField(lyrics, { lyrics = it }, Modifier.testTag("lyrics"), minLines = 3)
                            val name = rememberTextFieldState("")
                            TextField(name, Modifier.testTag("name"))
                        }
                    }
                    OwnKeyboardHost()
                }
            }
        }
    }

    private fun key(label: String) = compose.onNodeWithText(label).performClick()
    private fun keyboardUp() = compose.waitUntil(TEST_WAIT_MS) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag(OWN_KEYBOARD_TAG)).fetchSemanticsNodes().isNotEmpty() }

    @Test fun `without a physical keyboard it never shows`() {
        show(pedal = false)
        compose.onNodeWithTag("search").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(OWN_KEYBOARD_TAG).assertDoesNotExist()
    }

    @Test fun `with a pedal it shows only with a field in focus, and writes in the search`() {
        show(pedal = true)
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(OWN_KEYBOARD_TAG).assertDoesNotExist()
        compose.onNodeWithTag("search").performClick()
        keyboardUp()
        key("h"); key("a"); key("z")
        compose.waitUntil(TEST_WAIT_MS) { search == "haz" }
        compose.onNodeWithContentDescription("Apagar letra").performClick()
        compose.waitUntil(TEST_WAIT_MS) { search == "ha" }
        // a single line has no chart row
        compose.onNodeWithText("#").assertDoesNotExist()
        compose.onNodeWithContentDescription("Fechar o teclado").performClick()
        compose.waitUntil(TEST_WAIT_MS) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag(OWN_KEYBOARD_TAG)).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun `it writes in the search with the label too`() {
        show(pedal = true)
        compose.onNodeWithTag("labeled").performClick()
        keyboardUp()
        key("o"); key("i")
        compose.waitUntil(TEST_WAIT_MS) { search == "oi" }
    }

    @Test fun `holding a letter offers its accents, and the capital is for one letter`() {
        show(pedal = true)
        compose.onNodeWithTag("search").performClick()
        keyboardUp()
        compose.onNodeWithContentDescription("Maiúscula").performClick()
        key("C")
        compose.onNodeWithText("a").performTouchInput { longClick() }
        key("ã")
        key("o")
        compose.waitUntil(TEST_WAIT_MS) { search == "Cão" }
    }

    @Test fun `in the lyrics it writes where the cursor is, with the chart's symbols and a new line`() {
        lyrics = TextFieldValue("Am G", TextRange(2))
        show(pedal = true)
        compose.onNodeWithTag("lyrics").performClick()
        keyboardUp()
        compose.runOnIdle { lyrics = lyrics.copy(selection = TextRange(2)) }
        compose.waitForIdle()
        key("#")
        compose.waitUntil(TEST_WAIT_MS) { lyrics.text == "Am# G" }
        compose.onNodeWithContentDescription("Enter").performClick()
        compose.waitUntil(TEST_WAIT_MS) { lyrics.text == "Am#\n G" }
        assertEquals(4, lyrics.selection.start)
    }

    @Test fun `it writes in a name field kept by its own state`() {
        show(pedal = true)
        compose.onNodeWithTag("name").performClick()
        keyboardUp()
        key("s"); key("o"); key("l")
        compose.waitUntil(TEST_WAIT_MS) { compose.onAllNodes(androidx.compose.ui.test.hasText("sol")).fetchSemanticsNodes().isNotEmpty() }
    }

    // a dialog is another window: the keyboard of the main one doesn't see its field, so the dialog carries its own
    @Test fun `a dialog with a name field has the keyboard inside it, with no key to hide it`() {
        var named = ""
        compose.setContent {
            StagebookTheme {
                CompositionLocalProvider(LocalHardKeyboard provides true) {
                    br.app.stagebook.ui.components.TextInputDialog("Renomear", "", "Nome", onConfirm = { named = it }, onDismiss = {})
                }
            }
        }
        keyboardUp()
        compose.onNodeWithContentDescription("Fechar o teclado").assertDoesNotExist()
        key("l"); key("u"); key("a")
        compose.onNodeWithText("OK").performClick()
        compose.waitUntil(TEST_WAIT_MS) { named == "lua" }
    }

    @Test fun `without a pedal the dialog has no keyboard of the app`() {
        compose.setContent {
            StagebookTheme {
                CompositionLocalProvider(LocalHardKeyboard provides false) {
                    br.app.stagebook.ui.components.TextInputDialog("Renomear", "", "Nome", onConfirm = {}, onDismiss = {})
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(OWN_KEYBOARD_TAG).assertDoesNotExist()
    }
}

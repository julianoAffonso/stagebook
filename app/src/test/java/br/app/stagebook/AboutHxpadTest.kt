package br.app.stagebook

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import br.app.stagebook.ui.settings.SettingsActions
import br.app.stagebook.ui.settings.SettingsScreen
import br.app.stagebook.ui.settings.SettingsSection
import br.app.stagebook.ui.settings.SettingsUiState
import br.app.stagebook.ui.theme.StagebookTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Settings → About names the maker's other app, HXpad, and opens its site. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class AboutHxpadTest {
    @get:Rule val compose = createComposeRule()

    private fun tapping(text: String) {
        val opened = mutableListOf<String>()
        compose.setContent {
            StagebookTheme { SettingsScreen(SettingsUiState(loading = false), SettingsActions(onOpenLink = { opened += it }), Modifier.fillMaxSize(), section = SettingsSection.ABOUT, onLeave = {}, onMenu = {}) }
        }
        compose.onNodeWithText(text).performScrollTo().performClick()
        assertEquals(listOf("https://hxpad.app.br"), opened)
    }

    @Test @Config(qualifiers = "en") fun `the HXpad row opens its site, in English`() = tapping("Same maker: HXpad, for the HX Stomp")

    @Test @Config(qualifiers = "pt-rBR")
    fun `the HXpad row opens its site, in Portuguese`() = tapping("Do mesmo autor: HXpad, para o HX Stomp")
}

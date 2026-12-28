package br.app.stagebook

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import br.app.stagebook.data.ErrorReports
import br.app.stagebook.ui.settings.SettingsActions
import br.app.stagebook.ui.settings.SettingsScreen
import br.app.stagebook.ui.settings.SettingsSection
import br.app.stagebook.ui.settings.SettingsUiState
import br.app.stagebook.ui.theme.StagebookTheme
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Settings → About: the switch under the privacy text turns the error reports off and on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR", application = android.app.Application::class)
class ErrorReportsSwitchTest {
    @get:Rule val compose = createComposeRule()

    @After fun on() = ErrorReports.turn(RuntimeEnvironment.getApplication(), true)

    @Test fun `the switch in About turns the reports off and on again`() {
        val app = RuntimeEnvironment.getApplication()
        compose.setContent {
            val reports by ErrorReports.on.collectAsState()
            StagebookTheme {
                SettingsScreen(
                    SettingsUiState(loading = false, reportsOn = reports), SettingsActions(onReportsOn = { ErrorReports.turn(app, it) }),
                    Modifier.fillMaxSize(), section = SettingsSection.ABOUT, onLeave = {}, onMenu = {},
                )
            }
        }
        val row = compose.onNodeWithText("Enviar um relatório quando o Stagebook falha")
        row.performScrollTo().assertIsOn().performClick()
        row.assertIsOff()
        assertFalse(ErrorReports.on.value)
        row.performClick()
        row.assertIsOn()
        assertTrue(ErrorReports.on.value)
    }
}

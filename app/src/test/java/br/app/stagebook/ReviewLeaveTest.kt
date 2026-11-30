package br.app.stagebook

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import br.app.stagebook.ui.setlists.ScanRow
import br.app.stagebook.ui.setlists.ScanSetlistScreen
import br.app.stagebook.ui.setlists.ScanUi
import br.app.stagebook.ui.setlists.SongRef
import br.app.stagebook.ui.theme.StagebookTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Leaving the review of what arrived without creating the setlist (or adding the songs) always asks first, by the
 * arrow and by the system's back (user, 30/11). Before the review (the camera, fetching) back just leaves.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w412dp-h915dp-port-xxhdpi")
class ReviewLeaveTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var left = 0
    private val rows = listOf(ScanRow("Evidências", "", true, listOf(SongRef("1", "Evidências", "")), "1"))

    private fun show(ui: ScanUi) = compose.setContent {
        StagebookTheme { ScanSetlistScreen(ui, true, {}, {}, {}, { _, _ -> }, {}, { null }, {}, { left++ }, canScanAgain = false) }
    }

    @Test fun `the arrow asks, Cancel stays and Leave leaves`() {
        show(ScanUi.Review("Show", rows))
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNodeWithText("Sair sem criar o setlist?").assertExists()
        assertEquals(0, left)
        compose.onNodeWithText("Cancelar").performClick()
        compose.onAllNodesWithText("Sair sem criar o setlist?").assertCountEquals(0)
        assertEquals(0, left)
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNodeWithText("Sair").performClick()
        assertEquals(1, left)
    }

    @Test fun `the system's back asks too`() {
        show(ScanUi.Review("Show", rows))
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Sair sem criar o setlist?").assertExists()
        assertEquals(0, left)
    }

    @Test fun `loose songs ask about the songs`() {
        show(ScanUi.Review("", rows, songsOnly = true))
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNodeWithText("Sair sem adicionar as músicas?").assertExists()
    }

    @Test fun `before the review, back just leaves`() {
        show(ScanUi.Scanning())
        compose.onNodeWithContentDescription("Voltar").performClick()
        assertEquals(1, left)
    }
}

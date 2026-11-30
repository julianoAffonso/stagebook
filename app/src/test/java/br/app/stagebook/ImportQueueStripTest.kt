package br.app.stagebook

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import br.app.stagebook.data.ImportQueue
import br.app.stagebook.ui.editor.EditorMode
import br.app.stagebook.ui.editor.SongEditorScreen
import br.app.stagebook.ui.editor.SongEditorUiState
import br.app.stagebook.ui.theme.StagebookTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Importing the songs a received setlist was missing: the editor says which song of the queue this is and what saving
 * does next, in the same strip as the importer (user, 30/11). Outside the queue the editor has no strip.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w412dp-h915dp-port-xxhdpi", application = android.app.Application::class)
class ImportQueueStripTest {
    @get:Rule val compose = createComposeRule()

    // three were missing; [left] of them still to do, the first being the one open
    private fun queue(left: Int) = ImportQueue.State(
        "x", "Show", listOf("1", null, null, null),
        listOf(ImportQueue.Item("Sumida", "", 1), ImportQueue.Item("Outra", "", 2), ImportQueue.Item("Mais uma", "", 3)).takeLast(left), 3,
    )

    private fun show(step: ImportQueue.State?) = compose.setContent {
        StagebookTheme {
            SongEditorScreen(SongEditorUiState(false, EditorMode.IMPORTED_NEW, "Sumida", "Banda", "", "[C]la"), {}, {}, {}, {}, {}, {}, {}, cursor = 0, importStep = step)
        }
    }

    @Test fun `in the queue the editor says the song's place and that the next one comes after saving`() {
        show(queue(left = 3))
        compose.onNodeWithText("Para \"Show\": 1 de 3 · Sumida").assertExists()
        compose.onNodeWithText("Confira e salve. Depois vem a próxima.").assertExists()
        // the strip says it: the note of a single import doesn't repeat it
        compose.onAllNodesWithText("Música importada. Confira e salve.").assertCountEquals(0)
    }

    @Test fun `the last one says the setlist opens next`() {
        show(queue(left = 1))
        compose.onNodeWithText("Para \"Show\": 3 de 3 · Mais uma").assertExists()
        compose.onNodeWithText("Confira e salve. É a última, e o setlist abre em seguida.").assertExists()
    }

    @Test fun `a single import has no strip`() {
        show(null)
        compose.onAllNodesWithText("Para \"Show\"", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Música importada. Confira e salve.").assertExists()
    }
}

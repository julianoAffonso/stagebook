package br.app.stagebook

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import br.app.stagebook.ui.songs.AddResult
import br.app.stagebook.ui.songs.SetPick
import br.app.stagebook.ui.songs.SongRowUi
import br.app.stagebook.ui.songs.SongsScreen
import br.app.stagebook.ui.songs.SongsUiState
import br.app.stagebook.ui.theme.StagebookTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What's done to several songs lives in the selection (user, 01/11): tags, setlist, share and delete. The row has no
 * buttons; tapping opens the stage (editing is on its pencil).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w1100dp-h720dp-land-xhdpi", application = android.app.Application::class)
class SongsSelectionTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val state = SongsUiState(
        loading = false,
        songs = listOf(SongRowUi("1", "Hazard", "Richard Marx"), SongRowUi("2", "Tempo Perdido", "Legião Urbana")),
        total = 2,
        sets = listOf(SetPick("s1", "Sábado")),
    )

    @Test fun `deleting the selection asks first, then deletes them all`() {
        var deleted = emptyList<String>()
        compose.setContent { StagebookTheme { SongsScreen(state, "", {}, {}, {}, {}, initialSelection = listOf("1", "2"), onDeleteMany = { deleted = it }) } }
        compose.onNodeWithContentDescription("Apagar").performClick()
        compose.onNodeWithText("Apagar 2 músicas? Elas saem também dos setlists.").assertExists()
        compose.onNodeWithText("Apagar").performClick()   // the dialog's button
        assertEquals(listOf("1", "2"), deleted)
    }

    @Test fun `adding the selection to a setlist`() {
        var added: Pair<List<String>, String?>? = null
        compose.setContent {
            StagebookTheme {
                SongsScreen(state, "", {}, {}, {}, {}, initialSelection = listOf("2"), onAddToSetlist = { ids, set, _ -> added = ids to set; AddResult.Added(ids.size, "Sábado") })
            }
        }
        compose.onNodeWithContentDescription("Adicionar ao setlist").performClick()
        compose.onNodeWithText("Sábado").performClick()
        assertEquals(listOf("2") to "s1", added)
    }


    @Test fun `starting a selection lets go of the search, so the keyboard does not come back after a dialog`() {
        compose.setContent { StagebookTheme { SongsScreen(state, "", {}, {}, {}, {}) } }
        val search = compose.onNode(androidx.compose.ui.test.hasSetTextAction())
        search.performClick()
        search.assertIsFocused()
        compose.onNodeWithText("Hazard").performTouchInput { longClick() }
        compose.waitForIdle()
        search.assertIsNotFocused()
    }

    @Test fun `selecting, the top bar shows how many and select all takes every song`() {
        compose.setContent { StagebookTheme { SongsScreen(state, "", {}, {}, {}, {}, initialSelection = listOf("1")) } }
        compose.onAllNodesWithText("1").assertCountEquals(2)   // the count at the top and the song's place
        compose.onNodeWithContentDescription("Selecionar todas").performClick()
        compose.onAllNodesWithText("2").assertCountEquals(2)
    }

    @Test fun `each checked song shows the place it was checked in`() {
        compose.setContent { StagebookTheme { SongsScreen(state, "", {}, {}, {}, {}) } }
        compose.onNodeWithText("Tempo Perdido").performTouchInput { longClick() }
        compose.onNodeWithText("Hazard").performClick()
        // the second song of the list was checked first: it is the 1st of the setlist
        val first = compose.onAllNodesWithText("1", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        val tempo = compose.onNodeWithText("Tempo Perdido", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val hazard = compose.onNodeWithText("Hazard", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals("the 1 is on Tempo Perdido's row", true, first.top >= tempo.top - 20.dp && first.top > hazard.bottom - 4.dp)
        compose.onNodeWithContentDescription("Adicionar ao setlist").assertExists()
    }

    @Test fun `back does not let go of the checked songs, only the X does`() {
        compose.setContent { StagebookTheme { SongsScreen(state, "", {}, {}, {}, {}, initialSelection = listOf("1", "2")) } }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Adicionar ao setlist").assertExists()
        compose.onNodeWithContentDescription("Sair da seleção").performClick()
        compose.onNodeWithContentDescription("Adicionar ao setlist").assertDoesNotExist()
    }

    @Test fun `the checked songs are still there after the list left the screen and came back`() {
        val held = androidx.compose.runtime.mutableStateOf(emptyList<String>())
        val pick = androidx.compose.runtime.mutableStateOf(false)
        var shown by androidx.compose.runtime.mutableStateOf(true)
        compose.setContent { StagebookTheme { if (shown) SongsScreen(state, "", {}, {}, {}, {}, selectionState = held, pickModeState = pick) } }
        compose.onNodeWithText("Tempo Perdido").performTouchInput { longClick() }
        compose.onNodeWithText("Hazard").performClick()
        shown = false   // another tab, or the menu closed
        compose.waitForIdle()
        compose.onNodeWithText("Hazard").assertDoesNotExist()
        shown = true
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Adicionar ao setlist").assertExists()
        assertEquals(listOf("2", "1"), held.value)
    }
}

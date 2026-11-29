package br.app.stagebook

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTextInput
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
        var opened = ""
        compose.setContent {
            StagebookTheme {
                SongsScreen(state, "", {}, {}, {}, {}, initialSelection = listOf("2"), onAddToSetlist = { ids, set, _, _ -> added = ids to set; AddResult.Added(ids.size, "Sábado", "s1") }, onOpenSetlist = { opened = it })
            }
        }
        compose.onNodeWithContentDescription("Adicionar ao setlist").performClick()
        compose.onNodeWithText("Sábado").performClick()
        assertEquals(listOf("2") to "s1", added)
        // it goes on in the setlist itself, on the Setlists tab
        assertEquals("s1", opened)
    }

    @Test fun `a new setlist from the checked songs asks its name and day in the Setlists tab's window, and opens it`() {
        var asked: List<Any?>? = null
        var opened = ""
        compose.setContent {
            StagebookTheme {
                SongsScreen(
                    state, "", {}, {}, {}, {}, initialSelection = listOf("2", "1"),
                    onAddToSetlist = { ids, set, name, date -> asked = listOf(ids, set, name, date); AddResult.Added(ids.size, "Show", "novo") }, onOpenSetlist = { opened = it },
                )
            }
        }
        compose.onNodeWithContentDescription("Adicionar ao setlist").performClick()
        compose.onNodeWithText("Novo setlist").performClick()
        // the same window as the Setlists tab: the name's hint and the show's day, which starts as today
        compose.onNodeWithText("Sem nome, usa data e hora").assertExists()
        compose.onNodeWithContentDescription("Escolher a data").assertExists()
        compose.onAllNodes(androidx.compose.ui.test.hasSetTextAction()).onLast().performTextInput("Show")   // the window's field, over the search
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
        assertEquals(listOf(listOf("2", "1"), null, "Show", br.app.stagebook.data.model.Setlist.today()), asked)
        assertEquals("novo", opened)
        // the songs went: nothing stays checked
        compose.onNodeWithContentDescription("Adicionar ao setlist").assertDoesNotExist()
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

    @Test fun `the sheet that asks which setlist shows a new one first, then each setlist with its songs and day`() {
        var picked: String? = "none"
        val sets = listOf(SetPick("s1", "Sábado", 12, "2026-11-28"), SetPick("s2", "Sem dia", 0, ""))
        compose.setContent { StagebookTheme { br.app.stagebook.ui.songs.SetPickOptions(sets, { picked = it }) } }
        val new = compose.onNodeWithText("Novo setlist", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val first = compose.onNodeWithText("Sábado", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(true, new.bottom <= first.top)
        compose.onNodeWithText("12 músicas · 28 de nov. de 2026", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Nenhuma música", useUnmergedTree = true).assertExists()   // no day: only the count
        compose.onNodeWithText("Sábado").performClick()
        assertEquals("s1", picked)
        compose.onNodeWithText("Novo setlist").performClick()
        assertEquals(null, picked)
    }
}

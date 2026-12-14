package br.app.stagebook

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import br.app.stagebook.data.model.Song
import br.app.stagebook.ui.components.LETTER_HEADER_TAG
import br.app.stagebook.ui.components.LETTER_INDEX_TAG
import br.app.stagebook.ui.components.LocalAppMessage
import br.app.stagebook.ui.components.rememberAppMessage
import br.app.stagebook.ui.setlists.PickRowUi
import br.app.stagebook.ui.setlists.PickSongsScreen
import br.app.stagebook.ui.setlists.PickSongsUiState
import br.app.stagebook.ui.setlists.PickSongsViewModel
import br.app.stagebook.ui.songs.SongGroupUi
import br.app.stagebook.ui.songs.SongRowUi
import br.app.stagebook.ui.songs.SongsScreen
import br.app.stagebook.ui.songs.SongsUiState
import br.app.stagebook.ui.theme.StagebookTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Building a setlist without getting lost (user, 13/12, for a band member who is not at home with apps): the button that
 * turns the boxes on says what it is for, a song unchecked by mistake and a song deleted by mistake can be taken back,
 * and picking songs has the letters of the song list.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w1100dp-h720dp-land-xhdpi", application = android.app.Application::class)
class SetlistEasyTest {
    @get:Rule val compose = createComposeRule()

    private val songs = SongsUiState(loading = false, songs = listOf(SongRowUi("1", "Hazard", "Richard Marx"), SongRowUi("2", "Tempo Perdido", "Legião Urbana")), total = 2)

    @Test fun `the song list has Selecionar músicas, and with it on a tap checks instead of opening the stage`() {
        val opened = ArrayList<String>()
        compose.setContent { StagebookTheme { SongsScreen(songs, "", {}, {}, {}, { id -> opened += id }) } }
        compose.onNodeWithText("Hazard").performClick()
        assertEquals("off, a tap opens the song as before", listOf("1"), opened)
        compose.onNodeWithContentDescription("Selecionar músicas").performClick()
        compose.onNodeWithText("Tempo Perdido").performClick()
        assertEquals("on, the tap only checks", listOf("1"), opened)
        compose.onNodeWithContentDescription("Adicionar ao setlist").assertExists()
    }

    @Test fun `deleting still asks, and then offers Desfazer`() {
        val deleted = ArrayList<List<String>>()
        var undone = 0
        compose.setContent {
            StagebookTheme {
                val message = rememberAppMessage()
                CompositionLocalProvider(LocalAppMessage provides message) {
                    Box {
                        SongsScreen(songs, "", {}, {}, {}, {}, initialSelection = listOf("1"), onDeleteMany = { deleted += it }, onUndoDelete = { undone++ })
                        SnackbarHost(message.host)
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Apagar").performClick()
        compose.onNodeWithText("Apagar “Hazard”, de Richard Marx? Ela sai também dos setlists.").assertExists()
        assertTrue("nothing goes before the answer", deleted.isEmpty())
        compose.onNodeWithText("Apagar").performClick()
        assertEquals(listOf(listOf("1")), deleted)
        compose.onNodeWithText("1 música apagada").assertExists()
        compose.onNodeWithText("Desfazer").performClick()
        compose.waitUntil(TEST_WAIT_MS) { undone == 1 }
    }

    @Test fun `songs unchecked from the setlist are counted, with Desfazer`() {
        var undone = 0
        val state = PickSongsUiState(setName = "Show", rows = listOf(PickRowUi("1", "Hazard", "Richard Marx", inSet = true, selected = false)), removedCount = 2)
        compose.setContent { StagebookTheme { PickSongsScreen(state, "", {}, {}, {}, {}, onUndoRemoved = { undone++ }) } }
        compose.onNodeWithText("Tiradas: 2 músicas").assertExists()
        compose.onNodeWithText("Desfazer").performClick()
        assertEquals(1, undone)
    }

    @Test fun `nothing unchecked, no such line`() {
        compose.setContent { StagebookTheme { PickSongsScreen(PickSongsUiState(setName = "Show", rows = listOf(PickRowUi("1", "Hazard", "", inSet = false, selected = false))), "", {}, {}, {}, {}) } }
        compose.onNodeWithText("Desfazer").assertDoesNotExist()
    }

    @Test fun `picking songs has the letters of the song list`() {
        val rows = listOf(PickRowUi("1", "Amor", "", false, false), PickRowUi("2", "Bola", "", false, false), PickRowUi("3", "Casa", "", false, false))
        val state = PickSongsUiState(setName = "Show", rows = rows, groups = listOf(SongGroupUi("A", 0), SongGroupUi("B", 1), SongGroupUi("C", 2)))
        compose.setContent { StagebookTheme { PickSongsScreen(state, "", {}, {}, {}, {}, indexPinned = true) } }
        compose.onNodeWithTag(LETTER_INDEX_TAG).assertExists()
        compose.onNodeWithTag(LETTER_HEADER_TAG + "B").assertExists()
        compose.onNodeWithText("Casa").assertExists()
    }

    @Test fun `a deleted song comes back to its place and to its setlist`() = runBlocking {
        val repo = testRepo(empty = true)
        val ids = listOf("Uma", "Duas", "Três").map { repo.saveSong(Song(title = it, text = "linha")) }
        val set = repo.createSetlist("Show").also { repo.addToSetlist(it, ids) }
        val order = repo.library.value.songs.map { it.id }
        val gone = repo.deleteSongsKept(listOf(ids[1]))!!
        awaitTrue { repo.library.value.songs.size == 2 }
        assertEquals(listOf(ids[0], ids[2]), repo.library.value.setlist(set)!!.items)
        repo.undoDelete(gone)
        awaitTrue { repo.library.value.songs.size == 3 }
        assertEquals(order, repo.library.value.songs.map { it.id })
        assertEquals(ids, repo.library.value.setlist(set)!!.items)
        // a setlist changed meanwhile is left as it is
        val again = repo.deleteSongsKept(listOf(ids[0]))!!
        repo.addToSetlist(set, listOf(repo.saveSong(Song(title = "Quatro", text = "linha"))))
        repo.undoDelete(again)
        awaitTrue { repo.library.value.songs.size == 4 }
        assertTrue(ids[0] !in repo.library.value.setlist(set)!!.items)
        assertNull(repo.deleteSongsKept(listOf("not-here")))
    }

    @Test fun `undoing the unchecked songs keeps them in the setlist`() = runBlocking {
        val repo = testRepo(empty = true)
        val id = repo.saveSong(Song(title = "Uma", text = "linha"))
        val set = repo.createSetlist("Show").also { repo.addToSetlist(it, listOf(id)) }
        val vm = PickSongsViewModel(repo, SavedStateHandle(mapOf("setId" to set)))
        vm.toggle(id)
        vm.undoRemoved()
        vm.confirmPending()
        assertEquals(listOf(id), repo.library.value.setlist(set)!!.items)
    }
}

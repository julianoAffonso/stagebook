package br.app.stagebook

import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import br.app.stagebook.data.EditorQueue
import br.app.stagebook.data.ImportDraft
import br.app.stagebook.data.ImportQueue
import br.app.stagebook.data.MusicBrainz
import br.app.stagebook.data.OriginTags
import br.app.stagebook.data.SongMetadata
import br.app.stagebook.data.TrackStore
import br.app.stagebook.data.model.Song
import br.app.stagebook.ui.editor.SongEditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val PT = "Eu quero você para sempre comigo\nMeu coração não vive sem o seu amor\nQuando a noite vem eu só penso em você"
private const val EN = "I want you to be with me all the time\nMy heart can't feel the love when you are not there\nIt's just the way I know"

/**
 * An imported song comes with National or International already, by the language of its lyrics, to take out if it is
 * wrong (user, 13/12). Only with the app in Portuguese, where those two tags exist.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR", application = android.app.Application::class)
class ImportOriginTagTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun reset() = Dispatchers.resetMain()

    @Test fun `in Portuguese the lyrics' language gives the tag, and too little text gives none`() {
        assertEquals("Nacional", OriginTags.of(context, PT)?.tag)
        assertEquals("Internacional", OriginTags.of(context, EN)?.tag)
        assertNull(OriginTags.of(context, "la la"))
    }

    @Config(qualifiers = "en")
    @Test fun `with the app in another language there is no tag at all`() {
        assertNull(OriginTags.of(context, PT))
        assertNull(OriginTags.of(context, EN))
    }

    private fun editor(draft: ImportDraft, songId: String? = null, repo: br.app.stagebook.data.LibraryRepository = testRepo(empty = true)): SongEditorViewModel {
        val args = buildMap<String, Any?> { put("fromImport", true); if (songId != null) put("songId", songId) }
        val vm = SongEditorViewModel(repo, SongMetadata(repo, MusicBrainz(), testScope()), draft, SavedStateHandle(args), ImportQueue(repo), TrackStore(context), EditorQueue())
        runBlocking { withTimeout(TEST_WAIT_MS) { while (vm.uiState.loading) kotlinx.coroutines.delay(10) } }
        return vm
    }

    @Test fun `the imported song opens in the editor with the tag, and saving keeps it`() {
        val repo = testRepo(empty = true)
        val draft = ImportDraft { text -> OriginTags.of(context, text) }
        draft.put(ImportDraft.Draft("Canção", "Banda", "", PT))
        val vm = editor(draft, repo = repo)
        assertEquals(listOf("Nacional"), vm.uiState.tags)
        vm.save()
        awaitTrue { repo.library.value.songs.any { it.title == "Canção" } }
        assertEquals(listOf("Nacional"), repo.library.value.songs.first { it.title == "Canção" }.tags)
    }

    @Test fun `the person takes the tag out before saving and it stays out`() {
        val repo = testRepo(empty = true)
        val draft = ImportDraft { text -> OriginTags.of(context, text) }
        draft.put(ImportDraft.Draft("Song", "Band", "", EN))
        val vm = editor(draft, repo = repo)
        assertEquals(listOf("Internacional"), vm.uiState.tags)
        vm.onTags(emptyList(), listOf("Internacional"))
        vm.save()
        awaitTrue { repo.library.value.songs.any { it.title == "Song" } }
        assertEquals(emptyList<String>(), repo.library.value.songs.first { it.title == "Song" }.tags)
    }

    @Test fun `importing over a song that already says which it is changes nothing`() {
        val repo = testRepo(empty = true)
        val id = repo.saveSong(Song(title = "Canção", text = "linha", tags = listOf("internacional", "Rock")))
        val draft = ImportDraft { text -> OriginTags.of(context, text) }
        draft.put(ImportDraft.Draft("Canção", "", "", PT))
        assertEquals(listOf("internacional", "Rock"), editor(draft, id, repo).uiState.tags)
    }
}

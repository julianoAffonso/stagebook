@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package br.app.stagebook

import androidx.test.core.app.ApplicationProvider
import br.app.stagebook.data.BandInternet
import br.app.stagebook.data.LibraryRepository
import br.app.stagebook.data.model.Song
import br.app.stagebook.ui.songs.AddResult
import br.app.stagebook.ui.songs.SongsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Add to which setlist?" (audit 01/11): follows the setlists as they change, and a deleted one adds nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class SongsSetPickTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun `a setlist created after opening shows in the picker - a deleted one says it is gone`() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val repo = testRepo()
            val song = repo.saveSong(Song(title = "Uma", author = "Banda", text = "letra"))
            val identity = br.app.stagebook.data.DeviceIdentity(context)
            val link = testLink(repo = repo, identity = identity)
            val cloud = br.app.stagebook.data.SetlistCloud(repo, identity)
            val vm = SongsViewModel(
                repo, br.app.stagebook.data.Connectivity(context), cloud, link, br.app.stagebook.data.BandTrust(context),
                BandInternet(context, cloud, br.app.stagebook.data.BandTrust(context), identity, br.app.stagebook.data.BandInbox(context), br.app.stagebook.data.Connectivity(context), link),
                br.app.stagebook.data.PdfImporter(repo, br.app.stagebook.data.PdfStore(context), br.app.stagebook.data.PdfInspector()),
            )
            val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch { vm.uiState.collect {} }
            withTimeout(TEST_WAIT_MS) { vm.uiState.first { !it.loading } }
            val id = repo.createSetlist("Sexta")
            withTimeout(TEST_WAIT_MS) { vm.uiState.first { s -> s.sets.any { it.id == id } } }
            repo.deleteSetlist(id)
            assertEquals(AddResult.Gone, vm.addToSetlist(listOf(song), id, ""))
            job.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun `the tags dialog sees every chosen song - also the ones the search hides`() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val repo = testRepo()
            val a = repo.saveSong(Song(title = "Primeira", author = "Banda", text = "letra", tags = listOf("Lenta")))
            val b = repo.saveSong(Song(title = "Segunda", author = "Banda", text = "letra", tags = listOf("Rock")))
            val identity = br.app.stagebook.data.DeviceIdentity(context)
            val link = testLink(repo = repo, identity = identity)
            val cloud = br.app.stagebook.data.SetlistCloud(repo, identity)
            val vm = SongsViewModel(
                repo, br.app.stagebook.data.Connectivity(context), cloud, link, br.app.stagebook.data.BandTrust(context),
                BandInternet(context, cloud, br.app.stagebook.data.BandTrust(context), identity, br.app.stagebook.data.BandInbox(context), br.app.stagebook.data.Connectivity(context), link),
                br.app.stagebook.data.PdfImporter(repo, br.app.stagebook.data.PdfStore(context), br.app.stagebook.data.PdfInspector()),
            )
            vm.onQueryChange("Primeira")
            assertEquals(listOf(listOf("Lenta"), listOf("Rock")), vm.tagsOf(listOf(a, b)))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun `a checked song deleted elsewhere leaves the selection, and the others keep their order`() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val repo = testRepo()
            val ids = listOf("Uma", "Duas", "Três").map { repo.saveSong(Song(title = it, author = "Banda", text = "letra")) }
            val vm = viewModel(repo)
            vm.selection.value = listOf(ids[2], ids[0], ids[1])
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            repo.deleteSongs(listOf(ids[0]))
            awaitTrue { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); vm.selection.value == listOf(ids[2], ids[1]) }
            // nothing checked: a change to the library is not looked at, and checking again looks again
            vm.selection.value = emptyList()
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            repo.deleteSongs(listOf(ids[1]))
            vm.selection.value = listOf(ids[1], ids[2])
            awaitTrue { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); vm.selection.value == listOf(ids[2]) }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun `what was checked comes back, in its order, when the app was ended in the background`() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val repo = testRepo()
            val ids = listOf("Uma", "Duas").map { repo.saveSong(Song(title = it, author = "Banda", text = "letra")) }
            val kept = androidx.lifecycle.SavedStateHandle()   // what Android keeps of the screen
            val first = viewModel(repo, kept)
            first.selection.value = listOf(ids[1], ids[0])
            first.pickMode.value = true
            awaitTrue { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); kept.get<ArrayList<String>>("selection") == arrayListOf(ids[1], ids[0]) && kept.get<Boolean>("pickMode") == true }
            val back = viewModel(repo, androidx.lifecycle.SavedStateHandle(kept.keys().associateWith { kept.get<Any>(it) }))
            assertEquals(listOf(ids[1], ids[0]), back.selection.value)
            assertEquals(true, back.pickMode.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun viewModel(repo: br.app.stagebook.data.LibraryRepository, saved: androidx.lifecycle.SavedStateHandle = androidx.lifecycle.SavedStateHandle()): SongsViewModel {
        val identity = br.app.stagebook.data.DeviceIdentity(context)
        val link = testLink(repo = repo, identity = identity)
        val cloud = br.app.stagebook.data.SetlistCloud(repo, identity)
        return SongsViewModel(
            repo, br.app.stagebook.data.Connectivity(context), cloud, link, br.app.stagebook.data.BandTrust(context),
            BandInternet(context, cloud, br.app.stagebook.data.BandTrust(context), identity, br.app.stagebook.data.BandInbox(context), br.app.stagebook.data.Connectivity(context), link),
            br.app.stagebook.data.PdfImporter(repo, br.app.stagebook.data.PdfStore(context), br.app.stagebook.data.PdfInspector()),
            saved,
        )
    }
}

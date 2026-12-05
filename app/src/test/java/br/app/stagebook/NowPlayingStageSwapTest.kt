package br.app.stagebook

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import br.app.stagebook.data.StageAnnouncer
import br.app.stagebook.data.StageGate
import br.app.stagebook.data.model.Song
import br.app.stagebook.domain.StageAnnouncement
import br.app.stagebook.ui.stage.StageViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Now Playing when one stage gives way to another (a song opened from the menu, another setlist): the new stage enters
 * and announces its song before the old one leaves, and the old one leaving silenced it. The song a stage opened on was
 * announced once and never repeated, so whoever counts on the repeat (an LED panel that shows the song after a minute,
 * a program started later) never showed it (found on 05/12). And the announcement goes to the local networks only.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class NowPlayingStageSwapTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun reset() = Dispatchers.resetMain()

    /** The stage in a store of its own, as the navigation keeps it: clearing the store is the stage leaving. */
    private fun open(stage: StageViewModel): ViewModelStore = ViewModelStore().also { store ->
        ViewModelProvider(store, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = stage as T
        })[StageViewModel::class.java]
    }

    @Test fun `the old stage leaving does not silence the song the new stage announced`() {
        val repo = testRepo(empty = true)
        repo.updateLook { it.copy(announce = true) }
        val first = repo.saveSong(Song(title = "First", text = "a"))
        val second = repo.saveSong(Song(title = "Second", text = "b"))
        val link = testLink(context, repo)
        val gate = StageGate()
        val announcer = StageAnnouncer(link)
        fun stage(id: String) = testStage(context, repo, SavedStateHandle(mapOf("songId" to id, "start" to 0)), link = link, gate = gate, announcer = announcer)

        val old = stage(first)
        val oldStore = open(old)
        old.songShown(0)
        assertTrue(announcer.announcing)

        // the new stage enters and announces before the old one leaves
        val new = stage(second)
        val newStore = open(new)
        new.songShown(0)
        oldStore.clear()
        assertTrue("the new stage's song must go on being announced", announcer.announcing)

        // the last stage leaving does stop it
        newStore.clear()
        assertFalse(announcer.announcing)
    }

    @Test fun `it goes to the local networks only, and to nowhere when there is none`() {
        val repo = testRepo(empty = true)
        val announcer = StageAnnouncer(testLink(context, repo))
        val sent = CopyOnWriteArrayList<List<InetAddress>>()
        var networks = emptyList<InetAddress>()
        announcer.onLocalNetwork = { true }
        announcer.targets = { networks }
        announcer.send = { _, to -> sent += to }

        // no local network to name: nothing goes (255.255.255.255 would leave by the main network, the mobile one included)
        announcer.announce(StageAnnouncement(title = "A"))
        Thread.sleep(300)
        assertEquals(emptyList<List<InetAddress>>(), sent.toList())

        val local = InetAddress.getByName("192.168.4.255")
        networks = listOf(local)
        announcer.announce(StageAnnouncement(title = "B"))
        val until = System.currentTimeMillis() + 5_000
        while (sent.isEmpty() && System.currentTimeMillis() < until) Thread.sleep(20)
        assertEquals(listOf(listOf(local)), sent.toList())
        announcer.stop()
    }
}

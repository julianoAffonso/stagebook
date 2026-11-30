package br.app.stagebook

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import br.app.stagebook.ui.songs.SongRowUi
import br.app.stagebook.ui.songs.SongsScreen
import br.app.stagebook.ui.songs.SongsUiState
import br.app.stagebook.ui.theme.StagebookTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Songs list's "Show and sort" menu with many tags (user, 30/11): the order comes right after Show, not after all
 * the tags, and the tags are chips side by side at the end, so the whole menu is in sight without scrolling.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w412dp-h915dp-port-xxhdpi", application = android.app.Application::class)
class SongsFilterMenuTest {
    @get:Rule val compose = createComposeRule()

    private val tags = listOf("60", "70", "80", "90", "2000", "Abertura", "Balada", "Blues", "Classic", "Grunge", "Infantil", "Internacional", "Lenta", "Nacional", "Pop", "Rock", "Rock anos 80")
    private var chosen: Set<String>? = null

    private fun open(picked: Set<String> = emptySet()) {
        val state = SongsUiState(loading = false, songs = listOf(SongRowUi("1", "Hazard", "Richard Marx")), total = 1, tags = tags, chosenTags = picked)
        compose.setContent { StagebookTheme { SongsScreen(state, "", {}, {}, {}, {}, onTagsChange = { chosen = it }) } }
        compose.onNodeWithText("Mostrar e ordenar").performClick()
        compose.waitForIdle()
    }

    @Test fun `the order comes before the tags, and with 17 tags all of it shows`() {
        open()
        val order = compose.onNodeWithText("Ordem", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val tagsTitle = compose.onNodeWithText("Tags", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("Order is above Tags", order.bottom <= tagsTitle.top)
        for (t in listOf("Menos tocadas", "60", "Rock anos 80")) compose.onNodeWithText(t, useUnmergedTree = true).assertIsDisplayed()
        // side by side: the first two tags share a line
        val a = compose.onNodeWithText("60", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val b = compose.onNodeWithText("70", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(a.top, b.top)
        assertTrue(b.left > a.right)
    }

    @Test fun `tapping a tag adds it, and tapping a chosen one takes it out`() {
        open(setOf("Rock"))
        compose.onNodeWithText("Blues", useUnmergedTree = true).performClick()
        assertEquals(setOf("Rock", "Blues"), chosen)
        compose.onNodeWithText("Rock", useUnmergedTree = true).performClick()
        assertEquals(emptySet<String>(), chosen)
    }
}

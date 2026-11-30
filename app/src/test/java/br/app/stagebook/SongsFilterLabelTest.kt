package br.app.stagebook

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import br.app.stagebook.ui.songs.SongRowUi
import br.app.stagebook.ui.songs.SongsScreen
import br.app.stagebook.ui.songs.SongsUiState
import br.app.stagebook.ui.theme.StagebookTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The name on the Songs filter field stays whole on one line beside the search (user, 30/11: in the side menu of a
 * tablet standing up, 388 dp of room, "Mostrar e ordenar" broke in two lines in the 168 dp field; the search stays the
 * wider of the two there, so the name got short: "Filtro").
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "pt-rBR-w720dp-h1100dp-port-xhdpi", application = android.app.Application::class)
class SongsFilterLabelTest {
    @get:Rule val compose = createComposeRule()

    private fun labelIn(width: Int): TextLayoutResult {
        val state = SongsUiState(loading = false, songs = listOf(SongRowUi("1", "Hazard", "Richard Marx")), total = 1, tags = listOf("Rock"))
        compose.setContent { StagebookTheme { Box(Modifier.width(width.dp)) { SongsScreen(state, "", {}, {}, {}, {}) } } }
        compose.waitForIdle()
        val node = compose.onAllNodesWithText("Filtro", useUnmergedTree = true).fetchSemanticsNodes().first()
        val out = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!(out)
        return out.first()
    }

    @Test fun `the filter's name is whole on one line in the tablet's side menu`() {
        val l = labelIn(420)   // the side menu; the row inside it has 388 dp
        assertEquals(1, l.lineCount)
        assertFalse(l.isLineEllipsized(0))
    }

    @Test fun `and in the narrowest row that still puts it beside the search`() {
        val l = labelIn(392)   // 360 dp of row: under that the two stack
        assertEquals(1, l.lineCount)
        assertFalse(l.isLineEllipsized(0))
    }
}

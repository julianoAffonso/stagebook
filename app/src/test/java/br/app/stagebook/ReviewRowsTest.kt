package br.app.stagebook

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The review of what arrived (setlist, and loose songs) draws each song as the setlist's compact row: small number,
 * title, artist and, when the library has the song, its key, tempo, capo and track, with how the song stands as an icon
 * at the row's end. Only a song that asks for a choice has a line under it. The counts on top filter the list, the
 * actions stay at the bottom and the ways to get the missing songs are in a sheet (user, 30/11: a card with a sentence
 * for every song made the list far too long). The candidates of an uncertain song are rows too.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-w412dp-h915dp-port-xxhdpi", application = android.app.Application::class)
class ReviewRowsTest {
    @get:Rule val compose = createComposeRule()

    private val mine = SongRef("1", "Evidências", "Chitãozinho & Xororó", "G", 72, 2, true)
    private val rows = listOf(
        ScanRow("Evidências", "Chitãozinho & Xororó", true, listOf(mine), "1"),
        ScanRow("Trem-Bala", "Ana Vilela", false, listOf(SongRef("2", "Trem Bala", "Ana Vilela", "A", 84), SongRef("3", "Trem-Bala (ao vivo)", "Ana Vilela", "Bm", 90, 0, true)), null),
        ScanRow("Sumida", "Banda Fictícia", false, emptyList(), null),
    )
    private var chosen: Pair<Int, String?>? = null
    private var imported = 0
    private var askedBand = 0

    private fun show(review: ScanUi.Review, band: Int = 0, asking: Boolean = false) = compose.setContent {
        StagebookTheme {
            ScanSetlistScreen(
                review, true, {}, {}, {}, { i, id -> chosen = i to id }, {}, { null }, {}, {}, canScanAgain = false,
                onCreateAndImport = { imported++ }, band = band, asking = asking, onAskBand = { askedBand++ },
            )
        }
    }

    @Test fun `each song is the setlist's row, with its number, artist and facts, and the state as an icon at its end`() {
        show(ScanUi.Review("Show", rows))
        for (n in listOf("1", "2", "3")) compose.onNodeWithText(n, useUnmergedTree = true).assertIsDisplayed()
        for (t in listOf("Evidências", "Trem-Bala", "Sumida")) compose.onNodeWithText(t, useUnmergedTree = true).assertIsDisplayed()
        // the artist shows on every row (the second review had none)
        compose.onNodeWithText("Chitãozinho & Xororó", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Ana Vilela", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Banda Fictícia", useUnmergedTree = true).assertIsDisplayed()
        // the facts of the song the library has; none for the one that isn't there
        compose.onNodeWithText("G", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("72 bpm", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("capo 2", useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Backing track", useUnmergedTree = true).assertCountEquals(1)
        // the state is an icon after the title, on its row: no sentence under a song that asks for nothing
        val title = compose.onNodeWithText("Evidências", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val state = compose.onNodeWithContentDescription("Encontrada na sua biblioteca", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue("the state is at the row's end", state.left >= title.right && state.top < title.bottom)
        compose.onAllNodesWithText("Encontrada na sua biblioteca", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Não está na sua biblioteca e vai ficar de fora.", useUnmergedTree = true).assertIsDisplayed()
        // the one that asks for a choice says so under the title
        compose.onNodeWithText("2 candidatas", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Escolher", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun `the counts on top filter the list, and a song keeps its number`() {
        show(ScanUi.Review("Show", rows))
        for (t in listOf("1 pronta", "1 a decidir", "1 falta")) compose.onNodeWithText(t, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("1 falta", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Sumida", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("3", useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodesWithText("Evidências", useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("Trem-Bala", useUnmergedTree = true).assertCountEquals(0)
        // tapped again: all of them
        compose.onNodeWithText("1 falta", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Evidências", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun `the missing songs have one button, and its sheet has the ways there are`() {
        show(ScanUi.Review("Show", rows), band = 2)
        // nothing of the old stack at the end of the list
        compose.onAllNodesWithText("Importar dos sites", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Buscar a que falta (1)", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Pedir à banda (2 aparelhos na rede)", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Uma de cada vez, pelos sites da sua lista", useUnmergedTree = true).assertIsDisplayed()
        // no sender in the band: that way isn't offered
        compose.onAllNodesWithText("Chegam depois em Recebidos da banda", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Importar dos sites", useUnmergedTree = true).performClick()
        assertEquals(1, imported)
        compose.onAllNodesWithText("Importar dos sites", useUnmergedTree = true).assertCountEquals(0)   // the sheet closed
    }

    @Test fun `while the band is being asked the button says so, and can't ask again`() {
        // the sheet closes when the band is asked: without this the screen showed nothing until the answer (audit 30/11)
        show(ScanUi.Review("Show", rows), band = 2, asking = true)
        compose.onNodeWithText("Perguntando à banda…", useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(androidx.compose.ui.test.hasText("Perguntando à banda…") and androidx.compose.ui.test.hasClickAction()).assertIsNotEnabled()
        compose.onAllNodesWithText("Buscar a que falta (1)", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test fun `with every song in the library there is nothing to get`() {
        show(ScanUi.Review("Show", rows.take(1)))
        compose.onAllNodesWithText("Buscar a que falta", substring = true, useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Criar setlist", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun `the candidates are rows too, with the artist and the facts, and picking one chooses it`() {
        show(ScanUi.Review("Show", rows))
        compose.onNodeWithText("Escolher", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Trem Bala", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Trem-Bala (ao vivo)", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("84 bpm", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Bm", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Deixar de fora", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Trem Bala", useUnmergedTree = true).performClick()
        assertEquals(1 to "2", chosen)
    }

    @Test fun `loose songs received show the number, the artist and the state, with the same counts on top`() {
        val loose = listOf(
            ScanRow("Nova", "Trio Imaginário", false, emptyList(), null, carried = true),
            ScanRow("Evidências", "Chitãozinho & Xororó", true, listOf(mine), "1"),
        )
        show(ScanUi.Review("", loose, songsOnly = true))
        compose.onNodeWithText("Trio Imaginário", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Chitãozinho & Xororó", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("1", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("72 bpm", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Nova, entra na sua biblioteca", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Você já tem, fica a sua", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("1 nova", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("1 já tenho", useUnmergedTree = true).performClick()
        compose.onAllNodesWithText("Trio Imaginário", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Chitãozinho & Xororó", useUnmergedTree = true).assertIsDisplayed()
    }
}

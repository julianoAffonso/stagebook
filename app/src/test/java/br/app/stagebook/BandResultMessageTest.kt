package br.app.stagebook

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import br.app.stagebook.ui.components.AppMessage
import br.app.stagebook.ui.components.LocalAppMessage
import br.app.stagebook.ui.components.rememberAppMessage
import br.app.stagebook.ui.share.BandResultMessage
import br.app.stagebook.ui.theme.StagebookTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A screen opened only to share leaves once the band send's result is shown, not before (it would cancel the send). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR", application = android.app.Application::class)
class BandResultMessageTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `onShown runs once for each result, after it comes - not before`() {
        val results = Channel<br.app.stagebook.ui.share.BandSent>(Channel.BUFFERED)
        var shown = 0
        compose.setContent {
            StagebookTheme {
                val message: AppMessage = rememberAppMessage()
                CompositionLocalProvider(LocalAppMessage provides message) { BandResultMessage(results.receiveAsFlow(), onShown = { shown++ }) }
            }
        }
        compose.waitForIdle()
        assertEquals("nothing came yet", 0, shown)
        runBlocking { results.send(br.app.stagebook.ui.share.BandSent(2, 0)) }
        compose.waitUntil(TEST_WAIT_MS) { shown == 1 }
        runBlocking { results.send(br.app.stagebook.ui.share.BandSent(0, 0)) }
        compose.waitUntil(TEST_WAIT_MS) { shown == 2 }
        assertEquals(2, shown)
    }

    // show of 12/12: "sent to 4 devices" with nobody on the Wi-Fi, all of it waiting in the internet queue
    @Test fun `the line says who has it now and who gets it later, never one number for both`() {
        val r = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>().resources
        fun text(wifi: Int, queued: Int) = br.app.stagebook.ui.share.bandSentText(r, br.app.stagebook.ui.share.BandSent(wifi, queued))
        assertEquals("2 no Wi-Fi receberam agora. Os outros recebem pela fila quando abrirem o app.", text(2, 3))
        assertEquals("1 no Wi-Fi recebeu agora.", text(1, 0))
        assertEquals("Ninguém neste Wi-Fi agora. A banda recebe pela fila quando abrir o app.", text(0, 4))
        assertEquals("Não deu para mandar para a banda. Confira o Wi-Fi ou a internet e tente de novo.", text(0, 0))
    }

    @Test fun `the message on screen is that line`() {
        val results = Channel<br.app.stagebook.ui.share.BandSent>(Channel.BUFFERED)
        compose.setContent {
            StagebookTheme {
                val message: AppMessage = rememberAppMessage()
                CompositionLocalProvider(LocalAppMessage provides message) {
                    BandResultMessage(results.receiveAsFlow())
                    androidx.compose.material3.SnackbarHost(message.host)
                }
            }
        }
        runBlocking { results.send(br.app.stagebook.ui.share.BandSent(0, 4)) }
        compose.waitUntil(TEST_WAIT_MS) { compose.onAllNodes(androidx.compose.ui.test.hasText("Ninguém neste Wi-Fi agora. A banda recebe pela fila quando abrir o app.")).fetchSemanticsNodes().isNotEmpty() }
    }
}

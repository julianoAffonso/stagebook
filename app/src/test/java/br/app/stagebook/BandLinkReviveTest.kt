package br.app.stagebook

import androidx.test.core.app.ApplicationProvider
import br.app.stagebook.data.BandTrust
import br.app.stagebook.data.DeviceIdentity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.Socket

/**
 * Show of 12/12: after hours in front, a device stopped seeing the band until the app was reopened. The server and the
 * presence listener were made once, and one that died stayed dead. Here each socket is closed from outside, and the band
 * has to come back by itself.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class BandLinkReviveTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val trust = BandTrust(context)
    private val repo = runBlocking { testRepo(bandOn = true) }
    private val link = testLink(repo = repo, identity = DeviceIdentity(context), trust = trust).also {
        it.localNetwork = { true }
        it.watchMs = 50
    }

    @After fun clean() {
        link.setForeground(false)
        trust.remove(MEMBER)
    }

    private fun up() {
        trust.add(MEMBER, "Voz", "key")
        link.setForeground(true)
        awaitTrue { link.running.value && link.serverSocket?.isClosed == false && link.presenceSocket?.isClosed == false }
    }

    @Test fun `a server socket that dies is opened again and accepts connections`() {
        up()
        val dead = link.serverSocket!!
        dead.close()
        awaitTrue { link.serverSocket.let { it != null && it !== dead && !it.isClosed } && link.presenceSocket?.isClosed == false }
        assertTrue(link.running.value)
        // the new one really listens: a connection gets through
        Socket(InetAddress.getLoopbackAddress(), link.serverSocket!!.localPort).use { assertTrue(it.isConnected) }
    }

    @Test fun `a presence listener that dies is started again`() {
        up()
        val dead = link.presenceSocket!!
        val server = link.serverSocket
        dead.close()
        awaitTrue { link.presenceSocket.let { it != null && it !== dead && !it.isClosed } && link.serverSocket?.isClosed == false }
        assertTrue(link.running.value)
        assertNotSame("the band was restarted whole", server, link.serverSocket)
    }

    @Test fun `stopping the band stays stopped`() {
        up()
        link.setForeground(false)
        Thread.sleep(400)   // several watchdog turns
        assertTrue(!link.running.value && link.serverSocket == null && link.presenceSocket == null)
    }

    private companion object { const val MEMBER = "revive-member" }
}

package br.app.stagebook

import br.app.stagebook.data.ErrorReports
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Serious errors go by themselves to the maker's topic (user, 13/12): kept in a small queue while there is no internet,
 * sent when there is, deleted once sent, and nothing at all with the internet part of the app off.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class ErrorReportsTest {
    private val dir = File(System.getProperty("java.io.tmpdir"), "error-reports-test-" + System.nanoTime())
    private val sent = CopyOnWriteArrayList<String>()
    private var online = false
    private var internetOn = true
    private var accepts = true
    private val realPost = ErrorReports.post

    @Before fun setUp() {
        ErrorReports.setUp(dir, "a-topic", "0.2.1 (abc)", { internetOn }, { online })
        ErrorReports.post = { text, _ -> if (accepts) sent += text; accepts }
        ErrorReports.screen = "Stage"
    }

    @After fun clean() { ErrorReports.post = realPost; dir.deleteRecursively() }

    private fun queued() = dir.listFiles { f -> f.name.endsWith(".txt") }?.size ?: 0
    private fun fail(n: Int) = ErrorReports.background(IllegalStateException("boom $n").apply { stackTrace = arrayOf(StackTraceElement("Some", "where$n", "Some.kt", n)) })

    @Test fun `offline it waits in the queue, online it goes and is deleted`() {
        fail(1)
        assertEquals(1, queued())
        ErrorReports.flush()
        assertTrue("nothing leaves offline", sent.isEmpty())
        online = true
        ErrorReports.flush()
        assertEquals(1, sent.size)
        assertEquals(0, queued())
        val text = sent.single()
        assertTrue(text, text.startsWith("Erro em segundo plano\nTela: Stage\nAparelho: "))
        assertTrue(text, "Versão: 0.2.1 (abc)" in text && "IllegalStateException: boom 1" in text)
    }

    @Test fun `the queue keeps only the last few`() {
        repeat(ErrorReports.MAX_KEPT + 4) { fail(it); Thread.sleep(2) }
        assertEquals(ErrorReports.MAX_KEPT, queued())
        online = true
        ErrorReports.flush()
        assertTrue("the newest stayed", sent.last().contains("boom ${ErrorReports.MAX_KEPT + 3}"))
        assertFalse("the oldest left", sent.any { it.contains("boom 0\n") })
    }

    @Test fun `the same error is reported once`() {
        repeat(5) { fail(7) }
        assertEquals(1, queued())
    }

    @Test fun `a send the service refuses stays for the next time`() {
        fail(1)
        online = true; accepts = false
        ErrorReports.flush()
        assertEquals(1, queued())
        accepts = true
        ErrorReports.flush()
        assertEquals(0, queued())
    }

    @Test fun `with the internet part of the app off nothing leaves`() {
        fail(1)
        online = true; internetOn = false
        ErrorReports.flush()
        assertTrue(sent.isEmpty())
        assertEquals(1, queued())
    }

    @Test fun `a header with accents goes as RFC 2047, plain text as it is`() {
        assertEquals("Stagebook: O app fechou", ErrorReports.header("Stagebook: O app fechou"))
        assertEquals("=?UTF-8?B?VmVyc8Ojbw==?=", ErrorReports.header("Versão"))
    }
}

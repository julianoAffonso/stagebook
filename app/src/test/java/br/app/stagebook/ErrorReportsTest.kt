package br.app.stagebook

import android.app.Activity
import br.app.stagebook.data.ErrorReports
import com.sun.net.httpserver.HttpServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * Serious errors go by themselves to the maker (user, 13/12): kept in a small queue while there is no internet,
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
        ErrorReports.setUp(dir, "an-address", "0.2.1 (abc)", { internetOn }, { online })
        ErrorReports.post = { text, _ -> if (accepts) sent += text; accepts }
        ErrorReports.screen = "Stage"
    }

    @After fun clean() {
        ErrorReports.turn(RuntimeEnvironment.getApplication(), true)   // the choice is the whole process's
        ErrorReports.post = realPost; dir.deleteRecursively()
    }

    private fun queued() = dir.listFiles { f -> f.name.endsWith(".txt") }?.size ?: 0
    private fun fail(n: Int) = report(IllegalStateException("boom $n").apply { stackTrace = arrayOf(StackTraceElement("Some", "where$n", "Some.kt", n)) })

    // its own try at sending is over before the test goes on: still running, it would take the place of the test's flush
    private fun report(error: Throwable) {
        ErrorReports.background(error)
        Thread.getAllStackTraces().keys.filter { it.name == "error-report" }.forEach { it.join() }
    }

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

    @Test fun `the reports are on until the person says otherwise`() {
        ErrorReports.choice(RuntimeEnvironment.getApplication())
        assertTrue(ErrorReports.on.value)
    }

    @Test fun `turned off nothing is written or sent, and what waited is deleted`() {
        fail(1)
        File(dir, "9.new").writeText("half done"); File(dir, "9.part").writeText("half")
        ErrorReports.turn(RuntimeEnvironment.getApplication(), false)
        assertEquals(emptyList<String>(), dir.list().orEmpty().toList())
        online = true
        fail(2)
        assertEquals(0, dir.list().orEmpty().size)
        dir.mkdirs(); File(dir, "1.txt").writeText("left there")
        ErrorReports.flush()
        assertTrue(sent.isEmpty())
    }

    @Test fun `the choice is kept, and what was left is deleted when the app opens with it off`() {
        val app = RuntimeEnvironment.getApplication()
        ErrorReports.turn(app, false)
        assertFalse(app.getSharedPreferences(ErrorReports.PREFS, 0).getBoolean(ErrorReports.KEY_ON, true))
        // a new process: what is kept is read again, before anything can fail
        app.getSharedPreferences(ErrorReports.PREFS, 0).edit().putBoolean(ErrorReports.KEY_ON, true).commit()
        ErrorReports.choice(app)
        assertTrue(ErrorReports.on.value)
        app.getSharedPreferences(ErrorReports.PREFS, 0).edit().putBoolean(ErrorReports.KEY_ON, false).commit()
        ErrorReports.choice(app)
        assertFalse(ErrorReports.on.value)
        dir.mkdirs(); File(dir, "1.txt").writeText("left there")
        ErrorReports.setUp(dir, "an-address", "1", { true }, { true })
        assertEquals(0, dir.list().orEmpty().size)
    }

    @Test fun `turned on again the same error is reported`() {
        val app = RuntimeEnvironment.getApplication()
        fail(1)
        ErrorReports.turn(app, false)
        fail(1)
        ErrorReports.turn(app, true)
        fail(1)
        assertEquals(1, queued())
        online = true
        ErrorReports.flush()
        assertEquals(1, sent.size)
    }

    @Test fun `turned off while one is on its way, the next does not leave`() {
        dir.mkdirs(); File(dir, "1.txt").writeText("one"); File(dir, "2.txt").writeText("two"); online = true
        ErrorReports.post = { text, _ -> sent += text; ErrorReports.turn(RuntimeEnvironment.getApplication(), false); true }
        ErrorReports.flush()
        assertEquals(listOf("one"), sent.toList())
        assertEquals(0, dir.list().orEmpty().size)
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

    @Test fun `an error off the screen's thread carries the picture of the screen`() {
        val a = Robolectric.buildActivity(Activity::class.java).setup().visible().get()
        a.window.decorView.layout(0, 0, 1000, 2000)
        val images = CopyOnWriteArrayList<ByteArray?>()
        val copy = ErrorReports.copy
        fun send(error: Throwable) { thread { report(error) }.join() }
        online = true
        ErrorReports.post = { _, image -> images += image?.readBytes(); true }
        ErrorReports.inFront(a)
        try {
            ErrorReports.copy = { _, b, _, done -> assertEquals(640, b.height); done(true) }
            send(IllegalStateException("with"))
            assertTrue("a picture", (images.single()?.size ?: 0) > 0)
            send(OutOfMemoryError("none after running out of memory"))
            assertNull(images[1])
            // one that cannot be had never holds the text
            ErrorReports.copy = { _, _, _, _ -> error("no surface") }
            send(IllegalStateException("without"))
            assertEquals(3, images.size)
            assertNull(images[2])
            assertEquals("nothing is left behind", 0, dir.listFiles().orEmpty().size)
        } finally { ErrorReports.copy = copy; ErrorReports.inFront(null) }
    }

    @Test fun `what an app closed in the middle of a report left is put right`() {
        dir.mkdirs(); File(dir, "1.new").writeText("whole"); File(dir, "1.part").writeText("half"); File(dir, "2.jpg").writeText("alone")
        File(dir, "3.txt").writeText("three"); File(dir, "3.jpg").writeText("its own")
        ErrorReports.setUp(dir, "an-address", "1", { true }, { true })
        assertEquals(listOf("1.txt", "3.jpg", "3.txt"), dir.list().orEmpty().sorted())
    }

    @Test fun `the body is the JSON the relay takes, with and without a picture`() {
        val image = File(dir.apply { mkdirs() }, "p.jpg").apply { writeBytes(ByteArray(300) { if (it == 0) -1 else it.toByte() }) }
        val with = JSONObject(ErrorReports.body("Versão\n\"x\"", image).decodeToString())
        assertEquals("Versão\n\"x\"", with.getString("text"))
        assertFalse("base64 in one line", "\n" in with.getString("image"))
        assertArrayEquals(image.readBytes(), Base64.getDecoder().decode(with.getString("image")))
        assertEquals(setOf("text"), JSONObject(ErrorReports.body("alone", null).decodeToString()).keys().asSequence().toSet())
    }

    @Test fun `a busy relay keeps the queue, and a report it never takes is dropped`() {
        val got = CopyOnWriteArrayList<String>()
        var answer = 429
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/report") { x ->
            val body = x.requestBody.readBytes()
            got += "${x.requestMethod} ${x.requestHeaders.getFirst("Content-Type")} ${x.requestHeaders.getFirst("Content-Length") == body.size.toString()} ${JSONObject(body.decodeToString()).getString("text")}"
            x.sendResponseHeaders(answer, -1); x.close()
        }
        server.start()
        try {
            ErrorReports.setUp(dir, "http://127.0.0.1:${server.address.port}/report", "1", { true }, { true })
            ErrorReports.post = realPost
            dir.mkdirs()
            fun put() { for (n in 1..2) { File(dir, "$n.txt").writeText("n$n"); File(dir, "$n.jpg").writeBytes(byteArrayOf(-1, -40, -1)) } }
            put()
            for (busy in listOf(429, 500, 503)) {
                answer = busy; got.clear()
                ErrorReports.flush()
                assertEquals("$busy: all wait, and only one was tried", 2 to 1, queued() to got.size)
            }
            assertEquals("POST application/json true n1", got.single())
            for (done in listOf(200, 400, 413)) {
                put(); answer = done; got.clear()
                ErrorReports.flush()
                assertEquals("$done: each one tried once, none left", 0 to 2, dir.listFiles().orEmpty().size to got.size)
            }
            put()
        } finally { server.stop(0) }
        ErrorReports.flush()
        assertEquals("no connection: all wait", 2, queued())
    }

    @Test fun `an error that comes while another is on its way goes right after it`() {
        dir.mkdirs(); File(dir, "1.txt").writeText("one"); online = true
        ErrorReports.post = { text, _ -> if (text == "one") File(dir, "2.txt").writeText("two"); sent += text; true }
        ErrorReports.flush()
        assertEquals(listOf("one", "two"), sent.toList()); assertEquals(0, queued())
    }
}

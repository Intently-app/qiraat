package dev.sadakat.qiraat.core.data.translation

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okio.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress

class UrlConnectionTextTest {

    private var status = 200
    private var answer = ByteArray(0)
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            exchange.sendResponseHeaders(status, 0)
            // The reader hangs up on an answer that is too large.
            runCatching { exchange.responseBody.use { it.write(answer) } }
        }
        start()
    }
    private val url = "http://127.0.0.1:${server.address.port}/"

    @After
    fun tearDown() = server.stop(0)

    @Test
    fun `reads a whole text, as large as is allowed`() = runTest {
        answer = "اردو".encodeToByteArray()
        assertEquals("اردو", UrlConnectionText.get(url))
        answer = ByteArray(MAX_TEXT_BYTES.toInt()) { 'a'.code.toByte() }
        assertEquals(MAX_TEXT_BYTES.toInt(), UrlConnectionText.get(url).length)
    }

    @Test
    fun `refuses a larger one, and any answer but a good one`() {
        answer = ByteArray(MAX_TEXT_BYTES.toInt() + 1)
        assertThrows(IOException::class.java) { runBlocking { UrlConnectionText.get(url) } }
        answer = "sorry".encodeToByteArray()
        status = 503
        assertThrows(IOException::class.java) { runBlocking { UrlConnectionText.get(url) } }
    }
}

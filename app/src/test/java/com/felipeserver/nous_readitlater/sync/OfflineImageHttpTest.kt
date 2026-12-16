package com.felipeserver.nous_readitlater.sync

import android.app.Application
import android.graphics.Bitmap
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.atomic.AtomicInteger

/** Local HTTP fixture only. The injected DNS belongs exclusively to this JVM
 * test; the production constructor retains its public-address-only policy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineImageHttpTest {
    private fun png(): ByteArray {
        val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(android.graphics.Color.BLUE)
            return ByteArrayOutputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                it.toByteArray()
            }
        } finally { bitmap.recycle() }
    }

    @Test fun realHttpRedirectAndImageBytesArePreserved() = runBlocking {
        val bytes = png()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val count = AtomicInteger()
        server.createContext("/redirect") { exchange ->
            count.incrementAndGet()
            exchange.responseHeaders.add("Location", "/image")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/image") { exchange ->
            count.incrementAndGet()
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val fetched = requireNotNull(testFetcher().fetch(url(server, "/redirect"), 1024 * 1024))
            assertEquals("image/png", fetched.mime)
            assertArrayEquals(bytes, fetched.bytes)
            assertEquals(2, count.get())
        } finally { server.stop(0) }
    }

    @Test fun streamedLimitAndMimeMismatchAreRejected() = runBlocking {
        val bytes = png()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/large") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, 0) // chunked; no length to trust
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/wrong-mime") { exchange ->
            exchange.responseHeaders.add("Content-Type", "image/jpeg")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val fetcher = testFetcher()
            assertNull(fetcher.fetch(url(server, "/large"), 8))
            assertNull(fetcher.fetch(url(server, "/wrong-mime"), 1024 * 1024))
        } finally { server.stop(0) }
    }

    @Test fun numericPrivateRedirectDoesNotReachFixture() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val blocked = AtomicInteger()
        server.createContext("/redirect") { exchange ->
            exchange.responseHeaders.add("Location", "http://127.0.0.1:" + server.address.port + "/private")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/private") { exchange ->
            blocked.incrementAndGet()
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }
        server.start()
        try {
            assertNull(testFetcher().fetch(url(server, "/redirect"), 1024 * 1024))
            assertEquals(0, blocked.get())
        } finally { server.stop(0) }
    }

    private fun testFetcher(): OfflineImageFetcher = OfflineImageFetcher(
        OkHttpClient.Builder().proxy(Proxy.NO_PROXY).followRedirects(false)
            .followSslRedirects(false)
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    require(hostname == "fixture.test")
                    return listOf(InetAddress.getByName("127.0.0.1"))
                }
            }).build()
    )

    private fun url(server: HttpServer, path: String) =
        ("http://fixture.test:" + server.address.port + path).toHttpUrl()
}

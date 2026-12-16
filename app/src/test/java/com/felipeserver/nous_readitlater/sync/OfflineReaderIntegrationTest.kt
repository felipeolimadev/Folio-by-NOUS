package com.felipeserver.nous_readitlater.sync

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.felipeserver.nous_readitlater.ReaderMarkdownCache
import com.felipeserver.nous_readitlater.prepareReaderDocument
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.utils.resolveImageLink
import kotlinx.coroutines.runBlocking
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Base64
import java.util.UUID

/** Exercises the same document preparation and renderer AST used by the
 * reader. Restored bytes are a synthetic fixture, not a network acquisition. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class OfflineReaderIntegrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val id = UUID.randomUUID().toString()
    private val png = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aS1sAAAAASUVORK5CYII=")
    private val direct = "https://example.com/image.png"
    private val referenced = "https://example.com/hero.png"
    private val missing = "https://example.com/missing.png"

    @After fun clearDerivedMemory() = ReaderMarkdownCache.clear()

    @Test fun restoredImagesRemainLocalAfterDerivedCachesAreCleared() = runBlocking {
        val markdown = "![Direct]($direct)\n\n![Hero][hero]\n\n![Missing]($missing)\n\n" +
            "[hero]: <$referenced>\n\n~~~\n![Example]($direct)\n~~~"
        val original = markdown.toByteArray(Charsets.UTF_8)
        val media = SyncMediaStore(context)
        media.saveRestored(id, direct, "image/png", png)
        media.saveRestored(id, referenced, "image/png", png)

        // Fresh document preparation, after clearing only disposable derived
        // data in the isolated Robolectric application sandbox.
        ReaderMarkdownCache.clear()
        context.cacheDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
        val state = prepareReaderDocument(context, id, markdown).state as State.Success
        val links = imageLinks(state)
        assertEquals(3, links.size)
        val directFile = requireNotNull(Uri.parse(links[0]).path).let(::File)
        val heroFile = requireNotNull(Uri.parse(links[1]).path).let(::File)
        assertEquals("file", Uri.parse(links[0]).scheme)
        assertEquals("file", Uri.parse(links[1]).scheme)
        assertEquals(directFile.canonicalFile, heroFile.canonicalFile)
        assertTrue(directFile.canonicalPath.startsWith(File(context.filesDir, "offline-images-v1/blobs").canonicalPath + File.separator))
        assertArrayEquals(png, directFile.readBytes())
        assertEquals(missing, links[2])
        assertTrue(state.content.contains("![Example]($direct)"))
        assertArrayEquals(original, markdown.toByteArray(Charsets.UTF_8))
    }

    @Test fun corruptedPersistedImageDoesNotRemainInPreparedReader() = runBlocking {
        val markdown = "![Direct]($direct)"
        val media = SyncMediaStore(context)
        media.saveRestored(id, direct, "image/png", png)
        val local = requireNotNull(media.resolveFile(id, direct))
        val before = prepareReaderDocument(context, id, markdown).state as State.Success
        assertEquals("file", Uri.parse(imageLinks(before).single()).scheme)
        // Same-length corruption must not be accepted by the reader's
        // persistent mapping or by an existing parsed Markdown cache entry.
        local.writeBytes(png.mapIndexed { index, byte ->
            if (index == 0) (byte.toInt() xor 1).toByte() else byte
        }.toByteArray())
        val after = prepareReaderDocument(context, id, markdown).state as State.Success
        assertEquals(direct, imageLinks(after).single())
        assertNotEquals(before.content, after.content)
    }

    @Test fun mediaPublicationKeepsCanonicalReaderPositionAndNavigation() = runBlocking {
        val markdown = "# Heading\n\nParagraph before.\n\n![Direct]($direct)\n\n## Later\n\nParagraph after."
        val before = prepareReaderDocument(context, id, markdown)
        SyncMediaStore(context).saveRestored(id, direct, "image/png", png)
        val after = prepareReaderDocument(context, id, markdown)
        assertEquals("file", Uri.parse(imageLinks(after.state as State.Success).single()).scheme)
        assertEquals(before.index, after.index)
        assertEquals(before.navigation, after.navigation)
        assertEquals(before.index!!.itemCount, after.index!!.itemCount)
    }

    private fun imageLinks(state: State.Success): List<String> {
        val result = mutableListOf<String>()
        val pending = ArrayDeque<ASTNode>()
        pending.add(state.node)
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (node.type == MarkdownElementTypes.IMAGE) {
                val ref = requireNotNull(node.resolveImageLink(state.content, state.referenceLinkHandler)) {
                    "Image destination missing: " + state.content.substring(node.startOffset, node.endOffset) +
                        "; children=" + node.children.map { it.type.toString() }
                }
                result += ref.removePrefix("<").removeSuffix(">")
            } else node.children.asReversed().forEach(pending::addFirst)
        }
        return result
    }
}

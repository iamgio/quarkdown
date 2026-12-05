package com.quarkdown.core.source

import com.quarkdown.core.lexer.TokenCoordinates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Tests for [SourceLocation] and its resolution.
 */
class SourceLocationTest {
    private val file = SourceInput.of(Source.File("doc.qd", "ab\ncd\nef"))

    @Test
    fun `coordinates at offsets`() {
        val source = file.source
        assertEquals(TokenCoordinates(0, 0), source.coordinatesAt(0))
        assertEquals(TokenCoordinates(1, 1), source.coordinatesAt(4))
        // End of text, no trailing newline.
        assertEquals(TokenCoordinates(2, 2), source.coordinatesAt(8))
        // After a trailing newline.
        assertEquals(TokenCoordinates(1, 0), Source.Generated("a\n").coordinatesAt(2))
    }

    @Test
    fun `resolve file location`() {
        val resolved = SourceLocation(file, 4, 7, expandedFrom = null).resolve()
        assertEquals("doc.qd", resolved.path)
        assertEquals(4..6, resolved.range)
        assertEquals("d\ne", resolved.text)
        assertEquals(TokenCoordinates(1, 1), resolved.start)
        assertEquals(TokenCoordinates(2, 1), resolved.end)
        assertNull(resolved.expandedFrom)
    }

    @Test
    fun `resolve chain and generated source`() {
        val call = SourceLocation(file, 0, 2, expandedFrom = null)
        val resolved = SourceLocation(SourceInput.of("xyz"), 1, 2, expandedFrom = call).resolve()
        assertNull(resolved.path)
        assertEquals("y", resolved.text)
        assertEquals(TokenCoordinates(0, 0), resolved.expandedFrom!!.start)
        assertEquals("doc.qd", resolved.expandedFrom!!.path)
    }

    @Test
    fun `readable text is what was lexed, without the gaps of the input`() {
        val quote = SourceInput.of(Source.File("q.qd", "> .col\n>     Hi")).dropLinePrefixes { 2 }
        val resolved = SourceLocation(quote, 2, 15, expandedFrom = null).resolve()
        assertEquals(".col\n>     Hi", resolved.text)
        assertEquals(".col\n    Hi", resolved.readableText)
    }

    @Test
    fun `a CRLF file resolves like its LF copy`() {
        val crlf = SourceInput.of(Source.File("crlf.qd", "ab\r\ncd"))
        val lf = SourceInput.of(Source.File("lf.qd", "ab\ncd"))
        assertEquals(
            SourceLocation(lf, 3, 5, expandedFrom = null).resolve().start,
            SourceLocation(crlf, 3, 5, expandedFrom = null).resolve().start,
        )
        assertEquals(TokenCoordinates(1, 0), SourceLocation(crlf, 3, 5, expandedFrom = null).resolve().start)
    }

    @Test
    fun `stack trace of a location in a file`() {
        val input = SourceInput.of(Source.File("/docs/main.qd", "ab\ncd"))
        assertEquals(listOf("/docs/main.qd:2:2"), SourceLocation(input, 4, 5, expandedFrom = null).stackTrace())
    }

    @Test
    fun `stack trace lists the function calls a location was expanded from`() {
        val input = SourceInput.of(Source.File("/docs/main.qd", "ab\ncd"))
        val call = SourceLocation(input, 0, 2, expandedFrom = null)
        assertEquals(
            listOf("/docs/main.qd:2:1", "/docs/main.qd:1:1"),
            SourceLocation(input, 3, 5, expandedFrom = call).stackTrace(),
        )
    }

    @Test
    fun `stack trace skips text that is not in a file`() {
        val file = SourceInput.of(Source.File("/docs/main.qd", "ab\ncd"))
        val call = SourceLocation(file, 3, 5, expandedFrom = null)
        val generated = SourceLocation(SourceInput.of("xyz"), 0, 1, expandedFrom = call)
        assertEquals(listOf("/docs/main.qd:2:1"), generated.stackTrace())
        assertEquals(emptyList(), SourceLocation(SourceInput.of("xyz"), 0, 1, expandedFrom = null).stackTrace())
    }
}

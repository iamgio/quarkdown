package com.quarkdown.core.source

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Tests for reading a [SourceInput].
 */
class SourceInputTest {
    @Test
    fun `whole source reads every character`() {
        val input = SourceInput.of(Source.Generated("ab\ncd"))
        assertEquals(0, input.start)
        assertEquals(5, input.end)
        assertEquals("ab\ncd", input.text)
        assertEquals('\n', input[2])
    }

    @Test
    fun `virtual newline at the end`() {
        val input = SourceInput.of(Source.Generated("ab\ncd"))
        assertEquals('\n', input[5])
        assertFalse(input.isReadable(5))
        assertEquals("ab\ncd", input.text(0, 5))
    }

    @Test
    fun `ranges skip gaps`() {
        val input = SourceInput(Source.Generated("> a\n> b\n"), listOf(2..3, 6..7))
        assertEquals("a\nb\n", input.text)
        assertEquals(6, input.next(3))
        assertEquals(3, input.previous(6))
        assertEquals("a\nb\n", input.text(2, 8))
        assertFalse(input.isReadable(4))
        assertTrue(input.isReadable(6))
    }

    @Test
    fun `next of the last readable character is the end`() {
        val input = SourceInput(Source.Generated("> a\n> b"), listOf(2..3, 6..6))
        assertEquals(7, input.end)
        assertEquals(7, input.next(6))
    }

    @Test
    fun `text between positions skips gaps`() {
        val input = SourceInput(Source.Generated("> ab\n> cd"), listOf(2..4, 7..8))
        assertEquals("b\nc", input.text(3, 8))
    }

    @Test
    fun `empty input`() {
        val input = SourceInput.of("")
        assertEquals("", input.text)
        assertEquals(0, input.start)
        assertEquals(0, input.end)
        assertEquals('\n', input[0])
    }

    @Test
    fun `CRLF is normalized`() {
        assertEquals("a\nb", Source.Generated("a\r\nb").text)
        assertEquals("a\nb", Source.File("p", "a\r\nb").text)
    }

    @Test
    fun `sources compare by content`() {
        assertEquals(Source.Generated("x"), Source.Generated("x"))
        assertEquals(Source.File("p", "x"), Source.File("p", "x"))
        assertNotEquals<Source>(Source.File("p", "x"), Source.File("q", "x"))
        assertNotEquals<Source>(Source.File("p", "x"), Source.Generated("x"))
    }

    @Test
    fun `inputs compare by source and ranges`() {
        val source = Source.Generated("abc")
        assertEquals(SourceInput(source, listOf(0..1)), SourceInput(Source.Generated("abc"), listOf(0..1)))
        assertNotEquals(SourceInput(source, listOf(0..1)), SourceInput(source, listOf(1..2)))
    }

    @Test
    fun `the virtual newline can be stepped past and sliced`() {
        val input = SourceInput.of(Source.Generated("ab"))
        assertEquals(2, input.next(1))
        assertEquals(3, input.next(2))
        assertEquals("ab\n", input.text(0, 3))
    }

    @Test
    fun `text of an input is its readable text`() {
        val input = SourceInput(Source.Generated("> a\n> b"), listOf(2..3, 6..6))
        assertEquals("a\nb", input.toString())
    }
}

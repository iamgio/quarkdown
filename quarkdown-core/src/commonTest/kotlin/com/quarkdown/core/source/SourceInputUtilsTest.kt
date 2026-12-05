package com.quarkdown.core.source

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Tests for the operations that narrow a [SourceInput] without copying it.
 */
class SourceInputUtilsTest {
    private fun input(text: String) = SourceInput.of(text)

    @Test
    fun `slice keeps readable characters between two positions`() {
        val sliced = input("Hello, world").slice(7, 12)
        assertEquals("world", sliced.text)
        assertEquals(listOf(7..11), sliced.ranges)
    }

    @Test
    fun `trim keeps positions`() {
        val trimmed = input("x  ab  x").slice(1, 7).trim()
        assertEquals("ab", trimmed.text)
        assertEquals(3, trimmed.start)
    }

    @Test
    fun `trimStart and trimEnd`() {
        val source = input("  ab  ")
        assertEquals("ab  ", source.trimStart().text)
        assertEquals("  ab", source.trimEnd().text)
    }

    @Test
    fun `lines include their terminator`() {
        val lines = input("a\nbc\nd").lines()
        assertEquals(listOf("a\n", "bc\n", "d"), lines.map { it.text })
        assertEquals(listOf(0, 2, 5), lines.map { it.start })
    }

    @Test
    fun `dropLinePrefixes removes quote markers`() {
        val narrowed =
            input("> a\n> b\n>c").dropLinePrefixes { line ->
                when {
                    line.text.startsWith("> ") -> 2
                    line.text.startsWith(">") -> 1
                    else -> 0
                }
            }
        assertEquals("a\nb\nc", narrowed.text)
        assertEquals(listOf(2..3, 6..7, 9..9), narrowed.ranges)
    }

    @Test
    fun `trimIndent equals String trimIndent`() {
        val text = "\n    a\n      b\n    "
        val trimmed = input(text).trimIndent()
        assertEquals(text.trimIndent(), trimmed.text)
        assertEquals(5, trimmed.start)
    }

    @Test
    fun `trimIndent without blank first and last lines`() {
        val text = "  a\n    b\n  c"
        assertEquals(text.trimIndent(), input(text).trimIndent().text)
    }

    @Test
    fun `trimIndent with a blank middle line`() {
        val text = "    a\n\n    b"
        assertEquals(text.trimIndent(), input(text).trimIndent().text)
    }

    @Test
    fun `dropIndent equals the list item de-indentation`() {
        val item = input("- a\n  b\n   c").slice(2, 12)
        val narrowed = item.dropIndent(minIndent = 2)
        assertEquals("a\nb\n c", narrowed.text)
        assertEquals(2, narrowed.start)
    }

    @Test
    fun `nested narrowing`() {
        val quote = { line: SourceInput ->
            if (line.text.startsWith("> ")) {
                2
            } else if (line.text.startsWith(">")) {
                1
            } else {
                0
            }
        }
        val outer = input("> - > x\n>   > y").dropLinePrefixes(quote)
        assertEquals("- > x\n  > y", outer.text)

        val item = outer.slice(outer.start + 2, outer.end).dropIndent(minIndent = 2)
        assertEquals("> x\n> y", item.text)

        val inner = item.dropLinePrefixes(quote)
        assertEquals("x\ny", inner.text)
        assertEquals(listOf(6..7, 14..14), inner.ranges)
    }

    @Test
    fun `without removes middle ranges`() {
        val narrowed = input("a<!-- c -->b").without(listOf(1..10))
        assertEquals("ab", narrowed.text)
        assertEquals(11, narrowed.next(0))
    }

    @Test
    fun `removePrefix is case-insensitive when asked`() {
        val narrowed = input("Tip: hi").removePrefix("tip: ", ignoreCase = true)
        assertEquals("hi", narrowed?.text)
        assertEquals(5, narrowed?.start)
    }

    @Test
    fun `removePrefix of an absent prefix`() {
        assertNull(input("Note: hi").removePrefix("tip: ", ignoreCase = true))
    }

    @Test
    fun `emptied input sits at the original start`() {
        val emptied = input("x   ").slice(1, 4).trim()
        assertEquals("", emptied.text)
        assertEquals(1, emptied.start)
        assertEquals(1, emptied.end)
    }

    @Test
    fun `empty input stays valid`() {
        val empty = input("")
        assertEquals("", empty.trim().text)
        assertEquals("", empty.trimIndent().text)
        assertEquals(emptyList(), empty.lines().map { it.text })
    }
}

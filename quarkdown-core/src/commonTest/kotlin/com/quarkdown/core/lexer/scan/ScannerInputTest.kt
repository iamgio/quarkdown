package com.quarkdown.core.lexer.scan

import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.dropLinePrefixes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Tests for scanning a [SourceInput] whose ranges are separated by gaps.
 */
class ScannerInputTest {
    // "ab\ncd", read from a block quote: ranges [2, 5) and [7, 9).
    private val quoted = SourceInput.of("> ab\n> cd").dropLinePrefixes { 2 }

    @Test
    fun `takeWhile stops at an absolute position`() {
        val scanner = Scanner(quoted)
        scanner.takeWhile { it != '\n' }
        assertEquals(4, scanner.index)
    }

    @Test
    fun `slice skips gaps`() {
        val scanner = Scanner(quoted, limit = quoted.end)
        val mark = scanner.mark()
        scanner.takeWhile { true }
        assertEquals("ab\ncd", scanner.sliceFrom(mark))
    }

    @Test
    fun `peek steps over gaps`() {
        assertEquals('\n', Scanner(quoted, index = 3).peek(1))
        assertEquals('c', Scanner(quoted, index = 4).peek(1))
        assertEquals('b', Scanner(quoted, index = 7).peek(-2))
    }

    @Test
    fun `previous steps over gaps`() {
        assertEquals('\n', Scanner(quoted, index = 7).previous())
    }

    @Test
    fun `take matches text across a gap`() {
        val scanner = Scanner(quoted, index = 3)
        assertTrue(scanner.take("b\nc"))
        assertEquals(8, scanner.index)
    }

    @Test
    fun `end of input`() {
        val scanner = Scanner(quoted, limit = quoted.end, index = quoted.end)
        assertTrue(scanner.isAtEnd)
    }

    @Test
    fun `the virtual newline is readable by default`() {
        val scanner = Scanner(quoted, index = quoted.end)
        assertEquals('\n', scanner.peek())
    }

    @Test
    fun `lines of an input with gaps`() {
        val lines = Lines.of(quoted)
        assertEquals(listOf(2, 7), lines.map { it.start })
        assertEquals(listOf(4, 9), lines.map { it.end })
        assertEquals(listOf("ab", "cd"), lines.map { it.text })
        assertEquals(7, lines.first().nextStart)
    }
}

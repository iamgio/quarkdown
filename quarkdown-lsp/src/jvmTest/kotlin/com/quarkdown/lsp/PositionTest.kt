package com.quarkdown.lsp

import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.pattern.QuarkdownPatterns
import com.quarkdown.lsp.util.getByPatternContaining
import com.quarkdown.lsp.util.getChar
import com.quarkdown.lsp.util.hasFollowingIndentedLine
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests for the LSP4J Position utility functions.
 */
class PositionTest {
    @Test
    fun `get char`() {
        val text = "Hello\nWorld"
        val position = CursorPosition(1, 3)
        val char = position.getChar(text)
        assert(char == 'r')
    }

    @Test
    fun `get function call name, beginning of the word`() {
        val text = "hello .funcall {x} world"
        val position = CursorPosition(0, 8) // Position of 'f' in 'funcall'
        val functionCallName =
            position.getByPatternContaining(
                pattern = QuarkdownPatterns.FunctionCall.identifierInCall,
                text = text,
            )
        assertEquals("funcall", functionCallName)
    }

    @Test
    fun `get function call name, mid-word`() {
        val text = "hello .funcall {x} world"
        val position = CursorPosition(0, 10) // Position of 'n' in 'funcall'
        val functionCallName =
            position.getByPatternContaining(
                pattern = QuarkdownPatterns.FunctionCall.identifierInCall,
                text = text,
            )
        assertEquals("funcall", functionCallName)
    }

    @Test
    fun `get function call name, not in function call`() {
        val text = "hello .funcall {x} world"
        val position = CursorPosition(0, 5) // Position of 'o' in 'hello'
        val functionCallName =
            position.getByPatternContaining(
                pattern = QuarkdownPatterns.FunctionCall.identifierInCall,
                text = text,
            )
        assertNull(functionCallName)
    }

    @Test
    fun `has following indented line`() {
        assertTrue(".\n    hello".hasFollowingIndentedLine(1))
        assertTrue(".\n    ".hasFollowingIndentedLine(1))
        assertTrue(".\n\n    hello".hasFollowingIndentedLine(1))
        assertTrue(".\n  hello".hasFollowingIndentedLine(1, minExtraIndent = 2))
        assertTrue("    .\n        hello".hasFollowingIndentedLine(5))
        assertTrue("\t.\n\t\thello".hasFollowingIndentedLine(2))

        assertFalse(".".hasFollowingIndentedLine(1))
        assertFalse(".\n".hasFollowingIndentedLine(1))
        assertFalse(".\nhello".hasFollowingIndentedLine(1))
        assertFalse(".\n hello".hasFollowingIndentedLine(1, minExtraIndent = 2))
        assertFalse(".\n\nhello".hasFollowingIndentedLine(1))
        assertFalse("    .\n    hello".hasFollowingIndentedLine(5))
        assertFalse("    .\n  hello".hasFollowingIndentedLine(5))
    }
}

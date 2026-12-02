package com.quarkdown.core.lexer.scan.inline.base

import com.quarkdown.core.lexer.tokens.EntityToken
import com.quarkdown.core.lexer.tokens.EscapeToken
import com.quarkdown.core.lexer.tokens.LineBreakToken
import com.quarkdown.core.source.SourceInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SimpleInlineRecognizersTest {
    @Test
    fun `escapes one punctuation character`() {
        assertEquals("#", (EscapeRecognizer.recognize(SourceInput.of("\\#x\n"), 0)!!.token as EscapeToken).character)
        assertNull(EscapeRecognizer.recognize(SourceInput.of("\\a\n"), 0))
        assertNull(EscapeRecognizer.recognize(SourceInput.of("a\n"), 0))
    }

    @Test
    fun `reads named, decimal and hexadecimal entities in either case`() {
        assertEquals("copy", (EntityRecognizer.recognize(SourceInput.of("&copy;\n"), 0)!!.token as EntityToken).body)
        assertEquals("35", (EntityRecognizer.recognize(SourceInput.of("&#35;\n"), 0)!!.token as EntityToken).numeric)
        assertEquals("22", (EntityRecognizer.recognize(SourceInput.of("&#x22;\n"), 0)!!.token as EntityToken).numeric)
        assertEquals("22", (EntityRecognizer.recognize(SourceInput.of("&#X22;\n"), 0)!!.token as EntityToken).numeric)
        assertEquals(
            "&nbsp",
            EntityRecognizer
                .recognize(SourceInput.of("&nbsp\n"), 0)!!
                .token.data.text,
        )
    }

    @Test
    fun `tells hard breaks from soft ones and ignores a trailing newline`() {
        assertTrue((LineBreakRecognizer.recognize(SourceInput.of("a  \nb\n"), 1)!!.token as LineBreakToken).isHard)
        assertTrue((LineBreakRecognizer.recognize(SourceInput.of("a\\\nb\n"), 1)!!.token as LineBreakToken).isHard)
        assertFalse((LineBreakRecognizer.recognize(SourceInput.of("a\nb\n"), 1)!!.token as LineBreakToken).isHard)
        assertNull(LineBreakRecognizer.recognize(SourceInput.of("a\n\n"), 1))
    }
}

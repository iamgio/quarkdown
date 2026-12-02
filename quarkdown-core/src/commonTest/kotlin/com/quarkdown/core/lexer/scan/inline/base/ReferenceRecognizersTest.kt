package com.quarkdown.core.lexer.scan.inline.base

import com.quarkdown.core.lexer.tokens.ReferenceFootnoteToken
import com.quarkdown.core.lexer.tokens.ReferenceLinkToken
import com.quarkdown.core.source.SourceInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReferenceRecognizersTest {
    private fun reference(source: String) = ReferenceLinkRecognizer.recognize(SourceInput.of("$source\n"), 0)?.token as ReferenceLinkToken?

    private fun footnote(source: String) =
        ReferenceFootnoteRecognizer.recognize(SourceInput.of("$source\n"), 0)?.token as ReferenceFootnoteToken?

    @Test
    fun `reads the three reference link shapes`() {
        assertEquals("r", reference("[l][r]")!!.reference?.text)
        assertNull(reference("[l][]")!!.reference?.text)
        assertNull(reference("[l]")!!.reference?.text)
        assertEquals("[l][r]", reference("[l][r]")!!.data.text)
    }

    @Test
    fun `reads footnote references and all-in-one definitions`() {
        assertEquals("f", footnote("[^f]")!!.label)
        assertNull(footnote("[^f]")!!.definition?.text)
        assertEquals("d", footnote("[^f: d]")!!.definition?.text)
        assertEquals("d", footnote("[^: d]")!!.definition?.text)
        assertNull(footnote("[f]"))
    }
}

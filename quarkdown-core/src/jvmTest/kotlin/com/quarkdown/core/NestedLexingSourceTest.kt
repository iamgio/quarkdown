package com.quarkdown.core

import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.flavor.InlineLexerVariant
import com.quarkdown.core.flavor.LexerFactory
import com.quarkdown.core.flavor.MarkdownFlavor
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.lexer.Lexer
import com.quarkdown.core.lexer.acceptAll
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests that parsers hand nested content to lexers as inputs over the original source, read in place.
 */
class NestedLexingSourceTest {
    /**
     * A lexer factory that records every input handed to an inline lexer.
     */
    private class RecordingLexerFactory(
        private val base: LexerFactory,
    ) : LexerFactory by base {
        val inlineInputs = mutableListOf<SourceInput>()

        override fun newInlineLexer(
            input: SourceInput,
            variant: InlineLexerVariant,
        ): Lexer {
            inlineInputs += input
            return base.newInlineLexer(input, variant)
        }
    }

    /**
     * Lexes and parses [text] as a file.
     * @return the inputs that were handed to inline lexers along the way
     */
    private fun inlineInputsOf(text: String): List<SourceInput> {
        val recorder = RecordingLexerFactory(QuarkdownFlavor.lexerFactory)
        val flavor =
            object : MarkdownFlavor by QuarkdownFlavor {
                override val lexerFactory: LexerFactory = recorder
            }
        val context = MutableContext(flavor)
        context.attachMockPipeline()

        flavor.lexerFactory
            .newBlockLexer(SourceInput.of(Source.File("t.qd", text)))
            .tokenize()
            .acceptAll(flavor.parserFactory.newParser(context))
            .toList()

        return recorder.inlineInputs
    }

    private fun List<SourceInput>.startOf(text: String): Int = single { it.text == text }.start

    @Test
    fun `paragraph in a blockquote in a list item`() {
        assertEquals(8, inlineInputsOf("- a\n  > b *c*\n").startOf("b *c*"))
    }

    @Test
    fun `list item with tabs`() {
        val inputs = inlineInputsOf("- a\tb\n  \tc *d*\n")
        val paragraph = inputs.single { it.text.startsWith("a\tb") }
        assertEquals(2, paragraph.start)
        // The emphasis on the continuation line, past the tabs.
        assertEquals(11, paragraph.indexOf('*', paragraph.start))
    }

    @Test
    fun `heading and paragraph`() {
        val inputs = inlineInputsOf("# T *x*\n\nab\n")
        assertEquals(2, inputs.startOf("T *x*"))
        assertEquals(9, inputs.startOf("ab"))
    }

    @Test
    fun `table cells`() {
        val inputs = inlineInputsOf("| a | b \\| c |\n|---|---|\n| *d* | e |\n")
        assertEquals(2, inputs.startOf("a"))

        val escaped = inputs.single { it.text == "b | c" }
        assertEquals(6, escaped.start)
        // The unescaped separator is read past its backslash.
        assertEquals(9, escaped.indexOf('|', escaped.start))

        assertEquals(27, inputs.startOf("*d*"))
    }

    @Test
    fun `table caption`() {
        val inputs = inlineInputsOf("| a |\n|---|\n| b |\n\"Cap *x*\"\n")
        assertEquals(19, inputs.startOf("Cap *x*"))
    }

    @Test
    fun `fenced code caption`() {
        assertEquals(7, inlineInputsOf("```kt \"A *b*\"\ncode\n```\n").startOf("A *b*"))
    }
}

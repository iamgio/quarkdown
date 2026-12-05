package com.quarkdown.core

import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.locationOf
import com.quarkdown.core.context.parse
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.SourceLocation
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests that function calls are located where they were written,
 * regardless of the block they are nested in: nested content is lexed in place.
 */
class FunctionCallSourceRangeTest {
    /**
     * Parses [source] and returns the function calls registered for expansion, in registration order,
     * each with its location.
     */
    private fun registeredCalls(source: String): List<SourceLocation?> {
        val context = MutableContext(QuarkdownFlavor)
        context.attachMockPipeline()

        val lexer = QuarkdownFlavor.lexerFactory.newBlockLexer(SourceInput.of(Source.Generated(source)))
        context.parse(lexer.tokenize())

        return context.dequeueAllFunctionCalls().map(context::locationOf)
    }

    /**
     * Asserts that each registered call in [source] covers the corresponding text in [calls], in order.
     */
    private fun assertRanges(
        source: String,
        vararg calls: String,
    ) {
        val locations = registeredCalls(source)
        assertEquals(calls.size, locations.size, "Calls in:\n$source")

        var searchFrom = 0
        locations.zip(calls).forEach { (location, call) ->
            val start = source.indexOf(call, searchFrom)
            assertEquals(
                start until start + call.length,
                location?.let { it.start until it.endExclusive },
                "Location of $call in:\n$source",
            )
            searchFrom = start + call.length
        }
    }

    @Test
    fun `top-level block call`() = assertRanges("Intro\n\n.func {x}", ".func {x}")

    @Test
    fun `inline call at the beginning of the document`() = assertRanges("Hello .func {x} world", ".func {x}")

    @Test
    fun `inline call in a later paragraph`() = assertRanges("# Title\n\nHello .func {x} world", ".func {x}")

    @Test
    fun `inline call in an indented paragraph`() = assertRanges("# Title\n\n   Hello .func {x}", ".func {x}")

    @Test
    fun `inline call on a later line of a paragraph`() = assertRanges("Intro\n\nFirst line\nsecond .func {x}", ".func {x}")

    @Test
    fun `inline call in emphasis`() = assertRanges("Intro\n\nHello **bold .func {x}**", ".func {x}")

    @Test
    fun `inline call in a heading`() = assertRanges("Intro\n\n# Title .func {x}", ".func {x}")

    @Test
    fun `inline call in a setext heading`() = assertRanges("Intro\n\nTitle .func {x}\n===", ".func {x}")

    @Test
    fun `inline call in a footnote definition`() = assertRanges("Intro\n\n[^note]: Text .func {x}", ".func {x}")

    @Test
    fun `block call in a list item`() = assertRanges("Intro\n\n- .func {x}", ".func {x}")

    @Test
    fun `block call in a later list item`() = assertRanges("Intro\n\n- A\n- B\n- .func {x}", ".func {x}")

    @Test
    fun `block call on an indented line of a list item`() = assertRanges("Intro\n\n- A\n\n  .func {x}", ".func {x}")

    @Test
    fun `block call in a block quote`() = assertRanges("Intro\n\n> .func {x}", ".func {x}")

    @Test
    fun `block call on a later line of a block quote`() = assertRanges("Intro\n\n> A\n>\n> .func {x}", ".func {x}")

    @Test
    fun `block call in a typed block quote`() = assertRanges("Intro\n\n> Tip: hello\n>\n> .func {x}", ".func {x}")

    @Test
    fun `block call in a list inside a block quote`() = assertRanges("Intro\n\n> - A\n>   - .func {x}", ".func {x}")

    @Test
    fun `several calls keep their own ranges`() =
        assertRanges(
            ".first\n\nText .second {a}\n\n- .third\n\n> Quote .fourth",
            ".first",
            ".second {a}",
            ".third",
            ".fourth",
        )

    @Test
    fun `block call in a tab-indented quote`() = assertRanges("Intro\n\n>\t.func {x}", ".func {x}")

    @Test
    fun `inline call on a lazy continuation line of a quote`() = assertRanges("Intro\n\n> A\n.func {x}", ".func {x}")

    @Test
    fun `inline call in a table cell with an escaped pipe`() = assertRanges("| a \\| b .func {x} |\n|---|", ".func {x}")

    @Test
    fun `inline call in a link label`() = assertRanges("Intro\n\n[a .func {x}](https://example.com)", ".func {x}")

    @Test
    fun `inline call in a link title`() = assertRanges("Intro\n\n[a](https://example.com \"t .func {x}\")", ".func {x}")

    @Test
    fun `inline call in an image label`() = assertRanges("Intro\n\n![a .func {x}](img.png)", ".func {x}")

    @Test
    fun `inline call in a reference footnote definition`() = assertRanges("Intro\n\nText[^: note .func {x}]", ".func {x}")

    @Test
    fun `inline call in a link definition label`() = assertRanges("Intro\n\n[a .func {x}]: https://example.com", ".func {x}")

    @Test
    fun `inline call in emphasis spanning two quote lines`() = assertRanges("Intro\n\n> **a\n> b .func {x}**", ".func {x}")

    @Test
    fun `block call with a body in a quote ends at its body, not past the next marker`() =
        assertRanges("Intro\n\n> .center\n>     body\n> after", ".center\n>     body\n")
}

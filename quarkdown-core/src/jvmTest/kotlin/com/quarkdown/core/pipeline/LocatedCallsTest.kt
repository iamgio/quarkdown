package com.quarkdown.core.pipeline

import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.function.call.sourceInput
import com.quarkdown.core.parser.parseLocatedCalls
import com.quarkdown.core.pipeline.analysis.LocatedCalls
import com.quarkdown.core.source.SourceInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocatedCallsTest {
    private val context = MutableContext()
    private val text = ".outer {a}\n    .inner {b}\n\n.next {c}\n"
    private val input = SourceInput.of(text)
    private val calls = LocatedCalls.of(context.parseLocatedCalls(input))

    @Test
    fun `parsing calls neither runs, queues, nor mutates source locations`() {
        val fresh = MutableContext()
        val parsed = fresh.parseLocatedCalls(input)
        assertEquals(listOf("outer", "next"), parsed.map { it.first.name })
        assertTrue(fresh.attributes.functionCalls.isEmpty())
        assertTrue(
            fresh.attributes.sourceLocations
                .locatedIn(input.source)
                .isEmpty(),
        )
    }

    @Test
    fun `parsing nested blockquote calls isolates recursive locations`() {
        val fresh = MutableContext()
        val quoted = SourceInput.of("> .sum {1} {2}\n")
        val parsed = fresh.parseLocatedCalls(quoted)
        assertEquals(listOf("sum"), parsed.map { it.first.name })
        assertTrue(fresh.attributes.functionCalls.isEmpty())
        assertTrue(
            fresh.attributes.sourceLocations
                .locatedIn(quoted.source)
                .isEmpty(),
        )
    }

    @Test
    fun `the innermost call at a position`() {
        assertEquals("outer", calls.innermostAt(2)?.node?.name)
        assertEquals("next", calls.innermostAt(text.indexOf(".next") + 1)?.node?.name)
        assertNull(LocatedCalls.of(context.parseLocatedCalls(SourceInput.of("Text\n\n.next {c}\n"))).innermostAt(1))
    }

    @Test
    fun `a body reaches the blank indented line that follows it`() {
        val text = ".outer\n    body\n    "
        val call = LocatedCalls.of(context.parseLocatedCalls(SourceInput.of(text))).innermostAt(text.length)
        assertEquals("outer", call?.node?.name)
        assertEquals(
            "body",
            call
                ?.argumentAt(text.length)
                ?.sourceInput
                ?.text
                ?.trim(),
        )
    }

    @Test
    fun `within filters calls to a source portion`() {
        val portion = SourceInput(input.source, listOf(text.indexOf(".next") until text.length - 1))
        assertEquals(
            "next",
            calls
                .within(portion)
                .innermostAt(text.indexOf(".next") + 1)
                ?.node
                ?.name,
        )
        assertNull(calls.within(SourceInput(input.source, listOf(0 until 1))).innermostAt(0))
    }
}

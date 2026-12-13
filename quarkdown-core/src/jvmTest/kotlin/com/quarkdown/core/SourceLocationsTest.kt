package com.quarkdown.core

import com.quarkdown.core.ast.NestableNode
import com.quarkdown.core.ast.base.inline.Text
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.locationOf
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.lexer.Token
import com.quarkdown.core.lexer.TokenData
import com.quarkdown.core.lexer.tokens.PlainTextToken
import com.quarkdown.core.parser.parse
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.SourceLocations
import com.quarkdown.core.util.node.flattenedChildren
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests for [SourceLocations], the table of where nodes were written.
 */
class SourceLocationsTest {
    private val locations = SourceLocations()
    private val file = SourceInput.of(Source.File("t.qd", "xx a b"))

    private fun token(
        start: Int,
        end: Int,
        input: SourceInput = file,
    ): Token = PlainTextToken(TokenData(input.text(start, end), start until end, input))

    private fun callNode(): FunctionCallNode = FunctionCallNode(MutableContext(QuarkdownFlavor), "f", emptyList(), isBlock = false)

    @Test
    fun `record then get`() {
        val node = Text("a")
        locations.record(token(3, 4), node)
        val location = locations[node]!!
        assertSame(file.source, location.source)
        assertEquals(3, location.start)
        assertEquals(4, location.endExclusive)
        assertNull(location.expandedFrom)
    }

    @Test
    fun `sources are those nodes were located in, each once`() {
        val other = SourceInput.of(Source.File("u.qd", "yy"))
        locations.record(token(3, 4), Text("a"))
        locations.record(token(5, 6), Text("b"))
        locations.record(token(0, 1, other), Text("c"))
        val sources = locations.sources()
        assertEquals(2, sources.size)
        assertTrue(sources.any { it === file.source })
        assertTrue(sources.any { it === other.source })
    }

    @Test
    fun `equal sources read twice are two sources`() {
        val again = SourceInput.of(Source.File("t.qd", "xx a b"))
        locations.record(token(3, 4), Text("a"))
        locations.record(token(3, 4, again), Text("b"))
        val sources = locations.sources()
        assertEquals(2, sources.size)
        assertTrue(sources.any { it === file.source })
        assertTrue(sources.any { it === again.source })
    }

    @Test
    fun `no recorded node, no source`() {
        assertTrue(locations.sources().isEmpty())
    }

    @Test
    fun `unknown node has no location`() {
        assertNull(locations[Text("a")])
    }

    @Test
    fun `a token with no input records nothing`() {
        val node = Text("a")
        locations.record(PlainTextToken(TokenData("a", 0..0)), node)
        assertNull(locations[node])
    }

    @Test
    fun `nodes recorded while expanding a call are expanded from it`() {
        val call = callNode()
        locations.record(token(0, 2), call)
        val node = Text("b")
        locations.expanding(call) { locations.record(token(5, 6), node) }
        assertSame(locations[call], locations[node]!!.expandedFrom)
    }

    @Test
    fun `expanding a call without a location keeps the outer call`() {
        val outer = callNode()
        locations.record(token(0, 2), outer)
        val node = Text("b")
        locations.expanding(outer) {
            locations.expanding(callNode()) { locations.record(token(5, 6), node) }
        }
        assertSame(locations[outer], locations[node]!!.expandedFrom)
    }

    @Test
    fun `a node recorded at two places has no location`() {
        val node = Text("a")
        locations.record(token(3, 4), node)
        locations.record(token(5, 6), node)
        assertNull(locations[node])
    }

    @Test
    fun `a node recorded twice at the same place keeps its location`() {
        val node = Text("a")
        locations.record(token(3, 4), node)
        locations.record(token(3, 4), node)
        assertEquals(3, locations[node]!!.start)
    }

    @Test
    fun `cached tokens of a body parsed twice keep their position and get each call`() {
        // The same tokens, as a token cache hands them out, parsed under two different calls.
        val bodyToken = token(5, 6)
        val first = callNode().also { locations.record(token(0, 1), it) }
        val second = callNode().also { locations.record(token(1, 2), it) }
        val a = Text("b")
        val b = Text("b")
        locations.expanding(first) { locations.record(bodyToken, a) }
        locations.expanding(second) { locations.record(bodyToken, b) }
        assertEquals(5, locations[a]!!.start)
        assertEquals(5, locations[b]!!.start)
        assertSame(locations[first], locations[a]!!.expandedFrom)
        assertSame(locations[second], locations[b]!!.expandedFrom)
    }

    @Test
    fun `inherit copies a location to a replacing node`() {
        val original = Text("a")
        locations.record(token(3, 4), original)
        val copy = Text("a")
        locations.inherit(from = original, to = copy)
        assertSame(locations[original], locations[copy])
    }

    @Test
    fun `every recorded location resolves when the input has no trailing newline`() {
        // Container blocks at the end of input end at the virtual newline, which is not part of the source.
        listOf("> quote", "- a\n- b", "| a |\n|---|\n| b |", "    code", "# heading").forEach { source ->
            val context = MutableContext(QuarkdownFlavor).apply { attachMockPipeline() }
            val nodes = context.parse(QuarkdownFlavor.lexerFactory.newBlockLexer(SourceInput.of(Source.File("t.qd", source))).tokenize())
            val tree = nodes + nodes.filterIsInstance<NestableNode>().flatMap { it.flattenedChildren() }
            val locations = tree.mapNotNull { context.locationOf(it) }
            assertTrue(locations.isNotEmpty(), source)
            locations.forEach { location ->
                assertTrue(location.endExclusive <= source.length, "$source: ${location.start}..${location.endExclusive}")
                location.resolve()
            }
        }
    }
}

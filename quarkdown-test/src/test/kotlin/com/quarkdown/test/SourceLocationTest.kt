package com.quarkdown.test

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.ast.NestableNode
import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.base.block.BlockQuote
import com.quarkdown.core.ast.base.block.Heading
import com.quarkdown.core.ast.base.inline.Emphasis
import com.quarkdown.core.ast.base.inline.Strong
import com.quarkdown.core.ast.base.inline.Text
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.locationOf
import com.quarkdown.core.lexer.TokenCoordinates
import com.quarkdown.core.pipeline.error.BasePipelineErrorHandler
import com.quarkdown.core.source.ResolvedSourceLocation
import com.quarkdown.core.util.node.flattenedChildren
import com.quarkdown.test.util.execute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests that the nodes of a compiled document know where they were written,
 * and which function calls led to them being parsed.
 */
class SourceLocationTest {
    /**
     * @return the nodes of type [T] of the document, in order of appearance
     */
    private inline fun <reified T : Node> Context.nodes(): List<T> =
        (attributes.root as NestableNode)
            .flattenedChildren()
            .filterIsInstance<T>()
            .toList()

    /**
     * @return the resolved location of [node], which is expected to have one
     */
    private fun Context.locate(node: Node): ResolvedSourceLocation = assertNotNull(locationOf(node), "No location for $node").resolve()

    private fun at(
        line: Int,
        column: Int,
    ) = TokenCoordinates(line, column)

    @Test
    fun `blocks and inline nodes`() {
        execute("# Title\n\nHello **world**\n\n- item\n  > quoted *text*\n") {
            assertEquals(at(0, 0), locate(nodes<Heading>().single()).start)

            val strong = nodes<Strong>().single()
            assertEquals(at(2, 6), locate(strong).start)
            assertEquals(at(2, 15), locate(strong).end)
            assertEquals("**world**", locate(strong).text)
            assertEquals(at(2, 8), locate(strong.children.single() as Text).start)

            val emphasis = locate(nodes<Emphasis>().single())
            assertEquals(at(5, 11), emphasis.start)
            assertEquals(at(5, 17), emphasis.end)

            assertEquals(at(5, 2), locate(nodes<BlockQuote>().single()).start)
        }
    }

    @Test
    fun `nodes written in the document are located in no file and are expanded from no call`() {
        execute("Hello **world**") {
            val strong = locate(nodes<Strong>().single())
            assertNull(strong.path)
            assertNull(strong.expandedFrom)
        }
    }

    @Test
    fun `block function call`() {
        execute("a\n\n.center {x}\n") {
            val call = locate(nodes<FunctionCallNode>().single())
            assertEquals(at(2, 0), call.start)
            assertEquals(".center {x}", call.text.trimEnd())
        }
    }

    @Test
    fun `inline function call`() {
        execute("a .sum {1} {2} b") {
            val call = locate(nodes<FunctionCallNode>().single())
            assertEquals(at(0, 2), call.start)
            assertEquals(".sum {1} {2}", call.text.trimEnd())
        }
    }

    @Test
    fun `nodes from an included file are located in that file`() {
        execute(".include {location/included.qd}") {
            val emphasis = locate(nodes<Emphasis>().single())
            assertTrue(emphasis.path!!.replace('\\', '/').endsWith("location/included.qd"), emphasis.path)
            assertEquals(at(2, 12), emphasis.start)
            assertEquals("*x*", emphasis.text)
        }
    }

    @Test
    fun `nodes from a file included as a subdocument are found from the including document`() {
        execute(".include {location/included.qd} sandbox:{subdocument}") {
            val emphasis = locate(nodes<Emphasis>().single())
            assertTrue(emphasis.path!!.replace('\\', '/').endsWith("location/included.qd"), emphasis.path)
            assertEquals(at(2, 12), emphasis.start)
        }
    }

    @Test
    fun `a document given as a file is located in that file`() {
        execute("a **b**\n", sourcePath = "/docs/main.qd") {
            val strong = locate(nodes<Strong>().single())
            assertEquals("/docs/main.qd", strong.path)
            assertEquals(at(0, 2), strong.start)
        }
    }

    @Test
    fun `line separators do not affect lines and columns`() {
        execute("x\r\n\r\na **b**\r\n", sourcePath = "/docs/main.qd") {
            assertEquals(at(2, 2), locate(nodes<Strong>().single()).start)
        }
    }

    // Values that go through expression evaluation (loop and function bodies, variables, inline arguments)
    // are concatenated with the output of the calls they contain before being parsed: their nodes are located
    // in that generated text, and are expanded from the exact chain of calls that produced it.

    @Test
    fun `nodes from a loop body are generated and expanded from the loop`() {
        execute(".foreach {1..2}\n    n:\n    Item **.n**\n") {
            val strongs = nodes<Strong>()
            assertEquals(2, strongs.size)
            strongs.map { locate(it) }.forEachIndexed { index, strong ->
                assertNull(strong.path)
                assertEquals("**${index + 1}**", strong.readableText)
                assertEquals(at(0, 0), strong.expandedFrom!!.start)
            }
        }
    }

    @Test
    fun `nodes from an inline argument with a comment do not include the comment`() {
        execute(".center {a <!-- c --> **b**}\n") {
            val strong = locate(nodes<Strong>().single())
            assertEquals("**b**", strong.readableText)
            assertEquals(at(0, 0), strong.expandedFrom!!.start)
        }
    }

    @Test
    fun `nodes from a function defined in another file are expanded from each call`() {
        execute(".include {location/defs.qd}\n\n.greet {x}\n\n.greet {y}\n") {
            val strongs = nodes<Strong>().map { locate(it) }
            assertEquals(2, strongs.size)
            assertEquals(listOf("**x**", "**y**"), strongs.map { it.readableText })
            strongs.forEach { strong ->
                assertNull(strong.expandedFrom!!.path)
                assertNull(strong.expandedFrom!!.expandedFrom)
            }
            assertEquals(listOf(at(2, 0), at(4, 0)), strongs.map { it.expandedFrom!!.start })
        }
    }

    @Test
    fun `nodes from nested function calls are expanded from the call that parsed them`() {
        // The output of the inner call is concatenated into the outer call's output, which is what gets parsed.
        execute(".include {location/nested.qd}\n\n.outer {x}\n") {
            val strong = locate(nodes<Strong>().single())
            assertEquals("**x**", strong.readableText)
            assertNull(strong.path)

            val outerCall = strong.expandedFrom!!
            assertNull(outerCall.path)
            assertEquals(at(2, 0), outerCall.start)
            assertNull(outerCall.expandedFrom)
        }
    }

    @Test
    fun `nodes from a static variable are located at its definition and expanded from its use`() {
        // A value made of static text alone is read in place: no call output is concatenated into it.
        execute(".var {x} {**b**}\n\n.x\n") {
            val strong = locate(nodes<Strong>().single())
            assertEquals(at(0, 10), strong.start)
            assertEquals("**b**", strong.readableText)
            assertEquals(at(2, 0), strong.expandedFrom!!.start)
        }
    }

    @Test
    fun `chained function call`() {
        execute("a\n\n.sum {1} {2}::subtract {1}\n") {
            val call = locate(nodes<FunctionCallNode>().single())
            assertEquals(at(2, 0), call.start)
            assertEquals(".sum {1} {2}::subtract {1}", call.text.trimEnd())
        }
    }

    @Test
    fun `nodes rewritten by an extension keep their location`() {
        var rewritten: AstRoot? = null
        execute(
            ".extend {heading}\n    .container\n        .super\n\n> # T\n",
            afterTreeRewriteHook = { rewritten = it },
        ) {
            val nodes = rewritten!!.flattenedChildren().toList()

            // The call that stands for the extended heading is located where the heading was written.
            val headingCall = nodes.filterIsInstance<FunctionCallNode>().single { it.name == "heading" }
            assertEquals(at(4, 2), locate(headingCall).start)

            // The blockquote was replaced by a copy that holds the rewritten heading.
            assertEquals(at(4, 0), locate(nodes.filterIsInstance<BlockQuote>().single()).start)
        }
    }

    @Test
    fun `nodes of a repeated static body are located in place`() {
        execute(".repeat {200}\n    **x**\n") {
            val strongs = nodes<Strong>()
            assertEquals(200, strongs.size)
            strongs.forEach { assertEquals(at(1, 4), locate(it).start) }
        }
    }

    @Test
    fun `table cells keep their location`() {
        execute("| a *b* |\n|---|\n| c |\n") {
            assertEquals(at(0, 4), locate(nodes<Emphasis>().single()).start)
        }
    }

    @Test
    fun `a failed function call keeps its location`() {
        execute("\n.nonexistentfunction {x}\n", errorHandler = BasePipelineErrorHandler()) {
            assertEquals(at(1, 0), locate(nodes<FunctionCallNode>().single()).start)
        }
    }
}

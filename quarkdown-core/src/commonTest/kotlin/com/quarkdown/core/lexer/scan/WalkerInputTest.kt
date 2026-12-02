package com.quarkdown.core.lexer.scan

import com.quarkdown.core.parser.walker.WalkerInputAdapter
import com.quarkdown.core.parser.walker.funcall.FunctionCallWalkerParser
import com.quarkdown.core.parser.walker.lambda.LambdaParser
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.dropIndent
import com.quarkdown.core.source.dropLinePrefixes
import com.quarkdown.core.source.slice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIsNot
import kotlin.test.assertNotNull

/**
 * Tests that function calls and lambdas walked from an input carry values read in place, at their source positions.
 */
class WalkerInputTest {
    @Test
    fun `arguments across quote lines keep their positions`() {
        // > .f {a} \
        // > {b}
        val quote = SourceInput.of("> .f {a} \\\n> {b}").dropLinePrefixes { 2 }
        val walked = assertNotNull(walkFunctionCallAt(quote, 2))

        val (a, b) = walked.result.value.arguments
        assertEquals("a", a.value.text)
        assertEquals(6, a.value.start)
        assertEquals("b", b.value.text)
        assertEquals(14, b.value.start)
        assertEquals(13 until 16, b.range)
        assertEquals(16, walked.end)
    }

    @Test
    fun `body argument in a list item keeps its position`() {
        val item = SourceInput.of("- .f\n      body\n      more").let { it.slice(2, it.end) }.dropIndent(minIndent = 2)
        val walked = assertNotNull(walkFunctionCallAt(item, 2))

        val body = assertNotNull(walked.result.value.bodyArgument)
        assertEquals("body\nmore", body.value.text)
        assertEquals(11, body.value.start)
    }

    @Test
    fun `whitespace-preserving argument keeps its whitespace`() {
        val walked = assertNotNull(walkFunctionCallAt(SourceInput.of(".f {\" x \"}"), 0))
        assertEquals(
            " x ",
            walked.result.value.arguments
                .single()
                .value.text,
        )
    }

    @Test
    fun `plain text walks still produce values`() {
        val call = FunctionCallWalkerParser(".f {a} {b}", allowsBody = true).parse().value
        assertEquals(listOf("a", "b"), call.arguments.map { it.value.text })
    }

    @Test
    fun `lambda body is read in place`() {
        val parsed = LambdaParser.parse(SourceInput.of("a b: body"))
        assertEquals(listOf("a", "b"), parsed.parameters.map { it.name })
        assertEquals("body", parsed.body.text)
        assertEquals(5, parsed.body.start)
    }

    @Test
    fun `lambda body in a narrowed input keeps its position`() {
        val input = SourceInput.of(">> x: hello").let { it.slice(3, it.end) }
        assertEquals(6, LambdaParser.parse(input).body.start)
    }

    @Test
    fun `walked text of an input with gaps is a view read in place`() {
        // "b\ncd\nef", read from a block quote past its markers.
        val quote = SourceInput.of("> ab\n> cd\n> ef").dropLinePrefixes { 2 }
        val adapter = WalkerInputAdapter(quote, 3)

        assertIsNot<String>(adapter.text)
        assertEquals("b\ncd\nef", adapter.text.toString())
        assertEquals('c', adapter.text[2])
        assertEquals("cd", adapter.text.subSequence(2, 4).toString())
        assertEquals(7, adapter.toPosition(2))
        assertEquals(14, adapter.toPosition(adapter.text.length))
        // The end of an extent that stops at a line terminator does not move past the next line's marker.
        assertEquals(5, adapter.toEndPosition(2))
    }
}

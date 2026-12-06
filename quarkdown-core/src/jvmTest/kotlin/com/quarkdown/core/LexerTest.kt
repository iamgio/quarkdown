package com.quarkdown.core

import com.quarkdown.core.flavor.MarkdownFlavor
import com.quarkdown.core.flavor.base.BaseMarkdownFlavor
import com.quarkdown.core.flavor.newBlockLexer
import com.quarkdown.core.flavor.newInlineLexer
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.lexer.Lexer
import com.quarkdown.core.lexer.scan.inline.quarkdown.TextSymbolReplacement
import com.quarkdown.core.lexer.tokens.BlockCodeToken
import com.quarkdown.core.lexer.tokens.BlockQuoteToken
import com.quarkdown.core.lexer.tokens.CodeSpanToken
import com.quarkdown.core.lexer.tokens.CommentToken
import com.quarkdown.core.lexer.tokens.DiamondAutolinkToken
import com.quarkdown.core.lexer.tokens.EmphasisToken
import com.quarkdown.core.lexer.tokens.EntityToken
import com.quarkdown.core.lexer.tokens.EscapeToken
import com.quarkdown.core.lexer.tokens.FencesCodeToken
import com.quarkdown.core.lexer.tokens.FootnoteDefinitionToken
import com.quarkdown.core.lexer.tokens.FunctionCallToken
import com.quarkdown.core.lexer.tokens.HeadingToken
import com.quarkdown.core.lexer.tokens.HorizontalRuleToken
import com.quarkdown.core.lexer.tokens.ImageToken
import com.quarkdown.core.lexer.tokens.InlineMathToken
import com.quarkdown.core.lexer.tokens.LineBreakToken
import com.quarkdown.core.lexer.tokens.LinkDefinitionToken
import com.quarkdown.core.lexer.tokens.LinkToken
import com.quarkdown.core.lexer.tokens.MultilineMathToken
import com.quarkdown.core.lexer.tokens.NewlineToken
import com.quarkdown.core.lexer.tokens.OnelineMathToken
import com.quarkdown.core.lexer.tokens.OrderedListToken
import com.quarkdown.core.lexer.tokens.PageBreakToken
import com.quarkdown.core.lexer.tokens.ParagraphToken
import com.quarkdown.core.lexer.tokens.PlainTextToken
import com.quarkdown.core.lexer.tokens.ReferenceImageToken
import com.quarkdown.core.lexer.tokens.ReferenceLinkToken
import com.quarkdown.core.lexer.tokens.SetextHeadingToken
import com.quarkdown.core.lexer.tokens.StrongEmphasisToken
import com.quarkdown.core.lexer.tokens.StrongToken
import com.quarkdown.core.lexer.tokens.TableToken
import com.quarkdown.core.lexer.tokens.TextSymbolToken
import com.quarkdown.core.lexer.tokens.UnorderedListToken
import com.quarkdown.core.lexer.tokens.UrlAutolinkToken
import com.quarkdown.core.parser.walker.funcall.FunctionCallWalkerParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertIsNot
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tokenization tests.
 * @see Lexer
 */
class LexerTest {
    private fun blockLexer(
        source: CharSequence,
        flavor: MarkdownFlavor = QuarkdownFlavor,
    ) = flavor.lexerFactory.newBlockLexer(source)

    private fun inlineLex(source: CharSequence) =
        QuarkdownFlavor.lexerFactory
            .newInlineLexer(source.trim())
            .tokenize()
            .filter { it !is NewlineToken }
            .iterator()

    /**
     * Expected values captured from the lexer before inputs existed, when it scanned `"$source\n"`:
     * the end-of-input newline is read and sliced exactly as that padding newline was.
     */
    @Test
    fun `lexemes are unchanged without trailing newline and for empty input`() {
        fun describe(source: String) =
            blockLexer(source).tokenize().joinToString(" ") {
                "${it::class.simpleName}[${it.data.text}@${it.data.position}]"
            }

        assertEquals("HeadingToken[# A\n@0..3]", describe("# A"))
        assertEquals("", describe(""))
        assertEquals("ParagraphToken[a@0..0] NewlineToken[\n@2..2]", describe("a\n"))
        assertEquals("BlockQuoteToken[> a\n> b\n@0..7]", describe("> a\n> b"))
    }

    @Test
    fun blocks() {
        val tokens =
            blockLexer(readSource("/lexing/blocks.md"))
                .tokenize()
                .filter { it !is NewlineToken }
                .iterator()

        assertIs<HeadingToken>(tokens.next())
        assertIs<ParagraphToken>(tokens.next())
        assertIs<HeadingToken>(tokens.next())
        assertIs<ParagraphToken>(tokens.next())
        assertIs<SetextHeadingToken>(tokens.next())
        assertIs<ParagraphToken>(tokens.next())
        assertIs<UnorderedListToken>(tokens.next())
        assertIs<UnorderedListToken>(tokens.next())
        assertIs<OrderedListToken>(tokens.next())
        assertIs<BlockQuoteToken>(tokens.next())
        assertIs<BlockQuoteToken>(tokens.next())
        assertIs<BlockQuoteToken>(tokens.next())
        assertIs<BlockQuoteToken>(tokens.next())
        assertIs<BlockCodeToken>(tokens.next())
        assertIs<FencesCodeToken>(tokens.next())
        assertIs<MultilineMathToken>(tokens.next())
        assertIs<OnelineMathToken>(tokens.next())
        assertIs<PageBreakToken>(tokens.next())
        assertIs<HorizontalRuleToken>(tokens.next())
        assertIs<LinkDefinitionToken>(tokens.next())
        assertIs<HorizontalRuleToken>(tokens.next())
        assertIs<FootnoteDefinitionToken>(tokens.next())
        assertIs<FootnoteDefinitionToken>(tokens.next())
        assertIs<TableToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<ParagraphToken>(tokens.next())
        assertIs<UnorderedListToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<ParagraphToken>(tokens.next())
        assertIs<ParagraphToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<ParagraphToken>(tokens.next())

        assertFalse(tokens.hasNext())
    }

    @Test
    fun emphasis() {
        val sources =
            readSource("/lexing/emphasis.md").split("${System.lineSeparator()}---${System.lineSeparator()}").iterator()

        repeat(2) {
            with(inlineLex(sources.next())) {
                assertIs<StrongToken>(next())
                assertFalse(hasNext())
            }
        }

        repeat(2) {
            with(inlineLex(sources.next())) {
                assertIs<EmphasisToken>(next())
                assertFalse(hasNext())
            }
        }

        with(inlineLex(sources.next())) {
            assertIs<PlainTextToken>(next())
            assertIs<StrongToken>(next())
            assertFalse(hasNext())
        }

        repeat(2) {
            with(inlineLex(sources.next())) {
                assertIs<PlainTextToken>(next())
                assertIs<StrongToken>(next())
                assertIs<PlainTextToken>(next())
                assertIs<StrongToken>(next())
                assertIs<PlainTextToken>(next())
                assertIs<EmphasisToken>(next())
                assertFalse(hasNext())
            }
        }

        with(inlineLex(sources.next())) {
            assertIs<PlainTextToken>(next())
            assertIs<StrongToken>(next())
            assertIs<PlainTextToken>(next())
            assertIs<StrongToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        with(inlineLex(sources.next())) {
            assertIs<PlainTextToken>(next())
            assertIs<StrongToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        with(inlineLex(sources.next())) {
            assertIs<StrongToken>(next())
            assertFalse(hasNext())
        }

        with(inlineLex(sources.next())) {
            assertIs<StrongEmphasisToken>(next())
            assertFalse(hasNext())
        }

        with(inlineLex(sources.next())) {
            assertIs<PlainTextToken>(next())
            assertIs<StrongEmphasisToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        with(inlineLex(sources.next())) {
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        with(inlineLex(sources.next())) {
            assertIs<EmphasisToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        with(inlineLex(sources.next())) {
            assertIs<PlainTextToken>(next())
            assertIs<StrongToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }
    }

    @Test
    fun comments() {
        val tokens = inlineLex(readSource("/lexing/comment.md"))
        assertIsNot<CommentToken>(tokens.next())
        assertIs<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIs<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIs<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIs<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIs<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
        assertIsNot<CommentToken>(tokens.next())
    }

    @Test
    fun escape() {
        val tokens = inlineLex(readSource("/lexing/escape.md"))
        assertIsNot<EscapeToken>(tokens.next()) // 'Text '
        assertIs<EscapeToken>(tokens.next()) // \#
        assertIsNot<EscapeToken>(tokens.next()) // ' text \m '
        assertIs<EscapeToken>(tokens.next()) // \!
        assertIsNot<EscapeToken>(tokens.next()) // ' '
        assertIs<EscapeToken>(tokens.next()) // \.
        assertIs<EscapeToken>(tokens.next()) // \,
        assertIsNot<EscapeToken>(tokens.next()) // ' text'
    }

    @Test
    fun entity() {
        val tokens = inlineLex(readSource("/lexing/entity.md"))
        assertIs<EntityToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<EntityToken>(tokens.next())
    }

    @Test
    fun inlineFunction() {
        val tokens = inlineLex(readSource("/lexing/inlinefunction.md"))
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<StrongToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())

        assertFalse(tokens.hasNext())
    }

    @Test
    fun inline() {
        val tokens = inlineLex(readSource("/lexing/inline.md"))

        assertIs<PlainTextToken>(tokens.next())
        assertIs<EscapeToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<CodeSpanToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<CodeSpanToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LinkToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<StrongToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<EmphasisToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<StrongEmphasisToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<DiamondAutolinkToken>(tokens.next())
        assertIs<UrlAutolinkToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<LinkToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LinkToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<ReferenceLinkToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<ReferenceLinkToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<ReferenceLinkToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<ImageToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<ReferenceImageToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<CommentToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<StrongToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<ReferenceLinkToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<InlineMathToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())

        assertFalse(tokens.hasNext())
    }

    @Test
    fun textReplacement() {
        val tokens = inlineLex(readSource("/lexing/textreplacement.md"))

        fun assertSymbolEquals(symbol: TextSymbolReplacement) =
            with(tokens.next()) {
                assertIs<TextSymbolToken>(this)
                assertEquals(symbol, this.symbol)
            }

        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.ELLIPSIS)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.COPYRIGHT)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.EM_DASH)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.EM_DASH)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_RIGHT_APOSTROPHE)
        assertIs<PlainTextToken>(tokens.next())
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.DOUBLE_RIGHT_ARROW)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.NOT_EQUAL)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.SINGLE_RIGHT_ARROW)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.LESS_EQUAL)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.GREATER_EQUAL)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.SINGLE_LEFT_ARROW)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.EN_DASH)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.ELLIPSIS)
        assertIs<LineBreakToken>(tokens.next()) // Soft line break
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_LEFT_APOSTROPHE)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_RIGHT_APOSTROPHE)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_RIGHT_APOSTROPHE)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_LEFT_APOSTROPHE)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_RIGHT_APOSTROPHE)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_LEFT_QUOTATION_MARK)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_RIGHT_QUOTATION_MARK)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TRADEMARK)
        assertIs<LineBreakToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_LEFT_QUOTATION_MARK)
        assertIs<PlainTextToken>(tokens.next())
        assertSymbolEquals(TextSymbolReplacement.TYPOGRAPHIC_RIGHT_QUOTATION_MARK)
        assertIs<PlainTextToken>(tokens.next())
    }

    @Test
    fun flavors() {
        // Quarkdown features are not detected when using BaseMarkdownFlavor
        val tokens = blockLexer(readSource("/lexing/blocks.md"), flavor = BaseMarkdownFlavor).tokenize()
        assertTrue(tokens.none { it is MultilineMathToken })
        assertTrue(tokens.none { it is OnelineMathToken })
        assertTrue(tokens.any { it is BlockQuoteToken })
    }

    @Test
    fun functionCall() {
        fun walk(source: CharSequence) = FunctionCallWalkerParser(source, allowsBody = true).parse()

        with(walk(".function")) {
            assertEquals("function", value.name)
            assertEquals(".function".length, endIndex)
        }

        with(walk(".function something")) {
            assertEquals("function", value.name)
            assertEquals(".function".length, endIndex)
        }

        with(walk(".function {x}")) {
            assertEquals("function", value.name)
            assertEquals(".function {x}".length, endIndex)
            with(value.arguments.single()) {
                assertEquals("x", value.text)
                assertNull(name)
            }
        }

        with(walk(".function {x} {y}")) {
            assertEquals("function", value.name)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
        }

        with(walk(".function {x {a} b} {y {hello {world}}} {}")) {
            assertEquals("function", value.name)
            assertEquals("x {a} b", value.arguments[0].value.text)
            assertEquals("y {hello {world}}", value.arguments[1].value.text)
            assertEquals("", value.arguments[2].value.text)
        }

        with(walk(".function firstname:{y} lastname:{z}")) {
            assertEquals("function", value.name)
            with(value.arguments[0]) {
                assertEquals("firstname", name)
                assertEquals("y", value.text)
            }
            with(value.arguments[1]) {
                assertEquals("lastname", name)
                assertEquals("z", value.text)
            }
        }

        with(walk(".function {x} firstname:{y} lastname:{z}")) {
            assertEquals("function", value.name)
            assertEquals("x", value.arguments[0].value.text)
            with(value.arguments[1]) {
                assertEquals("firstname", name)
                assertEquals("y", value.text)
            }
            with(value.arguments[2]) {
                assertEquals("lastname", name)
                assertEquals("z", value.text)
            }
        }

        with(
            walk(
                """
                .function {
                    x
                } name:{
                    y
                }
                """.trimIndent(),
            ),
        ) {
            assertEquals("function", value.name)
            assertEquals("x", value.arguments[0].value.text)
            with(value.arguments[1]) {
                assertEquals("name", name)
                assertEquals("y", value.text)
            }
        }

        with(
            walk(
                """
                .function {x} {y}
                  Body
                """.trimIndent(),
            ),
        ) {
            assertEquals("function", value.name)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
            assertEquals("Body", value.bodyArgument?.value?.text)
        }

        with(
            walk(
                """
                .function {x} {y}
                    Body body
                    body body
                    body
                      body
                """.trimIndent(),
            ),
        ) {
            assertEquals("function", value.name)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
            assertEquals("Body body\nbody body\nbody\n  body", value.bodyArgument?.value?.text)
        }

        with(
            walk(
                """
                .function {x} {y}
                    Body body
                    body
                    
                    body
                      body
                """.trimIndent(),
            ),
        ) {
            assertEquals("function", value.name)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
            assertEquals("Body body\nbody\n\nbody\n  body", value.bodyArgument?.value?.text)
        }

        with(
            walk(
                """
                .foreach {1..3}
                    Hi .sum {.1} {2} hello
                """.trimIndent(),
            ),
        ) {
            assertEquals("foreach", value.name)
            assertEquals("1..3", value.arguments[0].value.text)
            assertEquals("Hi .sum {.1} {2} hello", value.bodyArgument?.value?.text)
        }

        with(walk(".function\n\n\nx")) {
            assertEquals("function", value.name)
            assertEquals(0, value.arguments.size)
        }

        with(walk(".function\n\n  p\nx")) {
            assertEquals("function", value.name)
            assertEquals(0, value.arguments.size)
            assertEquals(
                "p",
                value.bodyArgument
                    ?.value
                    ?.text
                    ?.trim(),
            )
        }

        with(walk(".function\n\n  \np\nx")) {
            assertEquals("function", value.name)
            assertEquals(0, value.arguments.size)
            assertNull(value.bodyArgument)
        }

        with(walk(".function\n\nfunction")) {
            assertEquals("function", value.name)
            assertEquals(0, value.arguments.size)
            assertNull(value.bodyArgument)
        }

        with(walk(".function\n\nfunction {arg1} {arg2}")) {
            assertEquals("function", value.name)
            assertEquals(0, value.arguments.size)
            assertNull(value.bodyArgument)
        }

        with(walk(".foo::bar")) {
            assertEquals("foo", value.name)
            assertEquals(0, value.arguments.size)
            assertEquals("bar", value.next!!.name)
            assertEquals(0, value.next!!.arguments.size)
        }

        with(walk(".foo {a} {b}::bar {c}")) {
            assertEquals("foo", value.name)
            assertEquals(2, value.arguments.size)
            assertEquals("bar", value.next!!.name)
            assertEquals(1, value.next!!.arguments.size)
        }

        with(walk(".foo {a} {b}::bar {c}::baz {d}")) {
            assertEquals("foo", value.name)
            assertEquals(2, value.arguments.size)
            assertEquals("bar", value.next!!.name)
            assertEquals(1, value.next!!.arguments.size)
            assertEquals("baz", value.next!!.next!!.name)
            assertEquals(
                1,
                value.next!!
                    .next!!
                    .arguments.size,
            )
        }

        // Wrapped function calls.

        with(walk("{.function {x}}")) {
            assertEquals("function", value.name)
            assertEquals("{.function {x}}".length, endIndex)
            with(value.arguments.single()) {
                assertEquals("x", value.text)
                assertNull(name)
            }
        }

        with(walk("{.function {x} {y}}")) {
            assertEquals("function", value.name)
            assertEquals("{.function {x} {y}}".length, endIndex)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
        }

        with(walk("{.function {x} name:{y}}")) {
            assertEquals("function", value.name)
            assertEquals("x", value.arguments[0].value.text)
            with(value.arguments[1]) {
                assertEquals("name", name)
                assertEquals("y", value.text)
            }
        }

        with(walk("{.foo {a}::bar {b}}")) {
            assertEquals("foo", value.name)
            assertEquals(1, value.arguments.size)
            assertEquals("bar", value.next!!.name)
            assertEquals(1, value.next!!.arguments.size)
        }
    }

    @Test
    fun quotedFunctionCallArgument() {
        fun walk(source: CharSequence) = FunctionCallWalkerParser(source, allowsBody = true).parse()

        // Quotes adjacent to the braces are removed, and the whitespace inside is preserved.
        with(walk(""".function {" and "} {"x"} {""} name:{" .y {z} "}""")) {
            assertEquals(" and ", value.arguments[0].value.text)
            assertEquals("x", value.arguments[1].value.text)
            assertEquals("", value.arguments[2].value.text)
            with(value.arguments[3]) {
                assertEquals("name", name)
                assertEquals(" .y {z} ", value.text)
            }
        }

        // The argument range still covers the quotes and braces.
        with(walk(""".function {" a "}""")) {
            assertEquals(10 until 17, value.arguments.single().range)
        }

        // Quotes that are not adjacent to both braces are regular content.
        with(walk(""".function { " a " } {"a} {a"} {"} {a "b" c} {"a" b "c"x}""")) {
            assertEquals("\" a \"", value.arguments[0].value.text)
            assertEquals("\"a", value.arguments[1].value.text)
            assertEquals("a\"", value.arguments[2].value.text)
            assertEquals("\"", value.arguments[3].value.text)
            assertEquals("a \"b\" c", value.arguments[4].value.text)
            assertEquals("\"a\" b \"c\"x", value.arguments[5].value.text)
        }

        // Escaped quotes are regular content.
        with(walk(""".function {\"a\"}""")) {
            assertEquals(
                "\\\"a\\\"",
                value.arguments
                    .single()
                    .value.text,
            )
        }
    }

    /**
     * Verifies that backslash line continuation works in block function calls.
     */
    @Test
    fun lineContinuation() {
        fun walk(source: CharSequence) = FunctionCallWalkerParser(source, allowsBody = true).parse()

        // Basic continuation: two args across two lines.
        with(walk(".function {x} \\\n{y}")) {
            assertEquals("function", value.name)
            assertEquals(2, value.arguments.size)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
        }

        // Continuation with named arg on next line.
        with(walk(".function {x} \\\nname:{y}")) {
            assertEquals("function", value.name)
            assertEquals(2, value.arguments.size)
            assertEquals("x", value.arguments[0].value.text)
            with(value.arguments[1]) {
                assertEquals("name", name)
                assertEquals("y", value.text)
            }
        }

        // Continuation with leading whitespace on next line (consumed).
        with(walk(".function {x} \\\n    name:{y}")) {
            assertEquals("function", value.name)
            assertEquals(2, value.arguments.size)
            assertEquals("x", value.arguments[0].value.text)
            with(value.arguments[1]) {
                assertEquals("name", name)
                assertEquals("y", value.text)
            }
        }

        // Multiple continuations across three lines.
        with(walk(".function {x} \\\n{y} \\\n{z}")) {
            assertEquals("function", value.name)
            assertEquals(3, value.arguments.size)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
            assertEquals("z", value.arguments[2].value.text)
        }

        // Continuation followed by a body argument.
        with(
            walk(
                """
                .function {x} \
                {y}
                  Body
                """.trimIndent(),
            ),
        ) {
            assertEquals("function", value.name)
            assertEquals(2, value.arguments.size)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
            assertEquals("Body", value.bodyArgument?.value?.text)
        }

        // Continuation before chaining separator.
        with(walk(".foo {a} \\\n::bar {b}")) {
            assertEquals("foo", value.name)
            assertEquals(1, value.arguments.size)
            assertEquals("a", value.arguments[0].value.text)
            assertEquals("bar", value.next!!.name)
            assertEquals(1, value.next!!.arguments.size)
            assertEquals(
                "b",
                value.next!!
                    .arguments[0]
                    .value.text,
            )
        }

        // Line continuation also works for inline function calls (allowsBody=false).
        with(FunctionCallWalkerParser(".function {x} \\\n{y}", allowsBody = false).parse()) {
            assertEquals("function", value.name)
            assertEquals(2, value.arguments.size)
            assertEquals("x", value.arguments[0].value.text)
            assertEquals("y", value.arguments[1].value.text)
        }

        // Bare backslash at end of source (no newline) is not continuation.
        with(walk(".function {x} \\")) {
            assertEquals("function", value.name)
            assertEquals(1, value.arguments.size)
            assertEquals("x", value.arguments[0].value.text)
        }

        // Backslash inside argument content is literal, not continuation.
        with(walk(".function {a\\\nb}")) {
            assertEquals("function", value.name)
            assertEquals(1, value.arguments.size)
            assertEquals("a\\\nb", value.arguments[0].value.text)
        }
    }

    /**
     * Verifies that escaped function calls are not tokenized as [FunctionCallToken]s.
     */
    @Test
    fun escapedFunctionCall() {
        val tokens = inlineLex("\\.func {x}")
        assertIs<EscapeToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertFalse(tokens.hasNext())
    }

    /**
     * Verifies that adjacent inline function calls produce separate [FunctionCallToken]s.
     */
    @Test
    fun adjacentInlineFunctionCalls() {
        val tokens = inlineLex(".a {x} .b {y}")
        assertIs<FunctionCallToken>(tokens.next())
        assertIs<PlainTextToken>(tokens.next())
        assertIs<FunctionCallToken>(tokens.next())
        assertFalse(tokens.hasNext())
    }

    /**
     * Verifies that a function call at the end of source is tokenized correctly.
     */
    @Test
    fun functionCallAtEndOfSource() {
        val tokens = inlineLex(".func {x}")
        assertIs<FunctionCallToken>(tokens.next())
        assertFalse(tokens.hasNext())
    }

    /**
     * Verifies that deeply nested braces within function call arguments are handled correctly.
     */
    @Test
    fun deeplyNestedBraces() {
        fun walk(source: CharSequence) = FunctionCallWalkerParser(source, allowsBody = true).parse()

        with(walk(".func {a {b {c {d}}}}")) {
            assertEquals("func", value.name)
            assertEquals(
                "a {b {c {d}}}",
                value.arguments
                    .single()
                    .value.text,
            )
        }
    }

    /**
     * Verifies that wrapped function calls (e.g. `{.func {x}}`) are tokenized correctly.
     */
    @Test
    fun wrappedInlineFunctionCall() {
        // Standalone wrapped call.
        with(inlineLex("{.func {x}}")) {
            assertIs<FunctionCallToken>(next())
            assertFalse(hasNext())
        }

        // Wrapped call between text (loose).
        with(inlineLex("hello {.func {x}} world")) {
            assertIs<PlainTextToken>(next())
            assertIs<FunctionCallToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        // Wrapped call between text (tight).
        with(inlineLex("hello{.func {x}}world")) {
            assertIs<PlainTextToken>(next())
            assertIs<FunctionCallToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        // Multiple wrapped calls.
        with(inlineLex("{.a {x}} {.b {y}}")) {
            assertIs<FunctionCallToken>(next())
            assertIs<PlainTextToken>(next())
            assertIs<FunctionCallToken>(next())
            assertFalse(hasNext())
        }

        // Wrapped call with multiple arguments.
        with(inlineLex("{.func {x} {y}}")) {
            val token = next()
            assertIs<FunctionCallToken>(token)
            assertEquals("func", token.walkerResult.value.name)
            assertEquals(2, token.walkerResult.value.arguments.size)
            assertFalse(hasNext())
        }

        // Escaped wrapping brace: not treated as a wrapped call.
        with(inlineLex("\\{.func {x}}")) {
            assertIs<EscapeToken>(next())
            assertIs<FunctionCallToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        // Incomplete wrapped call: the opening brace is plain text,
        // and the function call falls back to the standard (non-wrapped) match.
        with(inlineLex("{.func {x}")) {
            assertIs<PlainTextToken>(next())
            assertIs<FunctionCallToken>(next())
            assertFalse(hasNext())
        }
    }

    /**
     * Verifies that a function call immediately after punctuation is recognized.
     */
    @Test
    fun functionCallAfterPunctuation() {
        with(inlineLex("(.func {x})")) {
            assertIs<PlainTextToken>(next())
            assertIs<FunctionCallToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }

        with(inlineLex("/.func {x}/")) {
            assertIs<PlainTextToken>(next())
            assertIs<FunctionCallToken>(next())
            assertIs<PlainTextToken>(next())
            assertFalse(hasNext())
        }
    }

    /**
     * Verifies that the walker result on [FunctionCallToken] is correctly typed as [WalkedFunctionCall][com.quarkdown.core.parser.walker.funcall.WalkedFunctionCall].
     */
    @Test
    fun typedWalkerResult() {
        val tokens =
            QuarkdownFlavor.lexerFactory
                .newInlineLexer(".func {x}")
                .tokenize()
                .filterIsInstance<FunctionCallToken>()
                .toList()

        assertEquals(1, tokens.size)
        with(tokens.single()) {
            assertEquals("func", walkerResult.value.name)
            assertEquals(
                "x",
                walkerResult.value.arguments
                    .single()
                    .value.text,
            )
        }
    }

    /**
     * Verifies that multiple consecutive block function calls are all tokenized correctly,
     * so the scan resumes where each walker stopped.
     */
    @Test
    fun multipleBlockFunctionCalls() {
        val source =
            """
            .first {a}

            .second {b}

            .third {c}
            """.trimIndent()

        val tokens =
            blockLexer(source)
                .tokenize()
                .filterIsInstance<FunctionCallToken>()
                .toList()

        assertEquals(3, tokens.size)
        assertEquals("first", tokens[0].walkerResult.value.name)
        assertEquals("second", tokens[1].walkerResult.value.name)
        assertEquals("third", tokens[2].walkerResult.value.name)
    }
}

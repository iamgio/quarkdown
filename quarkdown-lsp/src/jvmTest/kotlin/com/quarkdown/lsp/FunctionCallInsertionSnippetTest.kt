package com.quarkdown.lsp

import com.quarkdown.lsp.completion.function.CallInsertionContext
import com.quarkdown.lsp.completion.function.FunctionCallInsertionSnippet
import com.quarkdown.quarkdoc.reader.DocsFunction
import com.quarkdown.quarkdoc.reader.DocsParameter
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests for [FunctionCallInsertionSnippet].
 */
class FunctionCallInsertionSnippetTest {
    private fun param(
        name: String,
        optional: Boolean = false,
        named: Boolean = false,
        body: Boolean = false,
        allowedValues: List<String>? = null,
    ) = DocsParameter(name, "", optional, named, body, allowedValues)

    private fun fn(
        name: String,
        vararg params: DocsParameter,
    ) = DocsFunction(name, params.toList(), isLikelyChained = false)

    @Test
    fun `zero-arg and all-optional functions emit bare name without trailing space`() {
        assertEquals("br", FunctionCallInsertionSnippet.forFunction(fn("br")))
        assertEquals(
            "doctype",
            FunctionCallInsertionSnippet.forFunction(
                fn("doctype", param("type", optional = true, allowedValues = listOf("plain", "paged"))),
            ),
        )
    }

    @Test
    fun `hasFollowingContent emits bare name only`() {
        val column = fn("column", param("gap", optional = true, named = true), param("body", body = true))
        assertEquals(
            "column",
            FunctionCallInsertionSnippet.forFunction(column, CallInsertionContext(hasFollowingContent = true)),
        )
    }

    @Test
    fun `hasFollowingBody omits body snippet while keeping inline parameters`() {
        val align = fn("align", param("alignment", allowedValues = listOf("start", "center", "end")), param("body", body = true))
        assertEquals(
            $$"align {${1|start,center,end|}}",
            FunctionCallInsertionSnippet.forFunction(align, CallInsertionContext(hasFollowingBody = true)),
        )

        val column = fn("column", param("alignment", optional = true, named = true), param("body", body = true))
        assertEquals(
            "column",
            FunctionCallInsertionSnippet.forFunction(column, CallInsertionContext(hasFollowingBody = true)),
        )

        val link = fn("link", param("content", body = true), param("url"), param("title", optional = true, named = true))
        assertEquals(
            $$"link {${1:url}}",
            FunctionCallInsertionSnippet.forFunction(link, CallInsertionContext(hasFollowingBody = true)),
        )

        // Inline calls still emit the body parameter inline.
        assertEquals(
            $$"align {${1|start,center,end|}} {${2:body}}",
            FunctionCallInsertionSnippet.forFunction(align, CallInsertionContext(inline = true, hasFollowingBody = true)),
        )
    }

    @Test
    fun `inline required params have no trailing space and chained skips first param`() {
        val csv = fn("csv", param("path"), param("caption", optional = true, named = true))
        assertEquals($$"csv {${1:path}}", FunctionCallInsertionSnippet.forFunction(csv))
        assertEquals("csv", FunctionCallInsertionSnippet.forFunction(csv, CallInsertionContext(chained = true)))

        val variable = fn("var", param("name"), param("value"))
        assertEquals($$"var {${1:name}} {${2:value}}", FunctionCallInsertionSnippet.forFunction(variable))
    }

    @Test
    fun `enum params use LSP choice syntax without trailing space`() {
        val align = fn("align", param("alignment", allowedValues = listOf("start", "center", "end")), param("body", body = true))
        assertEquals($$"align {${1|start,center,end|}}\n    ${2:body}", FunctionCallInsertionSnippet.forFunction(align))
        assertEquals(
            $$"align {${1|start,center,end|}} {${2:body}}",
            FunctionCallInsertionSnippet.forFunction(align, CallInsertionContext(inline = true)),
        )
    }

    @Test
    fun `body-only with optional params puts optional tabstop with no preceding space in block and named body in inline`() {
        val column = fn("column", param("alignment", optional = true, named = true), param("body", body = true))
        assertEquals($$"column${1:}\n    ${2:body}", FunctionCallInsertionSnippet.forFunction(column))
        assertEquals(
            $$"column body:{${1:body}}",
            FunctionCallInsertionSnippet.forFunction(column, CallInsertionContext(inline = true)),
        )
    }

    @Test
    fun `non-last body params emit inline params before body in block and declaration order in inline`() {
        val heading = fn("heading", param("content", body = true), param("depth", named = true), param("ref", optional = true))
        assertEquals(
            $$"heading depth:{${1:depth}}${2:}\n    ${3:content}",
            FunctionCallInsertionSnippet.forFunction(heading),
        )
        assertEquals(
            $$"heading {${1:content}} depth:{${2:depth}}",
            FunctionCallInsertionSnippet.forFunction(heading, CallInsertionContext(inline = true)),
        )

        val link = fn("link", param("content", body = true), param("url"), param("title", optional = true, named = true))
        assertEquals($$"link {${1:url}}${2:}\n    ${3:content}", FunctionCallInsertionSnippet.forFunction(link))
        assertEquals(
            $$"link {${1:content}} {${2:url}}",
            FunctionCallInsertionSnippet.forFunction(link, CallInsertionContext(inline = true)),
        )

        val text = fn("text", param("text", body = true), param("color", optional = true, named = true))
        assertEquals($$"text${1:}\n    ${2:text}", FunctionCallInsertionSnippet.forFunction(text))
        assertEquals(
            $$"text {${1:text}}",
            FunctionCallInsertionSnippet.forFunction(text, CallInsertionContext(inline = true)),
        )
    }

    @Test
    fun `required param after skipped optional or named param becomes named`() {
        val pick = fn("pick", param("prefix", optional = true), param("value"))
        assertEquals($$"pick value:{${1:value}}", FunctionCallInsertionSnippet.forFunction(pick))

        val mixed = fn("mixed", param("a", named = true), param("b"))
        assertEquals($$"mixed a:{${1:a}} b:{${2:b}}", FunctionCallInsertionSnippet.forFunction(mixed))
    }

    @Test
    fun `forParameter emits choices without trailing space and named inline for body`() {
        val alignment = param("alignment", optional = true, named = true, allowedValues = listOf("start", "center", "end"))
        assertEquals(
            $$"alignment:{${1|start,center,end|}}",
            FunctionCallInsertionSnippet.forParameter(alignment, alwaysNamed = true),
        )

        val gap = param("gap", optional = true, named = true)
        assertEquals($$"gap:{${1:}}", FunctionCallInsertionSnippet.forParameter(gap, alwaysNamed = true))

        val body = param("body", body = true)
        assertEquals($$"body:{${1:}}", FunctionCallInsertionSnippet.forParameter(body, alwaysNamed = true))
    }

    @Test
    fun `snippet escaping handles special characters in choices and placeholders`() {
        val trickyChoice = param("x", allowedValues = listOf("a,b", "c|d", """e\f"""))
        assertEquals(
            $$"""x:{${1|a\,b,c\|d,e\\f|}}""",
            FunctionCallInsertionSnippet.forParameter(trickyChoice, alwaysNamed = true),
        )

        val trickyName = param($$"""a$b}c\d""")
        assertEquals(
            $$"""{${1:a\$b\}c\\d}}""",
            FunctionCallInsertionSnippet.forParameter(trickyName, alwaysNamed = false, insertionPlaceholder = trickyName.name),
        )
    }
}

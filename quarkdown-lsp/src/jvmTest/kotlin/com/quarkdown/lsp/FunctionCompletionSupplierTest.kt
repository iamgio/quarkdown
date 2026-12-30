package com.quarkdown.lsp

import com.quarkdown.core.filesystem.toFsEntry
import com.quarkdown.lsp.cache.DocumentedFunction
import com.quarkdown.lsp.catalogue.DocsFunctionCatalogue
import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.completion.CompletionSuppliersFactory
import com.quarkdown.lsp.documentation.DirectoryDocsIndexSource
import com.quarkdown.lsp.model.Completion
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.subservices.CompletionSubservice
import com.quarkdown.quarkdoc.reader.DocsFunction
import com.quarkdown.quarkdoc.reader.DocsParameter
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val ALIGN_FUNCTION = "align"
private const val CLIP_FUNCTION = "clip"
private const val COLUMN_FUNCTION = "column"
private const val CSV_FUNCTION = "csv"

private const val LAYOUT_MODULE = "Layout"
private const val DATA_MODULE = "Data"

private const val ALIGNMENT_PARAMETER = "alignment"
private const val CROSS_PARAMETER = "cross"
private const val GAP_PARAMETER = "gap"
private const val BODY_PARAMETER = "body"
private const val CAPTION_PARAMETER = "caption"

/**
 * Tests for the completion of function calls.
 */
class FunctionCompletionSupplierTest {
    private val docs = DirectoryDocsIndexSource(File("src/jvmTest/resources/docs").toFsEntry())
    private val suppliers = CompletionSuppliersFactory.functions(DocsFunctionCatalogue(docs))

    private fun getCompletions(
        text: String,
        position: CursorPosition,
    ): List<Completion> {
        val document = TextDocument(text = text)
        return CompletionSubservice(suppliers).process(position, document)
    }

    @Test
    fun `no completions at empty position`() {
        val text = ""
        val completions = getCompletions(text, CursorPosition(0, 0))
        assertTrue(completions.isEmpty())
    }

    @Test
    fun `no completions outside function call`() {
        val text = "hello world"
        val completions = getCompletions(text, CursorPosition(0, text.length))
        assertTrue(completions.isEmpty())
    }

    @Test
    fun `no completions at out-of-bounds position`() {
        val text = "hello .$ALIGN_FUNCTION"
        val completions = getCompletions(text, CursorPosition(5, 0))
        assertTrue(completions.isEmpty())
    }

    @Test
    fun `no completions in invalid function call position`() {
        val text = "hello."
        val position = CursorPosition(0, text.length)
        val completions = getCompletions(text, position)
        assertTrue(completions.isEmpty())
    }

    @Test
    fun `completions at beginning of function call`() {
        val text = "hello ."
        val completions = getCompletions(text, CursorPosition(0, text.length))
        assertEquals(4, completions.size)

        // Verifies the expected function names are present.
        val labels = completions.map { it.label }.toSet()
        assertContains(labels, ALIGN_FUNCTION)
        assertContains(labels, CLIP_FUNCTION)
        assertContains(labels, COLUMN_FUNCTION)
        assertContains(labels, CSV_FUNCTION)

        // Verifies module names are correct.
        completions
            .filter { it.label == ALIGN_FUNCTION || it.label == CLIP_FUNCTION }
            .forEach { assertEquals(LAYOUT_MODULE, it.detail) }

        completions
            .filter { it.label == CSV_FUNCTION }
            .forEach { assertEquals(DATA_MODULE, it.detail) }

        // Verifies the insertion snippet is correct (inline context because "hello " precedes ".").

        // Only mandatory parameters.
        val alignCompletion = completions.first { it.label == ALIGN_FUNCTION }
        assertEquals(
            $$"align {${1|start,center,end|}} {${2:body}}",
            alignCompletion.insertionSnippet,
        )

        // One optional parameter.
        val csvCompletion = completions.first { it.label == CSV_FUNCTION }
        assertEquals(
            $$"csv {${1:path}}",
            csvCompletion.insertionSnippet,
        )

        // Only optional parameters + body.
        val columnCompletion = completions.first { it.label == COLUMN_FUNCTION }
        assertEquals(
            $$"column body:{${1:body}}",
            columnCompletion.insertionSnippet,
        )
    }

    @Test
    fun `block context snippets at start of line`() {
        val completions = getCompletions(".", CursorPosition(0, 1))

        assertEquals(
            $$"align {${1|start,center,end|}}\n    ${2:body}",
            completions.first { it.label == ALIGN_FUNCTION }.insertionSnippet,
        )
        assertEquals(
            $$"csv {${1:path}}",
            completions.first { it.label == CSV_FUNCTION }.insertionSnippet,
        )
        assertEquals(
            $$"column${1:}\n    ${2:body}",
            completions.first { it.label == COLUMN_FUNCTION }.insertionSnippet,
        )
    }

    @Test
    fun `block context omits body snippet when followed by more-indented line`() {
        val withNonEmptyBody = getCompletions(".\n    hello\n    world", CursorPosition(0, 1))
        assertEquals(
            $$"align {${1|start,center,end|}}",
            withNonEmptyBody.first { it.label == ALIGN_FUNCTION }.insertionSnippet,
        )
        assertEquals(
            COLUMN_FUNCTION,
            withNonEmptyBody.first { it.label == COLUMN_FUNCTION }.insertionSnippet,
        )
        assertEquals(
            $$"csv {${1:path}}",
            withNonEmptyBody.first { it.label == CSV_FUNCTION }.insertionSnippet,
        )

        val withBlankIndentedLine = getCompletions(".\n    ", CursorPosition(0, 1))
        assertEquals(
            $$"align {${1|start,center,end|}}",
            withBlankIndentedLine.first { it.label == ALIGN_FUNCTION }.insertionSnippet,
        )
        assertEquals(
            COLUMN_FUNCTION,
            withBlankIndentedLine.first { it.label == COLUMN_FUNCTION }.insertionSnippet,
        )

        val withBlankLineBeforeBody = getCompletions(".\n\n    hello", CursorPosition(0, 1))
        assertEquals(
            $$"align {${1|start,center,end|}}",
            withBlankLineBeforeBody.first { it.label == ALIGN_FUNCTION }.insertionSnippet,
        )

        val withTwoSpaceBody = getCompletions(".\n  hello", CursorPosition(0, 1))
        assertEquals(
            $$"align {${1|start,center,end|}}",
            withTwoSpaceBody.first { it.label == ALIGN_FUNCTION }.insertionSnippet,
        )

        val indentedCallWithDeeperBody = getCompletions("    .\n        hello", CursorPosition(0, 5))
        assertEquals(
            $$"align {${1|start,center,end|}}",
            indentedCallWithDeeperBody.first { it.label == ALIGN_FUNCTION }.insertionSnippet,
        )
        assertEquals(
            COLUMN_FUNCTION,
            indentedCallWithDeeperBody.first { it.label == COLUMN_FUNCTION }.insertionSnippet,
        )

        val indentedCallWithBlankDeeperLine = getCompletions("    .\n        ", CursorPosition(0, 5))
        assertEquals(
            $$"align {${1|start,center,end|}}",
            indentedCallWithBlankDeeperLine.first { it.label == ALIGN_FUNCTION }.insertionSnippet,
        )

        val chainedPrefix = ".$CSV_FUNCTION {x}::ali"
        val chainedWithBody = getCompletions("$chainedPrefix\n    hello", CursorPosition(0, chainedPrefix.length))
        assertEquals(ALIGN_FUNCTION, chainedWithBody.single().insertionSnippet)
    }

    @Test
    fun `block context keeps body snippet when no more-indented line follows`() {
        val cases =
            listOf(
                "." to CursorPosition(0, 1),
                ".\nhello" to CursorPosition(0, 1),
                ".\n hello" to CursorPosition(0, 1),
                ".\n" to CursorPosition(0, 1),
                ".\n\nhello" to CursorPosition(0, 1),
                "    .\n    hello" to CursorPosition(0, 5),
                "    .\n     hello" to CursorPosition(0, 5),
                "    .\n    " to CursorPosition(0, 5),
                "    .\n  hello" to CursorPosition(0, 5),
            )

        for ((text, position) in cases) {
            val completions = getCompletions(text, position)
            assertEquals(
                $$"align {${1|start,center,end|}}\n    ${2:body}",
                completions.first { it.label == ALIGN_FUNCTION }.insertionSnippet,
                "Expected full body snippet for align in: ${text.replace("\n", "\\n")}",
            )
            assertEquals(
                $$"column${1:}\n    ${2:body}",
                completions.first { it.label == COLUMN_FUNCTION }.insertionSnippet,
                "Expected full body snippet for column in: ${text.replace("\n", "\\n")}",
            )
        }
    }

    @Test
    fun `renaming existing call with following arguments, brace, chain, or body inserts bare name`() {
        val withNamedArg = getCompletions(".col alignment:{center}", CursorPosition(0, 4))
        assertEquals(COLUMN_FUNCTION, withNamedArg.single().insertionSnippet)

        val withBrace = getCompletions(".al{center}", CursorPosition(0, 3))
        assertEquals(ALIGN_FUNCTION, withBrace.single().insertionSnippet)

        val withChain = getCompletions(".cs::align", CursorPosition(0, 3))
        assertEquals(CSV_FUNCTION, withChain.single().insertionSnippet)

        val withBody = getCompletions(".col\n    Hello", CursorPosition(0, 4))
        assertEquals(COLUMN_FUNCTION, withBody.single().insertionSnippet)

        val midWordRename = getCompletions(".align {center}", CursorPosition(0, 3))
        assertEquals(ALIGN_FUNCTION, midWordRename.single().insertionSnippet)

        val proseAfterCursor = getCompletions("hello .ali world", CursorPosition(0, 10))
        assertEquals(
            $$"align {${1|start,center,end|}} {${2:body}}",
            proseAfterCursor.single().insertionSnippet,
        )
    }

    @Test
    fun `chained call inherits inline context from chain root line`() {
        val blockText = ".$CSV_FUNCTION {x}::ali"
        val blockChain = getCompletions(blockText, CursorPosition(0, blockText.length))
        assertEquals($$"align\n    ${1:body}", blockChain.single().insertionSnippet)

        val inlineText = "hello .$CSV_FUNCTION {x}::ali"
        val inlineChain = getCompletions(inlineText, CursorPosition(0, inlineText.length))
        assertEquals($$"align {${1:body}}", inlineChain.single().insertionSnippet)

        val editingChainWithArgs = getCompletions(".$CSV_FUNCTION {x}::col gap:{1px}", CursorPosition(0, 13))
        assertEquals(COLUMN_FUNCTION, editingChainWithArgs.single().insertionSnippet)

        val wrappedChainAtColZero = "{.$CSV_FUNCTION {x}::ali}"
        val wrappedChain = getCompletions(wrappedChainAtColZero, CursorPosition(0, wrappedChainAtColZero.length - 1))
        assertEquals($$"align {${1:body}}", wrappedChain.single().insertionSnippet)
    }

    @Test
    fun `name completions for partial function name`() {
        val text = "hello .ali"
        val completions = getCompletions(text, CursorPosition(0, text.length))

        assertEquals(1, completions.size)
        assertEquals(ALIGN_FUNCTION, completions.first().label)
        assertEquals($$"align {${1|start,center,end|}} {${2:body}}", completions.first().insertionSnippet)
        assertEquals(LAYOUT_MODULE, completions.first().detail)
    }

    @Test
    fun `name completion in chain for empty name`() {
        val text = "hello .$ALIGN_FUNCTION::"
        val completions = getCompletions(text, CursorPosition(0, text.length))
        assertEquals(4, completions.size)
    }

    @Test
    fun `name completion in chain with args`() {
        val text = "hello .$ALIGN_FUNCTION {arg}::"
        val completions = getCompletions(text, CursorPosition(0, text.length))
        assertEquals(4, completions.size)
    }

    @Test
    fun `name completion in chain for partial function name`() {
        val text = "hello .$ALIGN_FUNCTION::c"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(3, completions.size)
        assertContains(completions, CSV_FUNCTION)
        assertContains(completions, COLUMN_FUNCTION)
        assertContains(completions, CLIP_FUNCTION)
    }

    @Test
    fun `name completion in chain with other content`() {
        val suffix = " abc"
        val text = "hello .$ALIGN_FUNCTION::$suffix"
        val completions = getCompletions(text, CursorPosition(0, text.length - suffix.length))
        assertEquals(4, completions.size)
    }

    @Test
    fun `name completion in chain should skip first parameter`() {
        val text = "hello .$ALIGN_FUNCTION::cs"
        val completions = getCompletions(text, CursorPosition(0, text.length))

        assertEquals(1, completions.size)

        val completion = completions.single()
        assertEquals(CSV_FUNCTION, completion.label)
        // The call is chained, so the first parameter (which should be the path) is skipped.
        assertEquals(CSV_FUNCTION, completion.insertionSnippet)
    }

    @Test
    fun `parameter completions at beginning of parameter list`() {
        val text = "hello .$ALIGN_FUNCTION "
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(2, completions.size)
        assertContains(completions, ALIGNMENT_PARAMETER)
        assertContains(completions, BODY_PARAMETER)
    }

    @Test
    fun `parameter completions in the middle of parameter list`() {
        val suffix = " x:{arg}"
        val text = "hello .$ALIGN_FUNCTION $suffix"
        val completions = getCompletions(text, CursorPosition(0, text.length - suffix.length)).map { it.label }

        assertEquals(2, completions.size)
        assertContains(completions, ALIGNMENT_PARAMETER)
        assertContains(completions, BODY_PARAMETER)
    }

    @Test
    fun `parameter completions with partial parameter name`() {
        val text = "hello .$ALIGN_FUNCTION align"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertFalse(BODY_PARAMETER in completions)
        assertEquals(ALIGNMENT_PARAMETER, completions.single())
    }

    @Test
    fun `parameter completions after line break`() {
        val text = "abc\n\n.$ALIGN_FUNCTION "
        val position = CursorPosition(text.lines().lastIndex, text.lines().last().length)
        val completions = getCompletions(text, position).map { it.label }

        assertContains(completions, ALIGNMENT_PARAMETER)
    }

    @Test
    fun `parameter completions on blank line continuation`() {
        val text = ".$ALIGN_FUNCTION \\\n"
        val position = CursorPosition(1, 0)
        val completions = getCompletions(text, position).map { it.label }

        assertContains(completions, ALIGNMENT_PARAMETER)
        assertContains(completions, BODY_PARAMETER)
    }

    @Test
    fun `parameter completions on line continuation with some parameters specified`() {
        val text = ".$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{center} \\\n"
        val position = CursorPosition(1, 0)
        val completions = getCompletions(text, position).map { it.label }

        assertFalse(ALIGNMENT_PARAMETER in completions)
        assertEquals(BODY_PARAMETER, completions.single())
    }

    @Test
    fun `parameter completions on non-blank continuation line`() {
        val text = ".$COLUMN_FUNCTION $ALIGNMENT_PARAMETER:{center} \\\n        $GAP_PARAMETER:{1px} "
        val position = CursorPosition(1, text.lines()[1].length)
        val completions = getCompletions(text, position).map { it.label }

        assertContains(completions, CROSS_PARAMETER)
        assertContains(completions, BODY_PARAMETER)
        assertFalse(ALIGNMENT_PARAMETER in completions)
        assertFalse(GAP_PARAMETER in completions)
    }

    @Test
    fun `parameter completions on blank line among non-blank continuations`() {
        // .column alignment:{center} \
        //        <cursor here> \
        //        gap:{1px}
        val text = ".$COLUMN_FUNCTION $ALIGNMENT_PARAMETER:{center} \\\n \\\n        $GAP_PARAMETER:{1px}"
        val position = CursorPosition(1, 1)
        val completions = getCompletions(text, position).map { it.label }

        assertContains(completions, CROSS_PARAMETER)
        assertContains(completions, BODY_PARAMETER)
    }

    @Test
    fun `parameter completions before and after line break`() {
        val text = "abc\n\n.$ALIGN_FUNCTION \n\ndef"
        val position = CursorPosition(2, text.lines()[2].length)
        val completions = getCompletions(text, position).map { it.label }

        assertContains(completions, ALIGNMENT_PARAMETER)
    }

    @Test
    fun `parameter completions with some parameters already specified`() {
        val text = "hello .$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{center} "
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertFalse(ALIGNMENT_PARAMETER in completions)
        assertEquals(BODY_PARAMETER, completions.single())
    }

    @Test
    fun `no parameter completions when all parameters are specified`() {
        val text = "hello .$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{center} $BODY_PARAMETER:{content} "
        val completions = getCompletions(text, CursorPosition(0, text.length))
        assertTrue(completions.isEmpty())
    }

    @Test
    fun `no parameter completions on next line of prose after function call`() {
        assertTrue(getCompletions(".$ALIGN_FUNCTION\n", CursorPosition(1, 0)).isEmpty())
        assertTrue(getCompletions(".$ALIGN_FUNCTION\na", CursorPosition(1, 1)).isEmpty())
        assertTrue(getCompletions(".$ALIGN_FUNCTION\n\na", CursorPosition(2, 1)).isEmpty())
        assertTrue(getCompletions(".$ALIGN_FUNCTION {center}\nb", CursorPosition(1, 1)).isEmpty())
        assertTrue(getCompletions(".$ALIGN_FUNCTION\n    Hello\na", CursorPosition(2, 1)).isEmpty())
        assertTrue(getCompletions(".$ALIGN_FUNCTION\n    Hello\n\na", CursorPosition(3, 1)).isEmpty())
    }

    @Test
    fun `parameter completions exclude already provided positional arguments`() {
        assertEquals(
            listOf(BODY_PARAMETER),
            getCompletions(".$ALIGN_FUNCTION {center} ", CursorPosition(0, 16)).map { it.label },
        )
        assertEquals(
            listOf(CAPTION_PARAMETER),
            getCompletions(".$CSV_FUNCTION {data.csv} ", CursorPosition(0, 16)).map { it.label },
        )
        assertEquals(
            listOf(GAP_PARAMETER, BODY_PARAMETER),
            getCompletions(".$CSV_FUNCTION {x}::$COLUMN_FUNCTION {stretch} ", CursorPosition(0, 27)).map { it.label },
        )
    }

    @Test
    fun `parameter completions exclude body parameter when body argument is already present`() {
        val columnText = ".$COLUMN_FUNCTION \n    Hello"
        assertEquals(
            listOf(ALIGNMENT_PARAMETER, CROSS_PARAMETER, GAP_PARAMETER),
            getCompletions(columnText, CursorPosition(0, 8)).map { it.label },
        )

        val alignText = ".$ALIGN_FUNCTION \n    Hello"
        assertEquals(
            listOf(ALIGNMENT_PARAMETER),
            getCompletions(alignText, CursorPosition(0, 7)).map { it.label },
        )
    }

    @Test
    fun `parameter completion snippets use choices and inline body syntax without trailing space`() {
        val alignmentCompletion = getCompletions(".$COLUMN_FUNCTION al", CursorPosition(0, 10)).single()
        assertEquals(ALIGNMENT_PARAMETER, alignmentCompletion.label)
        assertEquals(
            $$"alignment:{${1|start,center,end,spacebetween,spacearound,spaceevenly|}}",
            alignmentCompletion.insertionSnippet,
        )

        val bodyText = ".$COLUMN_FUNCTION $ALIGNMENT_PARAMETER:{center} b"
        val bodyCompletion = getCompletions(bodyText, CursorPosition(0, bodyText.length)).single()
        assertEquals(BODY_PARAMETER, bodyCompletion.label)
        assertEquals($$"body:{${1:}}", bodyCompletion.insertionSnippet)
    }

    @Test
    fun `positional parameter value lookup skips reserved body parameter when body argument is present`() {
        val linkLike =
            DocumentedFunction(
                data =
                    DocsFunction(
                        name = "link",
                        parameters =
                            listOf(
                                DocsParameter(
                                    name = "content",
                                    description = "",
                                    isOptional = false,
                                    isLikelyNamed = false,
                                    isLikelyBody = true,
                                    allowedValues = null,
                                ),
                                DocsParameter(
                                    name = "target",
                                    description = "",
                                    isOptional = false,
                                    isLikelyNamed = false,
                                    isLikelyBody = false,
                                    allowedValues = listOf("self", "blank"),
                                ),
                            ),
                        isLikelyChained = false,
                    ),
                moduleName = "Primitives",
                documentationMarkdown = null,
            )
        val catalogue =
            object : FunctionCatalogue {
                override fun functionsAt(
                    document: TextDocument,
                    offset: Int,
                ): Sequence<DocumentedFunction> = sequenceOf(linkLike)
            }
        val service = CompletionSubservice(CompletionSuppliersFactory.functions(catalogue))
        val text = ".link {bl}\n    Quarkdown"
        val completions = service.process(CursorPosition(0, 9), TextDocument(text)).map { it.label }
        assertEquals(listOf("blank"), completions)
    }

    @Test
    fun `parameter completions in nested function call`() {
        val text = "hello .func {.$ALIGN_FUNCTION al}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertEquals(ALIGNMENT_PARAMETER, completions.single())
    }

    @Test
    fun `parameter completions with nested function call`() {
        val text = "hello .$CSV_FUNCTION {.func {arg}} capt"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(CAPTION_PARAMETER, completions.single())
    }

    @Test
    fun `parameter completions should not happen in empty values`() {
        val text = "hello .$CSV_FUNCTION {}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertTrue(completions.isEmpty())
    }

    @Test
    fun `parameter completions should not happen in partial values`() {
        val text = "hello .$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{$BODY_PARAMETER}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertTrue(completions.isEmpty())
    }

    @Test
    fun `parameter value by name, empty argument`() {
        val text = "hello .$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertEquals(3, completions.size)
        assertContains(completions, "start")
        assertContains(completions, "center")
        assertContains(completions, "end")
    }

    @Test
    fun `parameter value by name, partial argument`() {
        val text = "hello .$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{cen}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertEquals(completions.single(), "center")
    }

    @Test
    fun `parameter value by position, partial argument`() {
        val text = "hello .$ALIGN_FUNCTION {cen}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertEquals(completions.single(), "center")
    }

    @Test
    fun `parameter value by position should not be preceded by named arguments`() {
        val text = "hello .$ALIGN_FUNCTION x:{} {cen}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertTrue(completions.isEmpty())
    }

    // Unclosed brace parameter values

    @Test
    fun `parameter value by position, unclosed empty brace`() {
        val text = "hello .$ALIGN_FUNCTION {"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(listOf("start", "center", "end"), completions)
    }

    @Test
    fun `parameter value by position, unclosed partial value`() {
        val text = "hello .$ALIGN_FUNCTION {cen"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(listOf("center"), completions)
    }

    @Test
    fun `parameter value by name, unclosed empty brace`() {
        val text = "hello .$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(listOf("start", "center", "end"), completions)
    }

    @Test
    fun `parameter value by name, unclosed partial value`() {
        val text = "hello .$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{cen"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(listOf("center"), completions)
    }

    @Test
    fun `parameter value after earlier positional arg, unclosed`() {
        val text = ".$COLUMN_FUNCTION {center} {str"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(listOf("stretch"), completions)
    }

    @Test
    fun `parameter value after earlier named arg, unclosed named`() {
        val text = ".$COLUMN_FUNCTION $ALIGNMENT_PARAMETER:{center} $CROSS_PARAMETER:{str"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(listOf("stretch"), completions)
    }

    @Test
    fun `parameter value positional after named, unclosed returns empty`() {
        val text = ".$COLUMN_FUNCTION $ALIGNMENT_PARAMETER:{center} {str"
        val completions = getCompletions(text, CursorPosition(0, text.length))

        assertTrue(completions.isEmpty())
    }

    @Test
    fun `parameter value in chained call, unclosed`() {
        val text = ".$CSV_FUNCTION {x}::$COLUMN_FUNCTION {str"
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(listOf("stretch"), completions)
    }

    @Test
    fun `parameter value on line continuation, unclosed`() {
        val text = ".$COLUMN_FUNCTION \\\n    $ALIGNMENT_PARAMETER:{cen"
        val completions = getCompletions(text, CursorPosition(1, text.lines()[1].length)).map { it.label }

        assertEquals(listOf("center"), completions)
    }

    @Test
    fun `no parameter value completion for unclosed brace on next line without continuation`() {
        val text = ".$ALIGN_FUNCTION\n{cen"
        assertTrue(getCompletions(text, CursorPosition(1, text.lines()[1].length)).isEmpty())

        val afterBody = ".$ALIGN_FUNCTION\n    Hello\n{cen"
        assertTrue(getCompletions(afterBody, CursorPosition(2, afterBody.lines()[2].length)).isEmpty())

        val afterBodyAndBlank = ".$ALIGN_FUNCTION\n    Hello\n\n{cen"
        assertTrue(getCompletions(afterBodyAndBlank, CursorPosition(3, afterBodyAndBlank.lines()[3].length)).isEmpty())
    }

    @Test
    fun `nested unclosed call inside outer closed call body uses inner call`() {
        val text = ".$COLUMN_FUNCTION\n    .$ALIGN_FUNCTION {cen"
        val completions = getCompletions(text, CursorPosition(1, text.lines()[1].length)).map { it.label }

        assertEquals(listOf("center"), completions)
    }

    @Test
    fun `nested unclosed call inside outer closed call uses inner call`() {
        val text = ".$COLUMN_FUNCTION {.$ALIGN_FUNCTION {cen}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertEquals(listOf("center"), completions)
    }

    @Test
    fun `nested unclosed empty brace inside outer call`() {
        val closedInner = ".$COLUMN_FUNCTION {.$ALIGN_FUNCTION {}}"
        assertEquals(
            listOf("start", "center", "end"),
            getCompletions(closedInner, CursorPosition(0, closedInner.length - 2)).map { it.label },
        )

        val unclosedInner = ".$COLUMN_FUNCTION {.$ALIGN_FUNCTION {"
        assertEquals(
            listOf("start", "center", "end"),
            getCompletions(unclosedInner, CursorPosition(0, unclosedInner.length)).map { it.label },
        )
    }

    // Chained calls

    @Test
    fun `parameter value by name in chained call`() {
        val text = "hello .$CSV_FUNCTION {x}::$ALIGN_FUNCTION $ALIGNMENT_PARAMETER:{cen}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertEquals("center", completions.single())
    }

    @Test
    fun `parameter value by position in chained call skips the chained parameter`() {
        // The first parameter of the chained call (alignment) is filled by the previous call,
        // so the first positional argument maps to the second parameter (cross).
        val text = "hello .$CSV_FUNCTION {x}::$COLUMN_FUNCTION {str}"
        val completions = getCompletions(text, CursorPosition(0, text.length - 1)).map { it.label }

        assertEquals("stretch", completions.single())
    }

    @Test
    fun `parameter value in first call of a chain`() {
        val text = "hello .$ALIGN_FUNCTION {cen}::$CSV_FUNCTION"
        val completions = getCompletions(text, CursorPosition(0, text.indexOf("}"))).map { it.label }

        assertEquals("center", completions.single())
    }

    @Test
    fun `parameter completions in chained call`() {
        // gap belongs to the first call, alignment is filled by the chain.
        val text = "hello .$COLUMN_FUNCTION $GAP_PARAMETER:{1}::$COLUMN_FUNCTION "
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(listOf(CROSS_PARAMETER, GAP_PARAMETER, BODY_PARAMETER), completions)
    }

    // Body arguments

    @Test
    fun `no parameter completions inside body argument`() {
        val text = ".$COLUMN_FUNCTION\n    cr"
        val completions = getCompletions(text, CursorPosition(1, 6))
        assertTrue(completions.isEmpty())
    }

    @Test
    fun `no parameter completions inside multiline body argument`() {
        val text = ".$COLUMN_FUNCTION\n    content\n    cr"
        val completions = getCompletions(text, CursorPosition(2, 6))
        assertTrue(completions.isEmpty())
    }

    @Test
    fun `name completions for nested call inside body argument`() {
        val text = ".$COLUMN_FUNCTION\n    .cl"
        val completions = getCompletions(text, CursorPosition(1, 7))

        assertEquals(1, completions.size)
        assertEquals(CLIP_FUNCTION, completions.first().label)
    }

    @Test
    fun `parameter completions for nested call inside body argument`() {
        val text = ".$COLUMN_FUNCTION\n    .$ALIGN_FUNCTION align"
        val completions = getCompletions(text, CursorPosition(1, text.lines()[1].length)).map { it.label }

        assertEquals(ALIGNMENT_PARAMETER, completions.single())
    }

    // Wrapped (tight) function calls

    @Test
    fun `name completions in wrapped function call`() {
        val text = "hello{."
        val completions = getCompletions(text, CursorPosition(0, text.length))
        assertEquals(4, completions.size)
    }

    @Test
    fun `name completions in wrapped function call for partial name`() {
        val text = "hello{.ali"
        val completions = getCompletions(text, CursorPosition(0, text.length))

        assertEquals(1, completions.size)
        assertEquals(ALIGN_FUNCTION, completions.first().label)
        assertEquals($$"align {${1|start,center,end|}} {${2:body}}", completions.first().insertionSnippet)
    }

    @Test
    fun `name completions in closed wrapped function call for partial name`() {
        val text = "hello{.ali}"
        // Cursor before the closing brace.
        val completions = getCompletions(text, CursorPosition(0, text.length - 1))

        assertEquals(1, completions.size)
        assertEquals(ALIGN_FUNCTION, completions.first().label)
        assertEquals($$"align {${1|start,center,end|}} {${2:body}}", completions.first().insertionSnippet)
    }

    @Test
    fun `parameter completions in wrapped function call`() {
        val text = "hello{.$ALIGN_FUNCTION "
        val completions = getCompletions(text, CursorPosition(0, text.length)).map { it.label }

        assertEquals(2, completions.size)
        assertContains(completions, ALIGNMENT_PARAMETER)
        assertContains(completions, BODY_PARAMETER)
    }
}

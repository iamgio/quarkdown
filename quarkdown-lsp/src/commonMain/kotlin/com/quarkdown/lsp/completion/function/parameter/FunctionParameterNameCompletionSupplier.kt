package com.quarkdown.lsp.completion.function.parameter

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.DocumentedFunction
import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.completion.function.AbstractFunctionCompletionSupplier
import com.quarkdown.lsp.completion.toCompletionItem
import com.quarkdown.lsp.model.Completion
import com.quarkdown.lsp.pattern.QuarkdownPatterns
import com.quarkdown.lsp.tokenizer.FunctionCall
import com.quarkdown.lsp.tokenizer.FunctionCallToken
import com.quarkdown.lsp.tokenizer.getTokenAtSourceIndex
import com.quarkdown.lsp.util.boundParameters
import com.quarkdown.lsp.util.getChainedCallAtSourceIndex
import com.quarkdown.lsp.util.remainderUntilIndex

/**
 * Provides completion items for function parameter names. For example, let `|` be the cursor position in the text,
 * `.function pa|` will provide names for parameters starting with `pa`.
 */
class FunctionParameterNameCompletionSupplier(
    catalogue: FunctionCatalogue,
) : AbstractFunctionCompletionSupplier(catalogue) {
    /**
     * Transforms the cursor index to the index of the last whitespace before the cursor,
     * so that the returned index is always part of the function call.
     *
     * Note that, by design, an inline argument without both delimiters is not part of the function call.
     */
    override fun transformIndex(
        cursorIndex: Int,
        text: String,
    ): Int =
        text
            .substring(0, cursorIndex)
            .indexOfLast { it.isWhitespace() }

    override fun getCompletionItems(
        document: TextDocument,
        call: FunctionCall,
        function: DocumentedFunction?,
        cursorIndex: Int,
        originalCursorIndex: Int,
    ): List<Completion> {
        if (function == null) return emptyList()
        // Once a call has entered its indented body, no parameters can be added inside or after the body
        // (bodyArgContent consumes trailing newlines, so prose on the line after a body would otherwise appear adjacent to call.range).
        val bodyToken = call.tokens.firstOrNull { it.type == FunctionCallToken.Type.BODY_ARGUMENT }
        if (bodyToken != null && originalCursorIndex > bodyToken.range.first) return emptyList()

        // Parameter names are only completed when the parameter name is being typed, so it's not yet part of the function call.
        // Allowed token boundaries:
        // - LINE_CONTINUATION: cursor is on a blank continuation line, ready for a new parameter.
        // - Leading `\n` boundary of BODY_ARGUMENT: cursor is at the end of the header line before the body starts.
        val tokenAtCursor = call.getTokenAtSourceIndex(originalCursorIndex)
        val isAtBodyStartBoundary =
            tokenAtCursor?.type == FunctionCallToken.Type.BODY_ARGUMENT &&
                originalCursorIndex == tokenAtCursor.range.first &&
                tokenAtCursor.lexeme.startsWith('\n')
        if (tokenAtCursor != null &&
            tokenAtCursor.type != FunctionCallToken.Type.LINE_CONTINUATION &&
            !isAtBodyStartBoundary
        ) {
            return emptyList()
        }

        // The remainder of the function call before the cursor position.
        // A plain newline in the remainder means the call has ended (line continuations are consumed into `call.range`).
        val rawRemainder = call.remainderUntilIndex(originalCursorIndex) ?: ""
        if ('\n' in rawRemainder) return emptyList()

        val remainder = rawRemainder.trim()
        if (remainder.isNotEmpty() && !QuarkdownPatterns.FunctionCall.IDENTIFIER.matches(remainder)) return emptyList()

        // In a chain, only the arguments of the call the cursor belongs to are considered.
        val chained = call.getChainedCallAtSourceIndex(originalCursorIndex)
        val bound = chained.boundParameters(function.data.parameters)

        return function.data.parameters
            .asSequence()
            .drop(chained.implicitParameterCount)
            .filter { it.name.startsWith(remainder) }
            .filter { it !in bound } // Exclude parameters already bound by name, position, or body argument
            .map { it.toCompletionItem() }
            .toList()
    }
}

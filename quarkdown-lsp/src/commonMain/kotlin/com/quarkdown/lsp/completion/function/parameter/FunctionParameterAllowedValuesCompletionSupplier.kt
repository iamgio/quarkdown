package com.quarkdown.lsp.completion.function.parameter

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.DocumentedFunction
import com.quarkdown.lsp.cache.functionCalls
import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.completion.CompletionSupplier
import com.quarkdown.lsp.completion.toCompletionItem
import com.quarkdown.lsp.model.Completion
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.pattern.QuarkdownPatterns
import com.quarkdown.lsp.tokenizer.FunctionCall
import com.quarkdown.lsp.tokenizer.FunctionCallToken
import com.quarkdown.lsp.tokenizer.getAtSourceIndex
import com.quarkdown.lsp.tokenizer.getTokenAtSourceIndex
import com.quarkdown.lsp.util.bindableParameters
import com.quarkdown.lsp.util.getArgumentAtSourceIndex
import com.quarkdown.lsp.util.getChainedCallAtSourceIndex
import com.quarkdown.lsp.util.getParameterAtSourceIndex
import com.quarkdown.lsp.util.remainderUntilIndex
import com.quarkdown.lsp.util.toOffset
import com.quarkdown.quarkdoc.reader.DocsParameter

/**
 * Provides completion items for fixed allowed values for a function parameter, if applicable.
 * For example, let `|` be the cursor position in the text,
 * `.row alignment:{|` will provide allowed values for the `alignment` parameter of the `row` function.
 *
 * Works for both named and positional arguments, in both closed (`{...}`) and unclosed (`{...`) inline arguments.
 */
class FunctionParameterAllowedValuesCompletionSupplier(
    private val catalogue: FunctionCatalogue,
) : CompletionSupplier {
    private data class UnclosedArgumentMatch(
        val call: FunctionCall,
        val argumentName: String?,
        val partialValue: String,
    )

    override fun getCompletionItems(
        position: CursorPosition,
        document: TextDocument,
    ): List<Completion> {
        val text = document.text
        val cursorIndex = position.toOffset(text).takeIf { it >= 0 } ?: return emptyList()

        val closedCall = document.functionCalls.getAtSourceIndex(cursorIndex)
        val unclosedMatch = findUnclosedArgument(document, cursorIndex)

        if (unclosedMatch != null && shouldPreferUnclosed(unclosedMatch.call, closedCall, cursorIndex)) {
            return completeUnclosedArgument(document, unclosedMatch, cursorIndex)
        }

        val call = closedCall ?: return emptyList()
        return completeClosedArgument(document, call, cursorIndex)
    }

    private fun shouldPreferUnclosed(
        unclosedCall: FunctionCall,
        closedCall: FunctionCall?,
        cursorIndex: Int,
    ): Boolean {
        if (closedCall == null) return true
        val unclosedLength = unclosedCall.range.last - unclosedCall.range.first
        val closedLength = closedCall.range.last - closedCall.range.first
        if (unclosedLength < closedLength) return true
        return unclosedCall === closedCall && closedCall.getArgumentAtSourceIndex(cursorIndex) == null
    }

    private fun completeClosedArgument(
        document: TextDocument,
        call: FunctionCall,
        cursorIndex: Int,
    ): List<Completion> {
        val function = lookupFunction(document, call, cursorIndex) ?: return emptyList()

        val value: String =
            call
                .getTokenAtSourceIndex(cursorIndex)
                ?.takeIf { it.type == FunctionCallToken.Type.INLINE_ARGUMENT_VALUE }
                ?.lexeme
                ?.trim()
                ?: ""

        val parameter: DocsParameter = call.getParameterAtSourceIndex(function.data, cursorIndex) ?: return emptyList()
        return filterAllowedValues(parameter, value)
    }

    private fun completeUnclosedArgument(
        document: TextDocument,
        match: UnclosedArgumentMatch,
        cursorIndex: Int,
    ): List<Completion> {
        val call = match.call
        val chained = call.getChainedCallAtSourceIndex(call.range.last)
        val lookupOffset = if (chained.index == 0) call.range.first else cursorIndex
        val function = catalogue.find(document, lookupOffset, chained.call.name) ?: return emptyList()

        val parameter: DocsParameter =
            when {
                match.argumentName != null ->
                    function.data.parameters.find { it.name == match.argumentName }

                chained.call.arguments.none { it.name != null } ->
                    chained.bindableParameters(function.data.parameters).getOrNull(chained.call.arguments.size)

                else -> null
            } ?: return emptyList()

        return filterAllowedValues(parameter, match.partialValue)
    }

    private fun lookupFunction(
        document: TextDocument,
        call: FunctionCall,
        cursorIndex: Int,
    ): DocumentedFunction? {
        val chained = call.getChainedCallAtSourceIndex(cursorIndex)
        val lookupOffset = if (chained.index == 0) call.range.first else cursorIndex
        return catalogue.find(document, lookupOffset, chained.call.name)
    }

    private fun filterAllowedValues(
        parameter: DocsParameter,
        prefix: String,
    ): List<Completion> =
        parameter.allowedValues
            ?.filter { it.startsWith(prefix) }
            ?.map { it.toCompletionItem() }
            ?: emptyList()

    /**
     * Scans backward from [cursorIndex] on the current line to detect an unclosed inline argument
     * (`{...` or `name:{...`) attached to the immediately preceding [FunctionCall].
     */
    private fun findUnclosedArgument(
        document: TextDocument,
        cursorIndex: Int,
    ): UnclosedArgumentMatch? {
        val text = document.text
        var i = cursorIndex - 1

        // Scan back to the opening `{` on the same line without crossing `}` or `\n`.
        while (i >= 0 && text[i] != '{' && text[i] != '}' && text[i] != '\n') {
            i--
        }
        if (i < 0 || text[i] != '{') return null

        // Walk past an optional `identifier:` prefix immediately before `{`.
        var beforeArg = i - 1
        val delimiter = QuarkdownPatterns.FunctionCall.NAMED_ARGUMENT_DELIMITER
        if (beforeArg >= 0 && delimiter.length == 1 && text[beforeArg] == delimiter[0]) {
            var nameCursor = beforeArg - 1
            while (nameCursor >= 0 && text[nameCursor].isLetterOrDigit()) {
                nameCursor--
            }
            if (nameCursor < beforeArg - 1) {
                beforeArg = nameCursor
            }
        }

        // Skip horizontal whitespace between the call and the unclosed argument.
        while (beforeArg >= 0 && (text[beforeArg] == ' ' || text[beforeArg] == '\t')) {
            beforeArg--
        }
        if (beforeArg < 0) return null

        val call = document.functionCalls.getAtSourceIndex(beforeArg) ?: return null
        // A newline immediately before the unclosed argument is only valid if it belongs to a line continuation
        // (not the trailing newline swallowed by a finished body argument or an uncontinued newline).
        if (text[beforeArg] == '\n' && call.tokens.lastOrNull()?.type != FunctionCallToken.Type.LINE_CONTINUATION) {
            return null
        }

        val remainder = call.remainderUntilIndex(cursorIndex) ?: return null
        val match = UNCLOSED_ARGUMENT_PATTERN.matchEntire(remainder) ?: return null

        val argName = match.groupValues[1].takeIf { it.isNotEmpty() }
        val partialValue = match.groupValues[2].trim()
        return UnclosedArgumentMatch(call, argName, partialValue)
    }

    companion object {
        private val UNCLOSED_ARGUMENT_PATTERN =
            Regex(
                "^[ \\t]*(?:(${QuarkdownPatterns.FunctionCall.IDENTIFIER.pattern})" +
                    "${Regex.escape(QuarkdownPatterns.FunctionCall.NAMED_ARGUMENT_DELIMITER)})?" +
                    "${Regex.escape(QuarkdownPatterns.FunctionCall.ARGUMENT_BEGIN)}([^{}\\n]*)$",
            )
    }
}

package com.quarkdown.lsp.completion.function.name

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.completion.CompletionSupplier
import com.quarkdown.lsp.completion.function.CallInsertionContext
import com.quarkdown.lsp.completion.toCompletionItem
import com.quarkdown.lsp.model.Completion
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.pattern.QuarkdownPatterns
import com.quarkdown.lsp.util.getLineUntilPosition
import com.quarkdown.lsp.util.toOffset

/**
 * Provides completion items for regular (non-chained) function names by scanning documentation files.
 *
 * Let `|` be the cursor position in the text, this supplier provides completions for:
 * - `.|`
 * - `.func|`
 *
 * This supplier is proxied by [FunctionNameCompletionSupplier].
 * @param catalogue the functions that can be called, looked up at the position of the call
 */
class RegularFunctionNameCompletionSupplier(
    private val catalogue: FunctionCatalogue,
) : CompletionSupplier {
    // Pattern to match a function call at cursor position.
    private val callPattern = Regex("${QuarkdownPatterns.FunctionCall.identifierInCall}$")

    override fun getCompletionItems(
        position: CursorPosition,
        document: TextDocument,
    ): List<Completion> {
        val text = document.text
        val line = position.getLineUntilPosition(text) ?: return emptyList()

        // The name of the function call at the cursor position to complete.
        val snippet: String = callPattern.find(line)?.value ?: return emptyList()
        val offset = position.toOffset(text)
        val callStartOffset = offset - snippet.length - QuarkdownPatterns.FunctionCall.BEGIN.length
        val context = CallInsertionContext.forPosition(text, callStartOffset, offset, chained = false)

        return catalogue
            .search(document, offset, snippet)
            .map { it.toCompletionItem(context) }
            .toList()
    }
}

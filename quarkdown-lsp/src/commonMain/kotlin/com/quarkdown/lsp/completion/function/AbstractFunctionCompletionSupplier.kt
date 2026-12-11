package com.quarkdown.lsp.completion.function

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.DocumentedFunction
import com.quarkdown.lsp.cache.functionCalls
import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.completion.CompletionSupplier
import com.quarkdown.lsp.model.Completion
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.tokenizer.FunctionCall
import com.quarkdown.lsp.tokenizer.getAtSourceIndex
import com.quarkdown.lsp.util.getChainedCallAtSourceIndex
import com.quarkdown.lsp.util.toOffset

/**
 * Provides completion items for function calls by scanning documentation files.
 * @param catalogue the functions that can be called, looked up at the position of the call
 * @see com.quarkdown.lsp.completion.function.parameter
 * @see com.quarkdown.lsp.completion.function.name
 */
abstract class AbstractFunctionCompletionSupplier(
    protected val catalogue: FunctionCatalogue,
) : CompletionSupplier {
    /**
     * Generates completion items based on the provided function data and call context.
     * @param document the document being edited
     * @param call the parsed function call
     * @param function the documentation data for the function being called
     * @param cursorIndex the index of the cursor in the source text
     * @param originalCursorIndex the original index of the cursor in the source text before any transformations via [transformIndex]
     */
    protected abstract fun getCompletionItems(
        document: TextDocument,
        call: FunctionCall,
        function: DocumentedFunction?,
        cursorIndex: Int,
        originalCursorIndex: Int,
    ): List<Completion>

    /**
     * Transforms the cursor index to a suitable index for processing.
     * This can be overridden to adjust how the cursor index is interpreted.
     * @param cursorIndex the original cursor index in the text
     * @param text the text being processed
     * @return the transformed cursor index, or null if no valid index can be determined
     */
    protected open fun transformIndex(
        cursorIndex: Int,
        text: String,
    ): Int = cursorIndex

    override fun getCompletionItems(
        position: CursorPosition,
        document: TextDocument,
    ): List<Completion> {
        val text = document.text

        // The index of the cursor in the source text.
        val index = position.toOffset(text).takeIf { it >= 0 } ?: return emptyList()
        val transformedIndex = transformIndex(index, text).takeIf { it >= 0 } ?: return emptyList()

        val call: FunctionCall =
            document.functionCalls
                .getAtSourceIndex(transformedIndex)
                ?: return emptyList()

        // Look up non-chained calls at their start offset so a declaration (e.g. `.function {function}`)
        // does not resolve to the replacement it is itself declaring.
        val chained = call.getChainedCallAtSourceIndex(index)
        val lookupOffset = if (chained.index == 0) call.range.first else index
        val function: DocumentedFunction? = catalogue.find(document, lookupOffset, chained.call.name)

        return getCompletionItems(document, call, function, transformedIndex, index)
    }
}

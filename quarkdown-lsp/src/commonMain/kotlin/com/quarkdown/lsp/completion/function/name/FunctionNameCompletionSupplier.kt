package com.quarkdown.lsp.completion.function.name

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.completion.CompletionSupplier
import com.quarkdown.lsp.model.Completion
import com.quarkdown.lsp.model.CursorPosition

/**
 * Provides completion items for function names in function calls by scanning documentation files.
 * This supplier is proxied by [com.quarkdown.lsp.completion.function.FunctionCompletionSupplier].
 *
 * A name completion can occur:
 * - At the beginning of a function call, e.g. `.xyz`.
 * - In a function call chain, e.g. `.abc::xyz`.
 * @param catalogue the functions that can be called, looked up at the position of the call
 * @see RegularFunctionNameCompletionSupplier for `.xyz` style completions
 * @see ChainedFunctionNameCompletionSupplier for `.abc::xyz` style completions
 */
class FunctionNameCompletionSupplier(
    private val catalogue: FunctionCatalogue,
) : CompletionSupplier {
    // Completion for function names right after the function begin token ('.').
    private val fromBegin = RegularFunctionNameCompletionSupplier(catalogue)

    // Completion for function names right after a function call chain token ('::').
    private val fromChain = ChainedFunctionNameCompletionSupplier(catalogue)

    override fun getCompletionItems(
        position: CursorPosition,
        document: TextDocument,
    ): List<Completion> =
        fromBegin.getCompletionItems(position, document).takeIf { it.isNotEmpty() }
            ?: fromChain.getCompletionItems(position, document)
}

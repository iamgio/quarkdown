package com.quarkdown.lsp.completion.function.parameter

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.DocumentedFunction
import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.completion.function.AbstractFunctionCompletionSupplier
import com.quarkdown.lsp.completion.toCompletionItem
import com.quarkdown.lsp.model.Completion
import com.quarkdown.lsp.tokenizer.FunctionCall
import com.quarkdown.lsp.tokenizer.FunctionCallToken
import com.quarkdown.lsp.tokenizer.getTokenAtSourceIndex
import com.quarkdown.lsp.util.getParameterAtSourceIndex
import com.quarkdown.quarkdoc.reader.DocsParameter

/**
 * Provides completion items for fixed allowed values for a function parameter, if applicable.
 * For example, let `|` be the cursor position in the text,
 * `.row alignment:{|` will provide allowed values for the `alignment` parameter of the `row` function.
 *
 * This works for both named and positional arguments.
 */
class FunctionParameterAllowedValuesCompletionSupplier(
    catalogue: FunctionCatalogue,
) : AbstractFunctionCompletionSupplier(catalogue) {
    override fun getCompletionItems(
        document: TextDocument,
        call: FunctionCall,
        function: DocumentedFunction?,
        cursorIndex: Int,
        originalCursorIndex: Int,
    ): List<Completion> {
        if (function == null) return emptyList()

        // If a value is partially present, it can be completed.
        // If no value is present, all allowed values are returned.
        val value: String =
            call
                .getTokenAtSourceIndex(cursorIndex)
                ?.takeIf { it.type == FunctionCallToken.Type.INLINE_ARGUMENT_VALUE }
                ?.lexeme
                ?.trim()
                ?: ""

        // The parameter data looked up from documentation.
        val parameter: DocsParameter = call.getParameterAtSourceIndex(function.data, cursorIndex) ?: return emptyList()

        return parameter.allowedValues
            ?.filter { it.startsWith(value) }
            ?.map { it.toCompletionItem() }
            ?: emptyList()
    }
}

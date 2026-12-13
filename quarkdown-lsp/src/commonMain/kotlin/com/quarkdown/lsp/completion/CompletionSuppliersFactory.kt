package com.quarkdown.lsp.completion

import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.completion.function.name.FunctionNameCompletionSupplier
import com.quarkdown.lsp.completion.function.parameter.FunctionParameterAllowedValuesCompletionSupplier
import com.quarkdown.lsp.completion.function.parameter.FunctionParameterNameCompletionSupplier

/**
 * Factory for creating a list of [CompletionSupplier]s.
 */
object CompletionSuppliersFactory {
    /**
     * The default completion suppliers cover completions for:
     * - Function name ([FunctionNameCompletionSupplier]), both regular and chained
     * - Function parameter name ([FunctionParameterNameCompletionSupplier])
     * - Function parameter values ([FunctionParameterAllowedValuesCompletionSupplier])
     *
     * @param catalogue the functions that can be called
     * @return the default list of [CompletionSupplier] instances
     */
    fun default(catalogue: FunctionCatalogue): List<CompletionSupplier> = this.functions(catalogue)

    /**
     * @param catalogue the functions that can be called
     * @return the [CompletionSupplier]s that handle function call completions
     */
    internal fun functions(catalogue: FunctionCatalogue): List<CompletionSupplier> =
        listOf(
            FunctionNameCompletionSupplier(catalogue),
            FunctionParameterAllowedValuesCompletionSupplier(catalogue),
            FunctionParameterNameCompletionSupplier(catalogue),
        )
}

package com.quarkdown.lsp.definition

import com.quarkdown.lsp.definition.file.FileReferenceDefinitionSupplier
import com.quarkdown.lsp.definition.file.MarkdownLinkDefinitionSupplier
import com.quarkdown.lsp.definition.function.FunctionDefinitionSupplier

/**
 * Factory for creating the default list of [DefinitionSupplier]s.
 */
object DefinitionSuppliersFactory {
    /**
     * @return the default list of [DefinitionSupplier] instances, ordered from most specific to most general
     */
    fun default(): List<DefinitionSupplier> =
        listOf(
            FunctionDefinitionSupplier(),
            FileReferenceDefinitionSupplier(),
            MarkdownLinkDefinitionSupplier(),
        )
}

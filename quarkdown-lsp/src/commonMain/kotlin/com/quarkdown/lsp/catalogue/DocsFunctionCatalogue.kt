package com.quarkdown.lsp.catalogue

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.CacheableFunctionCatalogue
import com.quarkdown.lsp.cache.DocumentedFunction
import com.quarkdown.lsp.documentation.DocsIndexSource

/**
 * [FunctionCatalogue] backed by a static documentation index (e.g. standard library docs),
 * whose functions are globally available at every position.
 */
class DocsFunctionCatalogue(
    private val docs: DocsIndexSource,
) : FunctionCatalogue {
    override fun functionsAt(
        document: TextDocument,
        offset: Int,
    ): Sequence<DocumentedFunction> = CacheableFunctionCatalogue.getCatalogue(docs)

    override fun find(
        document: TextDocument,
        offset: Int,
        name: String,
    ): DocumentedFunction? = CacheableFunctionCatalogue.find(docs, name)
}

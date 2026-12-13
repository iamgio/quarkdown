package com.quarkdown.lsp.catalogue

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.DocumentedFunction

/**
 * Combines two catalogues in priority order: on name collision, entries from [this] shadow entries from [other].
 */
operator fun FunctionCatalogue.plus(other: FunctionCatalogue): FunctionCatalogue =
    when {
        this === FunctionCatalogue.Empty -> other
        other === FunctionCatalogue.Empty -> this
        else -> CompositeFunctionCatalogue(flatten() + other.flatten())
    }

private fun FunctionCatalogue.flatten(): List<FunctionCatalogue> =
    when (this) {
        is CompositeFunctionCatalogue -> catalogues
        else -> listOf(this)
    }

private class CompositeFunctionCatalogue(
    val catalogues: List<FunctionCatalogue>,
) : FunctionCatalogue {
    override fun functionsAt(
        document: TextDocument,
        offset: Int,
    ): Sequence<DocumentedFunction> =
        catalogues
            .asSequence()
            .flatMap { it.functionsAt(document, offset) }
            .distinctBy { it.name }

    override fun find(
        document: TextDocument,
        offset: Int,
        name: String,
    ): DocumentedFunction? = catalogues.firstNotNullOfOrNull { it.find(document, offset, name) }
}

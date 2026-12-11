package com.quarkdown.lsp.cache

import com.quarkdown.core.util.concurrentMapOf
import com.quarkdown.core.util.withLock
import com.quarkdown.lsp.documentation.DocsIndexSource
import com.quarkdown.quarkdoc.reader.json.DocsIndexWalker

/**
 * Process-wide cache of [DocumentedFunction]s loaded from documentation indexes, indexed by name for O(1) lookups.
 */
object CacheableFunctionCatalogue {
    private val catalogue = concurrentMapOf<DocsIndexSource, Set<DocumentedFunction>>()
    private val nameIndexes = concurrentMapOf<DocsIndexSource, Pair<Set<DocumentedFunction>, Map<String, DocumentedFunction>>>()

    /**
     * Populates the cache for [docs] if not yet loaded.
     * Empty results are not cached so subsequent calls may retry.
     */
    fun storeCatalogue(docs: DocsIndexSource) {
        if (catalogue.containsKey(docs)) return
        withLock(this) {
            if (catalogue.containsKey(docs)) return
            val functions = walk(docs)
            if (functions.isNotEmpty()) catalogue[docs] = functions
        }
    }

    /**
     * @return all cached documented functions for [docs], loading them on first access
     */
    fun getCatalogue(docs: DocsIndexSource): Sequence<DocumentedFunction> = functionsOf(docs)?.asSequence() ?: emptySequence()

    /**
     * @return the documented function named [name] in [docs] in O(1), or `null`
     */
    fun find(
        docs: DocsIndexSource,
        name: String,
    ): DocumentedFunction? {
        val functions = functionsOf(docs) ?: return null
        val index =
            nameIndexes[docs]
                ?.takeIf { it.first === functions }
                ?.second
                ?: functions
                    .distinctBy { it.name }
                    .associateBy { it.name }
                    .also { nameIndexes[docs] = functions to it }
        return index[name]
    }

    private fun functionsOf(docs: DocsIndexSource): Set<DocumentedFunction>? {
        catalogue[docs]?.let { return it }
        storeCatalogue(docs)
        return catalogue[docs]
    }

    private fun walk(docs: DocsIndexSource): Set<DocumentedFunction> =
        DocsIndexWalker(docs.readIndexes())
            .walk()
            .filter { it.isInModule }
            .map {
                val extractor = it.extractor()
                DocumentedFunction(
                    data = extractor.extractFunctionData(),
                    moduleName = it.moduleName,
                    documentationMarkdown = extractor.extractContent(),
                )
            }.toSet()
}

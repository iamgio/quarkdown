package com.quarkdown.lsp.catalogue

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.DocumentedFunction

/**
 * Strategy providing the functions callable at a given offset in a [TextDocument]
 * for completion, hover, and diagnostics services.
 */
interface FunctionCatalogue {
    /**
     * @return functions callable at [offset] in [document], at most one per name
     */
    fun functionsAt(
        document: TextDocument,
        offset: Int,
    ): Sequence<DocumentedFunction>

    /**
     * @return the function named [name] callable at [offset] in [document], or `null`
     */
    fun find(
        document: TextDocument,
        offset: Int,
        name: String,
    ): DocumentedFunction? = functionsAt(document, offset).find { it.name == name }

    /**
     * @return functions callable at [offset] in [document] whose name starts with [nameQuery] (case-insensitive)
     */
    fun search(
        document: TextDocument,
        offset: Int,
        nameQuery: String,
    ): Sequence<DocumentedFunction> = functionsAt(document, offset).filter { it.name.startsWith(nameQuery, ignoreCase = true) }

    /**
     * Empty catalogue returning no functions.
     */
    data object Empty : FunctionCatalogue {
        override fun functionsAt(
            document: TextDocument,
            offset: Int,
        ): Sequence<DocumentedFunction> = emptySequence()

        override fun find(
            document: TextDocument,
            offset: Int,
            name: String,
        ): DocumentedFunction? = null
    }
}

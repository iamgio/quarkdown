package com.quarkdown.lsp.cache

import com.quarkdown.quarkdoc.reader.DocsFunction

/**
 * Cached information extracted from the Quarkdown documentation about a function.
 * @param data the processed function data
 * @param moduleName name of the module the function belongs to, if any
 * @param documentationMarkdown the documentation content in Markdown, if available
 */
data class DocumentedFunction(
    val data: DocsFunction,
    val moduleName: String?,
    val documentationMarkdown: String?,
) {
    /**
     * The name of the function.
     */
    val name: String
        get() = data.name
}

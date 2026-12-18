package com.quarkdown.lsp.definition.file

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.definition.DefinitionSupplier
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.model.DefinitionLocation
import com.quarkdown.lsp.util.getLine

private val MARKDOWN_LINK_PATTERN = Regex("""!?\[[^\]]*]\(\s*(<[^>]+>|[^)\s]+)(?:\s+["'][^"']*["'])?\s*\)""")

/**
 * Resolves go-to-definition targets for local file paths referenced by Markdown links and images
 * (e.g. `[Intro](chapters/intro.qd)` or `![Diagram](images/arch.svg)`).
 */
class MarkdownLinkDefinitionSupplier : DefinitionSupplier {
    override fun getDefinitions(
        position: CursorPosition,
        document: TextDocument,
    ): List<DefinitionLocation> {
        val analysis = document.analysis ?: return emptyList()
        val line = document.text.getLine(position.line) ?: return emptyList()

        val match =
            MARKDOWN_LINK_PATTERN
                .findAll(line)
                .firstOrNull { position.column in it.range.first..(it.range.last + 1) }
                ?: return emptyList()

        val destination = match.groupValues[1].removeSurrounding("<", ">")
        val location =
            FileReferenceResolver.resolve(destination, analysis.context, allowPackages = false)
                ?: return emptyList()

        return listOf(location)
    }
}

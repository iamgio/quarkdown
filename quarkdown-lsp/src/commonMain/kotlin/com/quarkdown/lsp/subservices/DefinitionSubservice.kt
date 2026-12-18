package com.quarkdown.lsp.subservices

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.definition.DefinitionSupplier
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.model.DefinitionLocation

/**
 * Subservice for handling go-to-definition requests.
 * Queries suppliers in priority order and returns the first non-empty list of targets.
 * @param definitionSuppliers suppliers of definition locations
 */
class DefinitionSubservice(
    private val definitionSuppliers: List<DefinitionSupplier>,
) : TextDocumentSubservice<CursorPosition, List<DefinitionLocation>> {
    override fun process(
        params: CursorPosition,
        document: TextDocument,
    ): List<DefinitionLocation> =
        definitionSuppliers
            .asSequence()
            .map { it.getDefinitions(params, document) }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
}

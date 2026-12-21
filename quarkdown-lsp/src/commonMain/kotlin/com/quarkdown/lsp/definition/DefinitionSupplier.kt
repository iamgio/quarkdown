package com.quarkdown.lsp.definition

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.model.DefinitionLocation

/**
 * Supplier of go-to-definition locations at a given cursor position in a [TextDocument].
 */
interface DefinitionSupplier {
    /**
     * @param position cursor position in [document]
     * @param document snapshot of the open document
     * @return target definition locations for the symbol at [position], or empty if none apply
     */
    fun getDefinitions(
        position: CursorPosition,
        document: TextDocument,
    ): List<DefinitionLocation>
}

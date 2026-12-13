package com.quarkdown.lsp.hover

import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.hover.function.FunctionDocumentationHoverSupplier

/**
 * Factory for creating a list of [HoverSupplier]s.
 */
object HoverSuppliersFactory {
    /**
     * @param catalogue the functions that can be called
     * @return the default list of [HoverSupplier] instances
     */
    fun default(catalogue: FunctionCatalogue) =
        listOf(
            FunctionDocumentationHoverSupplier(
                catalogue = catalogue,
            ),
        )
}

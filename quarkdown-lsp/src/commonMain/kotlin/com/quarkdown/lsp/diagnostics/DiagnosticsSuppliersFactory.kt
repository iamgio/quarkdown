package com.quarkdown.lsp.diagnostics

import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.diagnostics.analysis.AnalysisErrorDiagnosticsSupplier
import com.quarkdown.lsp.diagnostics.function.FunctionDuplicateParameterNameDiagnosticsSupplier
import com.quarkdown.lsp.diagnostics.function.FunctionParameterValueDiagnosticsSupplier
import com.quarkdown.lsp.diagnostics.function.FunctionUnresolvedParameterNameDiagnosticsSupplier

/**
 * Factory for creating a list of [DiagnosticsSupplier]s.
 */
object DiagnosticsSuppliersFactory {
    /**
     * @param catalogue the functions that can be called
     * @return the default list of [DiagnosticsSupplier] instances
     */
    fun default(catalogue: FunctionCatalogue): List<DiagnosticsSupplier> =
        listOf(
            FunctionParameterValueDiagnosticsSupplier(catalogue),
            FunctionUnresolvedParameterNameDiagnosticsSupplier(catalogue),
            FunctionDuplicateParameterNameDiagnosticsSupplier(),
            AnalysisErrorDiagnosticsSupplier(),
        )
}

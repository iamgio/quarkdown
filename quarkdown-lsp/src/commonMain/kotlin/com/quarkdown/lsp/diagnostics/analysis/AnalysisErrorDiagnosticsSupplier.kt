package com.quarkdown.lsp.diagnostics.analysis

import com.quarkdown.core.pipeline.analysis.AnalysisError
import com.quarkdown.core.source.Source
import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.diagnostics.DiagnosticsSupplier
import com.quarkdown.lsp.diagnostics.SimpleDiagnostic
import com.quarkdown.lsp.model.Severity

/**
 * Reports compilation errors captured by an up-to-date [com.quarkdown.core.pipeline.analysis.DocumentAnalysis].
 *
 * Errors in included files are anchored at the `.include` call in the current document, with their stack trace attached.
 * Stale analyses (whose text no longer matches [TextDocument.text]) are skipped to avoid mispositioned diagnostics.
 */
class AnalysisErrorDiagnosticsSupplier : DiagnosticsSupplier {
    override fun getDiagnostics(document: TextDocument): List<SimpleDiagnostic> {
        val analysis = document.currentAnalysis ?: return emptyList()
        return analysis.errors.mapNotNull { it.toDiagnostic(analysis.source) }
    }

    private fun AnalysisError.toDiagnostic(source: Source): SimpleDiagnostic? {
        val location = location ?: return null
        val frame = location.frameIn(source) ?: return null
        val message = (listOf(message) + location.stackTrace().map { "at $it" }).joinToString(separator = "\n")

        return SimpleDiagnostic(frame.start..frame.endExclusive, message, Severity.ERROR)
    }
}

package com.quarkdown.lsp.analysis

import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.source.Source

/**
 * Schedules background document analyses so editor operations never block on compilation.
 * At most one analysis is active per document URI; newer submissions supersede earlier ones.
 */
interface AnalysisScheduler : AutoCloseable {
    /**
     * Schedules analysis of [source] for [uri], canceling any pending or running analysis for the same URI.
     * [onResult] is invoked only if the analysis completes without being canceled or superseded.
     */
    fun submit(
        uri: String,
        source: Source,
        onResult: (DocumentAnalysis) -> Unit,
    )

    /**
     * Cancels any pending or running analysis for [uri].
     */
    fun cancel(uri: String)

    /**
     * Cancels all pending and running analyses across every document.
     */
    override fun close()

    /**
     * No-op scheduler used when dynamic analysis is disabled.
     */
    data object NoOp : AnalysisScheduler {
        override fun submit(
            uri: String,
            source: Source,
            onResult: (DocumentAnalysis) -> Unit,
        ) = Unit

        override fun cancel(uri: String) = Unit

        override fun close() = Unit
    }
}

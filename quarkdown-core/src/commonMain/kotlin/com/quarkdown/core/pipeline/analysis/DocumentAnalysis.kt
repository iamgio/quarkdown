package com.quarkdown.core.pipeline.analysis

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.ast.attributes.error.NodeError
import com.quarkdown.core.ast.attributes.error.findErrors
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.FunctionScope
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.function.Function
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceLocation

/**
 * An error recorded while analyzing a document.
 *
 * @param message human-readable description of the error
 * @param location where the failing code was written, if known
 */
data class AnalysisError(
    val message: String,
    val location: SourceLocation?,
)

/**
 * Snapshot of what the compiler learned about a [Source] after expanding its function calls.
 *
 * All query methods are side-effect-free and safe to invoke concurrently from multiple threads.
 *
 * @param source analyzed source (locations inside the document refer to this instance by identity)
 * @param errors errors collected across the expanded AST
 * @param context root context the document was analyzed in
 * @param hostLibraries libraries provided by the host (e.g. the standard library)
 * @see DocumentAnalyzer
 */
class DocumentAnalysis(
    val source: Source,
    val errors: List<AnalysisError>,
    val context: Context = MutableContext(),
    val hostLibraries: Set<Library> = emptySet(),
) {
    private val scopeResolver = LexicalScopeResolver(source, context)

    private val hostFunctions: Set<Function<*>> by lazy {
        hostLibraries.flatMapTo(mutableSetOf()) { it.functions }
    }

    /**
     * @param offset character offset in [source] (clamped to valid bounds for stale snapshots)
     * @return the compiler [Context] active at [offset]
     */
    fun contextAt(offset: Int): Context = scopeResolver.contextAt(offset.coerceIn(0, source.text.length))

    /**
     * @return callable functions visible at [offset], deduplicated by name, highest priority first
     */
    fun functionsAt(offset: Int): List<FunctionScope.Declared> =
        contextAt(offset)
            .functionScope.functions
            .filter { it.isDeclaredBefore(offset) }
            .distinctBy { it.function.name }
            .toList()

    /**
     * @return callable functions introduced by the document itself (excluding [hostLibraries]) at [offset]
     */
    fun documentFunctionsAt(offset: Int): List<FunctionScope.Declared> = functionsAt(offset).filterNot { it.function in hostFunctions }

    private fun FunctionScope.Declared.isDeclaredBefore(offset: Int): Boolean {
        val declaration = declaredAt?.frameIn(source) ?: return true
        return declaration.start < offset
    }

    companion object {
        /**
         * Builds a [DocumentAnalysis] from an expanded [AstRoot] and its [Context].
         */
        fun of(
            source: Source,
            root: AstRoot,
            context: Context,
            hostLibraries: Set<Library> = emptySet(),
        ): DocumentAnalysis =
            DocumentAnalysis(
                source = source,
                errors = root.findErrors().map { it.toAnalysisError() }.toList(),
                context = context,
                hostLibraries = hostLibraries,
            )

        private fun NodeError.toAnalysisError(): AnalysisError =
            AnalysisError(
                message = throwable.message ?: throwable::class.simpleName ?: "Unknown error",
                location = reportedLocation,
            )
    }
}

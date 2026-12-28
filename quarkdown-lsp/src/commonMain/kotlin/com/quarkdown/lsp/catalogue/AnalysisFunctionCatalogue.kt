package com.quarkdown.lsp.catalogue

import com.quarkdown.core.context.FunctionScope
import com.quarkdown.core.function.filterBindable
import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.source.Source
import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.DocumentedFunction
import com.quarkdown.quarkdoc.reader.DocsFunction
import com.quarkdown.quarkdoc.reader.DocsParameter

/**
 * Stateless [FunctionCatalogue] backed by each [TextDocument]'s [DocumentAnalysis]:
 * custom `.function` / `.var` declarations, lambda parameters, `.extend` `.super` bindings, and included libraries.
 *
 * Converted [DocumentedFunction] instances are cached on the [TextDocument] snapshot itself so they
 * are released automatically when the document is reanalyzed or closed.
 *
 * @param allowStale whether to read an analysis from an earlier version of [TextDocument.text] while reanalysis is pending.
 *                   Suitable for completion and hover (`true`), but disabled for diagnostics (`false`) to avoid
 *                   transient false positives while editing.
 */
class AnalysisFunctionCatalogue(
    private val allowStale: Boolean = true,
) : FunctionCatalogue {
    override fun functionsAt(
        document: TextDocument,
        offset: Int,
    ): Sequence<DocumentedFunction> {
        val analysis = analysisOf(document) ?: return emptySequence()
        return analysis
            .documentFunctionsAt(offset)
            .asSequence()
            .map { declared ->
                document.analysisFunctionsCache.getOrPut(declared.function) {
                    declared.toDocumentedFunction(analysis)
                }
            }
    }

    override fun find(
        document: TextDocument,
        offset: Int,
        name: String,
    ): DocumentedFunction? {
        val analysis = analysisOf(document) ?: return null
        val declared = analysis.documentFunctionsAt(offset).firstOrNull { it.function.name == name } ?: return null
        return document.analysisFunctionsCache.getOrPut(declared.function) {
            declared.toDocumentedFunction(analysis)
        }
    }

    private fun analysisOf(document: TextDocument): DocumentAnalysis? = if (allowStale) document.analysis else document.currentAnalysis
}

private fun FunctionScope.Declared.toDocumentedFunction(analysis: DocumentAnalysis): DocumentedFunction {
    // Once an optional inline parameter is skipped in a completion snippet, subsequent inline parameters
    // must be emitted as named arguments so they bind to their intended parameters rather than shifting left.
    var hasPrecedingOptional = false
    val parameters =
        function.parameters
            .filterBindable()
            .map { parameter ->
                val likelyNamed = !parameter.isExplicitlyBody && hasPrecedingOptional
                if (parameter.isOptional && !parameter.isExplicitlyBody) hasPrecedingOptional = true
                DocsParameter(
                    name = parameter.name,
                    description = "",
                    isOptional = parameter.isOptional,
                    isLikelyNamed = likelyNamed,
                    isLikelyBody = parameter.isExplicitlyBody,
                    allowedValues = null,
                )
            }

    val signature = "." + function.name + parameters.joinToString(separator = "") { " ${it.name}:{…}" }

    return DocumentedFunction(
        data = DocsFunction(function.name, parameters, isLikelyChained = false),
        moduleName =
            if (isParameter) {
                null
            } else {
                (declaredAt?.source as? Source.File)?.let { analysis.displayOriginOf(it) }
            },
        documentationMarkdown = "```\n$signature\n```",
    )
}

/**
 * Formats [file] relative to the project root when inside it, falling back to its filename.
 */
private fun DocumentAnalysis.displayOriginOf(file: Source.File): String {
    val fileSystem = context.rootFileSystem
    val root = fileSystem?.workingDirectory
    val relative =
        if (fileSystem != null && root != null) {
            fileSystem
                .resolve(file.path)
                .takeIf { it.isSubPathOf(root) }
                ?.relativeTo(root)
        } else {
            null
        }
    return relative?.invariantSeparatorsPath ?: file.name
}

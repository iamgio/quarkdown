package com.quarkdown.lsp.model

import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceLocation

/**
 * Target location of a go-to-definition request.
 *
 * @param path canonical path to the target file, or `null` when the target lies in the current (unsaved) document
 * @param start inclusive start position of the target declaration
 * @param end exclusive end position of the target declaration
 */
data class DefinitionLocation(
    val path: String?,
    val start: CursorPosition,
    val end: CursorPosition,
) {
    companion object {
        /**
         * Creates a [DefinitionLocation] pointing to the start of the file at [path].
         */
        fun fileStart(path: String): DefinitionLocation =
            DefinitionLocation(
                path = path,
                start = CursorPosition(0, 0),
                end = CursorPosition(0, 0),
            )

        /**
         * Resolves [location] into a [DefinitionLocation], walking outward along its expansion chain
         * until a location in a file or in [analysis]'s source is reached.
         */
        fun fromSourceLocation(
            location: SourceLocation,
            analysis: DocumentAnalysis,
        ): DefinitionLocation? {
            val target =
                location.chain().firstOrNull { it.source is Source.File || it.source === analysis.source }
                    ?: return null
            val resolved = target.resolve()
            val canonicalPath =
                resolved.path?.let { path ->
                    runCatching {
                        analysis.context.fileSystem
                            .resolve(path)
                            .canonical.fullPath
                    }.getOrDefault(path)
                }
            return DefinitionLocation(
                path = canonicalPath,
                start = CursorPosition(resolved.start.line, resolved.start.column),
                end = CursorPosition(resolved.end.line, resolved.end.column),
            )
        }
    }
}

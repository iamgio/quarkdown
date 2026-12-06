package com.quarkdown.core.pipeline.analysis

import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.FileSystem
import com.quarkdown.core.filesystem.defaultFileSystem
import com.quarkdown.core.flavor.MarkdownFlavor
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.packages.InstalledPackageResolver
import com.quarkdown.core.packages.PackageResolver
import com.quarkdown.core.permissions.Permission
import com.quarkdown.core.pipeline.Pipeline
import com.quarkdown.core.pipeline.PipelineOptions
import com.quarkdown.core.pipeline.error.SilentPipelineErrorHandler
import com.quarkdown.core.pipeline.guard.ExecutionGuard
import com.quarkdown.core.source.Source

/**
 * Runs the compiler frontend (up to function call expansion and tree rewriting) in a read-only sandbox
 * without rendering, producing a [DocumentAnalysis] of definitions, scopes, and errors.
 *
 * Each [analyze] call runs in a fresh [MutableContext] with silent error collection, disabled media storage,
 * project-scoped read permissions, and a non-installing [InstalledPackageResolver].
 *
 * @param libraries libraries available to analyzed documents
 * @param fileSystem file system used to resolve included files
 * @param packageResolver resolver for locally installed packages (installations are always refused)
 * @param executionGuard guard entered on every function call and lambda invocation (e.g. cooperative cancellation)
 * @param flavor Markdown flavor used for lexing and parsing
 */
class DocumentAnalyzer(
    private val libraries: Set<Library>,
    private val fileSystem: FileSystem = defaultFileSystem(),
    private val packageResolver: PackageResolver = PackageResolver.Unsupported,
    private val executionGuard: ExecutionGuard = ExecutionGuard.None,
    private val flavor: MarkdownFlavor = QuarkdownFlavor,
) {
    private val options =
        PipelineOptions(
            wrapOutput = false,
            fileSystem = fileSystem,
            enableMediaStorage = false,
            permissions = setOf(Permission.ProjectRead, Permission.NativeContent),
            errorHandler = SilentPipelineErrorHandler,
            packageResolver = InstalledPackageResolver(packageResolver),
            executionGuard = executionGuard,
        )

    /**
     * Analyzes [source] in a fresh context.
     *
     * @param source document source to analyze
     * @param subdocument subdocument identity determining relative path resolution (defaults to [Subdocument.Root])
     * @throws com.quarkdown.core.pipeline.error.PipelineCancelledError if aborted by [executionGuard]
     */
    fun analyze(
        source: Source,
        subdocument: Subdocument = Subdocument.Root,
    ): DocumentAnalysis {
        val pipeline =
            Pipeline(
                context = MutableContext(flavor, subdocument = subdocument),
                options = options,
                libraries = libraries,
            )
        return pipeline.analyze(source)
    }
}

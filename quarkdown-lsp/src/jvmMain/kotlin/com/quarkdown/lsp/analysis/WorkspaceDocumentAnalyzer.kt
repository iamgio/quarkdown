package com.quarkdown.lsp.analysis

import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.DiskFileSystem
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.packages.PackageResolver
import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.pipeline.analysis.DocumentAnalyzer
import com.quarkdown.core.pipeline.guard.ExecutionGuard
import com.quarkdown.core.pipeline.stages.DocumentSetupStage
import com.quarkdown.core.source.Source
import java.io.File
import kotlin.time.Duration

/**
 * Configuration for background dynamic analysis in the language server.
 *
 * @param libraries lazy supplier of host libraries (e.g. the standard library), evaluated once on first analysis
 * @param packageResolver resolver for locally installed packages (installations are always refused)
 * @param debounce delay between edits and the start of analysis
 * @param budget maximum duration of a single analysis run before cancellation
 */
data class AnalysisConfig(
    val libraries: () -> Set<Library>,
    val packageResolver: PackageResolver = PackageResolver.Unsupported,
    val debounce: Duration = DEFAULT_ANALYSIS_DEBOUNCE,
    val budget: Duration = DEFAULT_ANALYSIS_BUDGET,
)

/**
 * Analyzes open workspace documents, resolving relative paths against the file's directory and
 * constraining project-read permissions to the innermost matching workspace root.
 */
class WorkspaceDocumentAnalyzer(
    private val config: AnalysisConfig,
    workspaceRoots: List<File> = emptyList(),
) {
    /**
     * Canonical directories of the open workspace folders.
     */
    @Volatile
    var workspaceRoots: List<File> = workspaceRoots

    private val libraries: Set<Library> by lazy { config.libraries() }

    /**
     * Analyzes [source] under [guard].
     * For [Source.File], relative paths resolve from the file's directory within its workspace root;
     * for non-file sources (e.g. unsaved editor buffers), analysis runs with no workspace file system.
     */
    fun analyze(
        source: Source,
        guard: ExecutionGuard = ExecutionGuard.None,
    ): DocumentAnalysis =
        when (source) {
            is Source.File -> analyzeFile(source, guard)
            is Source.Generated ->
                DocumentAnalyzer(
                    libraries = libraries,
                    packageResolver = config.packageResolver,
                    executionGuard = guard,
                ).analyze(source)
        }

    private fun analyzeFile(
        source: Source.File,
        guard: ExecutionGuard,
    ): DocumentAnalysis {
        val directory = File(source.path).absoluteFile.parentFile.canonicalFile
        val fileSystem = DiskFileSystem(projectRootOf(directory))
        val file = fileSystem.resolve(source.path).canonical
        val subdocument = Subdocument.Resource(file.nameWithoutExtension, file.fullPath, file.parent, source.text)

        return DocumentAnalyzer(
            libraries = libraries,
            fileSystem = fileSystem,
            packageResolver = config.packageResolver,
            executionGuard = guard,
        ).analyze(source, subdocument)
    }

    /**
     * Determines the project root for a file in [directory]: if any ancestor between [directory]
     * and the innermost matching workspace root contains [DocumentSetupStage.SETUP_FILE_NAME],
     * the outermost such directory is treated as the project root (supporting projects nested inside
     * a larger workspace while still loading nested `_setup.qd` chains); otherwise falls back to the
     * workspace root or [directory].
     */
    private fun projectRootOf(directory: File): File {
        val workspaceRoot =
            workspaceRoots
                .filter { directory.startsWith(it) }
                .maxByOrNull { it.path.length }
                ?: return directory

        return generateSequence(directory) { current ->
            current.parentFile?.takeIf { it.startsWith(workspaceRoot) }
        }.lastOrNull { File(it, DocumentSetupStage.SETUP_FILE_NAME).isFile }
            ?: workspaceRoot
    }
}

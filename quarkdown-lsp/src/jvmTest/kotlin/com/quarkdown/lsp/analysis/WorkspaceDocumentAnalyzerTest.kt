package com.quarkdown.lsp.analysis

import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.function.library.LibraryExporter
import com.quarkdown.core.packages.PackageResolver
import com.quarkdown.core.packages.ResolvedPackage
import com.quarkdown.core.source.Source
import com.quarkdown.stdlib.Stdlib
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkspaceDocumentAnalyzerTest {
    private val directory = createTempDirectory().toFile()

    @AfterTest
    fun cleanup() {
        directory.deleteRecursively()
    }

    private fun analyzer(
        packageResolver: PackageResolver = PackageResolver.Unsupported,
        workspaceRoots: List<File> = emptyList(),
        libraries: () -> Set<com.quarkdown.core.function.library.Library> = { LibraryExporter.exportAll(Stdlib) },
    ) = WorkspaceDocumentAnalyzer(AnalysisConfig(libraries, packageResolver), workspaceRoots)

    @Test
    fun `package includes are located through the host's resolver`() {
        val located = mutableListOf<String>()
        val resolver =
            object : PackageResolver {
                override fun locate(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage? = null.also { located += reference }

                override fun install(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage = error("An analysis never installs packages")
            }
        val source = Source.File(File(directory, "main.qd").absolutePath, ".include {@atoms/cv:1.0.0}\n")
        analyzer(packageResolver = resolver).analyze(source)
        assertEquals(listOf("@atoms/cv:1.0.0"), located)
    }

    @Test
    fun `a file in a subfolder of the workspace includes files above it`() {
        File(directory, "main.qd").writeText(".function {shared}\n    x\n")
        val chapters = File(directory, "chapters").apply { mkdirs() }
        val source = Source.File(File(chapters, "a.qd").absolutePath, ".include {../main.qd}\n\n.shared\n")
        val analysis = analyzer(workspaceRoots = listOf(directory.canonicalFile)).analyze(source)
        assertEquals(emptyList(), analysis.errors)
    }

    @Test
    fun `without a workspace, the file's folder is the project`() {
        val chapters = File(directory, "chapters").apply { mkdirs() }
        File(directory, "main.qd").writeText("x")
        val source = Source.File(File(chapters, "a.qd").absolutePath, ".include {../main.qd}\n")
        val analysis = analyzer().analyze(source)
        assertEquals(1, analysis.errors.size)
    }

    @Test
    fun `generated sources without a file path are analyzed`() {
        val text = ".function {greet}\n    name:\n    Hi .name\n\n"
        val analysis = analyzer().analyze(Source.Generated(text))
        assertTrue(analysis.errors.isEmpty())
        assertTrue(analysis.documentFunctionsAt(text.length).any { it.function.name == "greet" })
    }

    @Test
    fun `libraries supplier is evaluated only once across analyses`() {
        var exports = 0
        val analyzer =
            analyzer(
                libraries = {
                    exports++
                    LibraryExporter.exportAll(Stdlib)
                },
            )
        analyzer.analyze(Source.Generated(".sum {1} {2}"))
        analyzer.analyze(Source.Generated(".sum {3} {4}"))
        assertEquals(1, exports)
    }
}

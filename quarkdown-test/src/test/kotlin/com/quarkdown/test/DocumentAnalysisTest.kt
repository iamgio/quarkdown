package com.quarkdown.test

import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.DiskFileSystem
import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.function.library.LibraryExporter
import com.quarkdown.core.packages.PackageResolver
import com.quarkdown.core.packages.ResolvedPackage
import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.pipeline.analysis.DocumentAnalyzer
import com.quarkdown.core.pipeline.error.PipelineCancelledError
import com.quarkdown.core.pipeline.guard.CancellationGuard
import com.quarkdown.core.source.Source
import com.quarkdown.stdlib.Stdlib
import com.quarkdown.test.util.DATA_FOLDER
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import java.io.File
import java.time.Duration
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DocumentAnalysisTest {
    private fun analyze(
        text: String,
        directory: File = File(DATA_FOLDER),
    ): DocumentAnalysis {
        val analyzer = DocumentAnalyzer(LibraryExporter.exportAll(Stdlib), DiskFileSystem(directory))
        return analyzer.analyze(Source.File(File(directory, "main.qd").absolutePath, text))
    }

    @Test
    fun `custom function is callable after its definition, with its parameters`() {
        val text = ".function {greet}\n    name:\n    Hi .name\n"
        val greet = analyze(text).documentFunctionsAt(text.length).single { it.function.name == "greet" }.function
        assertEquals(listOf("name"), greet.parameters.map { it.name })
    }

    @Test
    fun `function from an included file is callable after the include`() {
        val text = ".include {analysis/defs.qd}\n"
        assertTrue(analyze(text).documentFunctionsAt(text.length).any { it.function.name == "inc" })
    }

    @Test
    fun `a package that is not installed is reported, and never installed`() {
        var installed = false
        val resolver =
            object : PackageResolver {
                override fun locate(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage? = null

                override fun install(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage {
                    installed = true
                    throw IllegalStateException("installed")
                }
            }
        val analyzer = DocumentAnalyzer(LibraryExporter.exportAll(Stdlib), DiskFileSystem(File(DATA_FOLDER)), packageResolver = resolver)
        val error =
            analyzer
                .analyze(
                    Source.File(File(DATA_FOLDER, "main.qd").absolutePath, ".include {@atoms/simple-cv:1.0.0}\n"),
                ).errors
                .single()
        assertContains(error.message, "@atoms/simple-cv:1.0.0")
        assertContains(error.message, "not installed")
        assertFalse("--allow" in error.message)
        assertFalse(installed)
    }

    @Test
    fun `a loop with no function calls stops when the analysis is cancelled`() {
        val deadline = System.nanoTime() + 300_000_000
        val analyzer =
            DocumentAnalyzer(
                LibraryExporter.exportAll(Stdlib),
                DiskFileSystem(File(DATA_FOLDER)),
                executionGuard = CancellationGuard { System.nanoTime() > deadline },
            )
        assertTimeoutPreemptively(Duration.ofSeconds(10)) {
            assertFailsWith<PipelineCancelledError> {
                analyzer.analyze(Source.File(File(DATA_FOLDER, "main.qd").absolutePath, ".repeat {100000000}\n    x\n"))
            }
        }
    }

    @Test
    fun `a file in a subfolder can include files above it, within the project`() {
        val project = createTempDirectory().toFile()
        try {
            File(project, "main.qd").writeText(".function {shared}\n    x\n")
            val chapters = File(project, "chapters").apply { mkdirs() }
            val text = ".include {../main.qd}\n\n.shared\n"
            val source = Source.File(File(chapters, "a.qd").absolutePath, text)

            val analysis =
                DocumentAnalyzer(LibraryExporter.exportAll(Stdlib), DiskFileSystem(project))
                    .analyze(source, Subdocument.Resource("a", source.path, DiskFileSystem(chapters).workingDirectory, text))

            assertEquals(emptyList(), analysis.errors)
            assertTrue(analysis.documentFunctionsAt(text.length).any { it.function.name == "shared" })
        } finally {
            project.deleteRecursively()
        }
    }

    @Test
    fun `analysis has no side effects on disk`() {
        val directory = createTempDirectory().toFile()
        try {
            File(directory, "other.qd").writeText("Other")
            val before = directory.walk().map { it.relativeTo(directory).path }.toSet()

            val analysis = analyze("![a](img.png)\n\n[Other](other.qd)\n\n.include {missing.qd}\n", directory)

            assertEquals(before, directory.walk().map { it.relativeTo(directory).path }.toSet())
            assertContains(analysis.errors.single().message, "missing.qd")
        } finally {
            directory.deleteRecursively()
        }
    }
}

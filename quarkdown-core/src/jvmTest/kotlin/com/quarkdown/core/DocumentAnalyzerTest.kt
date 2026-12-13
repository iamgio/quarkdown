package com.quarkdown.core

import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.function.SimpleFunction
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.function.value.NoneValue
import com.quarkdown.core.packages.InstalledPackageResolver
import com.quarkdown.core.packages.PackageResolutionException
import com.quarkdown.core.packages.PackageResolver
import com.quarkdown.core.packages.ResolvedPackage
import com.quarkdown.core.pipeline.analysis.DocumentAnalyzer
import com.quarkdown.core.pipeline.error.PipelineCancelledError
import com.quarkdown.core.pipeline.guard.CancellationGuard
import com.quarkdown.core.pipeline.guard.ExecutionGuard
import com.quarkdown.core.source.Source
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DocumentAnalyzerTest {
    private val library = Library("test", setOf(SimpleFunction("f", emptyList()) { _, _ -> NoneValue }))

    private fun analyzer(guard: ExecutionGuard = ExecutionGuard.None) = DocumentAnalyzer(setOf(library), executionGuard = guard)

    @Test
    fun `analysis collects errors with their location`() {
        val analysis = analyzer().analyze(Source.File("/a.qd", "a\n\n.nonexistent\n"))
        val error = analysis.errors.single()
        assertContains(error.message, "nonexistent")
        assertEquals(3, error.location?.start)
    }

    @Test
    fun `analysis expands calls and never renders`() {
        assertTrue(analyzer().analyze(Source.File("/a.qd", ".f\n")).errors.isEmpty())
    }

    @Test
    fun `analysis stops when cancelled`() {
        assertFailsWith<PipelineCancelledError> {
            analyzer(CancellationGuard { true }).analyze(Source.File("/a.qd", ".f\n"))
        }
    }

    @Test
    fun `installed package resolver refuses both missing locate and direct install`() {
        var installCalled = false
        val delegate =
            object : PackageResolver {
                override fun locate(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage? = null

                override fun install(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage {
                    installCalled = true
                    error("should never be invoked")
                }
            }
        val resolver = InstalledPackageResolver(delegate)
        val root =
            com.quarkdown.core.filesystem
                .defaultFileSystem()
                .resolve(".")

        assertFailsWith<PackageResolutionException> { resolver.locate("@a/b:1.0.0", root) }
        assertFailsWith<PackageResolutionException> { resolver.install("@a/b:1.0.0", root) }
        assertEquals(false, installCalled)
    }
}

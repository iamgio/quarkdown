package com.quarkdown.lsp.diagnostics

import com.quarkdown.core.filesystem.DiskFileSystem
import com.quarkdown.core.function.library.LibraryExporter
import com.quarkdown.core.pipeline.analysis.DocumentAnalyzer
import com.quarkdown.core.source.Source
import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.diagnostics.analysis.AnalysisErrorDiagnosticsSupplier
import com.quarkdown.stdlib.Stdlib
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnalysisErrorDiagnosticsSupplierTest {
    private val directory = createTempDirectory().toFile()
    private val supplier = AnalysisErrorDiagnosticsSupplier()

    @AfterTest
    fun cleanup() {
        directory.deleteRecursively()
    }

    private fun document(text: String): TextDocument {
        val source = Source.File(File(directory, "main.qd").absolutePath, text)
        val analyzer = DocumentAnalyzer(LibraryExporter.exportAll(Stdlib), DiskFileSystem(directory))
        return TextDocument(text, analyzer.analyze(source))
    }

    @Test
    fun `error in the document is reported at the call`() {
        val diagnostic = supplier.getDiagnostics(document(".sum {a} {3}")).single()
        assertEquals(0..12, diagnostic.range)
        assertContains(diagnostic.message, "sum")
    }

    @Test
    fun `error in an included file is reported at the include`() {
        File(directory, "failing.qd").writeText("Text\n\n.sum {a} {3}\n")
        val diagnostic = supplier.getDiagnostics(document("a\n\n.include {failing.qd}\n")).single()
        assertEquals(3..24, diagnostic.range)
        assertContains(diagnostic.message, "failing.qd:3:1")
    }

    @Test
    fun `missing include is reported at the include`() {
        val diagnostic = supplier.getDiagnostics(document(".include {missing.qd}\n")).single()
        assertEquals(0, diagnostic.range.first)
        assertContains(diagnostic.message, "missing.qd")
    }

    @Test
    fun `errors of an older version of the document are not reported`() {
        val old = document("\n\n.sum {a} {3}")
        val newer = TextDocument(".sum {a} {3}", old.analysis)
        assertTrue(supplier.getDiagnostics(newer).isEmpty())
    }

    @Test
    fun `no analysis, no diagnostics`() {
        assertTrue(supplier.getDiagnostics(TextDocument(".sum {a} {3}")).isEmpty())
    }
}

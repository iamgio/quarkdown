package com.quarkdown.lsp.catalogue

import com.quarkdown.core.filesystem.DiskFileSystem
import com.quarkdown.core.function.library.LibraryExporter
import com.quarkdown.core.pipeline.analysis.DocumentAnalyzer
import com.quarkdown.core.source.Source
import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.DocumentedFunction
import com.quarkdown.quarkdoc.reader.DocsFunction
import com.quarkdown.stdlib.Stdlib
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AnalysisFunctionCatalogueTest {
    private val directory = createTempDirectory().toFile()
    private val catalogue = AnalysisFunctionCatalogue()

    @AfterTest
    fun cleanup() {
        directory.deleteRecursively()
    }

    private fun document(
        text: String,
        fileName: String = "main.qd",
    ): TextDocument {
        val source = Source.File(File(directory, fileName).absolutePath, text)
        val analyzer = DocumentAnalyzer(LibraryExporter.exportAll(Stdlib), DiskFileSystem(directory))
        return TextDocument(text, analyzer.analyze(source))
    }

    private fun TextDocument.namesAt(offset: Int) = catalogue.functionsAt(this, offset).map { it.name }.toList()

    private fun TextDocument.originOf(
        name: String,
        offset: Int,
    ) = catalogue.functionsAt(this, offset).single { it.name == name }.moduleName

    @Test
    fun `function is offered after its definition, not before`() {
        val text = "a\n\n.function {greet}\n    name:\n    x\n\n.gr"
        val document = document(text)
        assertTrue("greet" in catalogue.search(document, text.length, "gr").map { it.name })
        assertFalse("greet" in document.namesAt(0))
    }

    @Test
    fun `function from an include is offered after the include`() {
        File(directory, "defs.qd").writeText(".function {inc}\n    x\n")
        val text = "a\n\n.include {defs.qd}\n\n.in"
        val document = document(text)
        assertTrue("inc" in document.namesAt(text.length))
        assertFalse("inc" in document.namesAt(0))
    }

    @Test
    fun `a custom function is documented by its signature in a code block`() {
        val text = ".function {greet}\n    name:\n    Hi .name\n\n.gr"
        val greet = catalogue.functionsAt(document(text), text.length).single { it.name == "greet" }
        assertEquals("```\n.greet name:{…}\n```", greet.documentationMarkdown)
    }

    @Test
    fun `a custom function shows the file it is declared in`() {
        val text = ".function {greet}\n    name:\n    Hi .name\n\n.gr"
        assertEquals("main.qd", document(text).originOf("greet", text.length))
    }

    @Test
    fun `a function from an include shows the included file`() {
        File(directory, "defs.qd").writeText(".function {inc}\n    x\n")
        val text = ".include {defs.qd}\n\n.in"
        assertEquals("defs.qd", document(text).originOf("inc", text.length))
    }

    @Test
    fun `a function from a nested file shows its path from the project root`() {
        File(directory, "lib/simple-cv").mkdirs()
        File(directory, "lib/simple-cv/main.qd").writeText(".function {cv}\n    x\n")
        val text = ".include {lib/simple-cv/main.qd}\n\n.cv"
        assertEquals("lib/simple-cv/main.qd", document(text).originOf("cv", text.length))
    }

    @Test
    fun `a lambda parameter shows no file`() {
        val text = ".foreach {1..2}\n    item:\n    .it\n"
        assertNull(document(text).originOf("item", text.indexOf(".it") + 3))
    }

    @Test
    fun `redefined function appears once`() {
        val text = ".function {again}\n    x\n\n.function {again}\n    y\n\n.ag"
        assertEquals(1, document(text).namesAt(text.length).count { it == "again" })
    }

    @Test
    fun `parameters are converted`() {
        val text = ".function {greet}\n    name:\n    x\n\n"
        val greet = catalogue.find(document(text), text.length, "greet")!!
        assertEquals(listOf("name" to false), greet.data.parameters.map { it.name to it.isOptional })
    }

    @Test
    fun `parameters are offered inside a function's body`() {
        val text = ".function {greet}\n    name:\n    Hi .na"
        assertTrue("name" in document(text).namesAt(text.length))
    }

    @Test
    fun `parameters are offered on a blank line inside a function's body`() {
        val text = ".function {greet}\n    name:\n    Hi\n\n    "
        assertTrue("name" in document(text).namesAt(text.length))
    }

    @Test
    fun `stale analysis on newer text does not throw`() {
        val old = document(".function {greet}\n    name:\n    x\n\n.greet {a}\n")
        val newer = TextDocument("x", old.analysis)
        assertTrue(catalogue.functionsAt(newer, newer.text.length).toList().isNotEmpty())
    }

    @Test
    fun `visibility holds on a newer version of the document`() {
        val old = document("a\n\n.function {greet}\n    name:\n    x\n\n")
        val text = old.text + ".gr"
        val newer = TextDocument(text, old.analysis)
        assertFalse("greet" in newer.namesAt(0))
        assertTrue("greet" in newer.namesAt(text.length))
    }

    @Test
    fun `conversions are cached independently per open file without thrashing`() {
        val docA = document(".function {alpha}\n    x\n\n", fileName = "a.qd")
        val docB = document(".function {beta}\n    y\n\n", fileName = "b.qd")

        val alphaFirst = catalogue.find(docA, docA.text.length, "alpha")!!
        catalogue.find(docB, docB.text.length, "beta")!!
        val alphaSecond = catalogue.find(docA, docA.text.length, "alpha")!!

        assertSame(alphaFirst, alphaSecond)
    }

    @Test
    fun `withText preserves analysis cache while withAnalysis refreshes it`() {
        val initial = document(".function {alpha}\n    x\n\n")
        val first = catalogue.find(initial, initial.text.length, "alpha")!!
        val edited = initial.withText(initial.text + ".al")
        assertSame(first, catalogue.find(edited, edited.text.length, "alpha")!!)

        val reanalyzed = edited.withAnalysis(document(edited.text).analysis!!)
        assertTrue(catalogue.find(reanalyzed, reanalyzed.text.length, "alpha") !== first)
    }

    @Test
    fun `parameters following an optional inline parameter are marked likely named`() {
        val text = ".function {pick}\n    prefix? value:\n    .value\n\n"
        val pick = catalogue.find(document(text), text.length, "pick")!!
        assertEquals(
            listOf(
                Triple("prefix", true, false),
                Triple("value", false, true),
            ),
            pick.data.parameters.map { Triple(it.name, it.isOptional, it.isLikelyNamed) },
        )
    }

    @Test
    fun `allowStale false ignores stale analysis while still using matching analysis`() {
        val strict = AnalysisFunctionCatalogue(allowStale = false)
        val fresh = document(".function {greet}\n    name:\n    x\n\n")
        assertTrue(strict.find(fresh, fresh.text.length, "greet") != null)

        val stale = fresh.withText(fresh.text + ".greet person:{a}")
        assertNull(strict.find(stale, stale.text.length, "greet"))
    }

    @Test
    fun `withAnalysis preserves the precomputed document cache`() {
        val text = ".sum {1} {2}"
        val initial = TextDocument(text)
        val cached = initial.cache
        val analyzed = initial.withAnalysis(document(text).analysis!!)

        assertSame(cached, analyzed.cache)
    }

    @Test
    fun `composite catalogue keeps the first function of each name and treats Empty as identity`() {
        fun fixed(vararg names: Pair<String, String>) =
            object : FunctionCatalogue {
                override fun functionsAt(
                    document: TextDocument,
                    offset: Int,
                ) = names.asSequence().map { (name, module) -> DocumentedFunction(DocsFunction(name, emptyList(), false), module, null) }
            }
        val first = fixed("a" to "first")
        val second = fixed("a" to "second", "b" to "second")
        assertSame(first, FunctionCatalogue.Empty + first)
        assertSame(first, first + FunctionCatalogue.Empty)

        val composite = first + second
        assertEquals(
            listOf("a" to "first", "b" to "second"),
            composite.functionsAt(TextDocument(""), 0).map { it.name to it.moduleName }.toList(),
        )
        assertEquals("first", composite.find(TextDocument(""), 0, "a")?.moduleName)
        assertEquals("second", composite.find(TextDocument(""), 0, "b")?.moduleName)
    }
}

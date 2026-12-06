package com.quarkdown.test

import com.quarkdown.core.filesystem.DiskFileSystem
import com.quarkdown.core.function.SimpleFunction
import com.quarkdown.core.function.filterBindable
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.function.library.LibraryExporter
import com.quarkdown.core.function.value.NoneValue
import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.pipeline.analysis.DocumentAnalyzer
import com.quarkdown.core.source.Source
import com.quarkdown.stdlib.Stdlib
import com.quarkdown.test.util.DATA_FOLDER
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScopeLookupTest {
    private fun analyze(text: String): DocumentAnalysis {
        val analyzer = DocumentAnalyzer(LibraryExporter.exportAll(Stdlib), DiskFileSystem(File(DATA_FOLDER)))
        return analyzer.analyze(Source.File(File(DATA_FOLDER, "main.qd").absolutePath, text))
    }

    private fun namesAt(marked: String): Set<String> {
        val offset = marked.indexOf('|')
        val analysis = analyze(marked.removeRange(offset, offset + 1))
        return analysis.functionsAt(offset).map { it.function.name }.toSet()
    }

    @Test
    fun `function defined above is offered`() {
        assertTrue("greet" in namesAt(".function {greet}\n    x\n\n.greet\n\n|"))
    }

    @Test
    fun `function defined below is not offered`() {
        assertFalse("greet" in namesAt(".sum {1} {2}\n\n|\n\n.function {greet}\n    x\n\n.greet\n"))
    }

    @Test
    fun `stdlib functions are offered`() {
        assertTrue("sum" in namesAt(".sum {1} {2}\n\n|"))
    }

    @Test
    fun `parameters are offered in a called function's body`() {
        assertTrue("name" in namesAt(".function {greet}\n    name:\n    Hi .name|\n\n.greet {A}\n"))
    }

    @Test
    fun `the loop variable is offered in a foreach body`() {
        assertTrue("item" in namesAt(".foreach {1..3}\n    item:\n    .item|\n"))
    }

    @Test
    fun `super is offered in an extend body, with the extended function's parameters`() {
        val text = ".extend {uppercase}\n    .super|\n\n.uppercase {a}\n"
        val offset = text.indexOf('|')
        val functions = analyze(text.removeRange(offset, offset + 1)).functionsAt(offset).map { it.function }
        val superFunction = functions.single { it.name == "super" }
        val uppercase = functions.single { it.name == "uppercase" }
        assertEquals(uppercase.parameters.filterBindable().map { it.name }, superFunction.parameters.map { it.name })
    }

    @Test
    fun `super is offered in an extend body that never runs`() {
        val names = namesAt(".extend {uppercase}\n    .su|\n")
        assertTrue("super" in names)
        assertTrue("string" in names)
    }

    @Test
    fun `extended function parameters are offered in an extend where condition that never runs`() {
        val names = namesAt(".extend {uppercase} where:{.st|}\n    .super\n")
        assertTrue("string" in names)
    }

    @Test
    fun `parameters are offered in a function that is never called`() {
        assertTrue("name" in namesAt(".function {greet}\n    name:\n    Hi|\n"))
    }

    @Test
    fun `a loop variable is offered two levels inside a branch that never runs`() {
        assertTrue("item" in namesAt(".if {no}\n    .foreach {1..3}\n        item:\n        .item|\n"))
    }

    @Test
    fun `a function defined earlier in the same body is offered`() {
        assertTrue("inner" in namesAt(".if {yes}\n    .function {inner}\n        x\n\n    .in|\n"))
    }

    @Test
    fun `a local variable is offered on plain text inside an executed body with no trailing calls`() {
        assertTrue("local" in namesAt(".if {yes}\n    .var {local} {1}\n    Hello |\n"))
    }

    @Test
    fun `a blank line inside a body is in its scope`() {
        assertTrue("name" in namesAt(".function {greet}\n    name:\n    x\n\n    |\n"))
    }

    @Test
    fun `a blank line after a body, at top level, is not in its scope`() {
        assertFalse("name" in namesAt(".function {greet}\n    name:\n    x\n\n|"))
    }

    @Test
    fun `a variable reassigned below is offered above the reassignment`() {
        assertTrue("x" in namesAt(".var {x} {1}\n\n|\n\n.x {2}\n"))
    }

    @Test
    fun `looking up a body that never runs runs no function and does not mutate source locations`() {
        var ticks = 0
        val counter = Library("counter", setOf(SimpleFunction("tick", emptyList()) { _, _ -> NoneValue.also { ticks++ } }))
        val analyzer =
            DocumentAnalyzer(
                LibraryExporter.exportAll(Stdlib) + counter,
                DiskFileSystem(File(DATA_FOLDER)),
            )
        val text = ".tick\n\n.if {no}\n    .tick\n    .foreach {1..3}\n        item:\n        .tick\n"
        val analysis = analyzer.analyze(Source.File(File(DATA_FOLDER, "main.qd").absolutePath, text))
        val locationsBefore =
            analysis.context.attributes.sourceLocations
                .locatedIn(analysis.source)
                .size
        assertTrue("item" in analysis.functionsAt(text.lastIndexOf(".tick")).map { it.function.name })
        assertEquals(1, ticks)
        assertEquals(
            locationsBefore,
            analysis.context.attributes.sourceLocations
                .locatedIn(analysis.source)
                .size,
        )
    }
}

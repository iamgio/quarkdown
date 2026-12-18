package com.quarkdown.core

import com.quarkdown.core.context.FunctionScope
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.SharedContext
import com.quarkdown.core.context.SubdocumentContext
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.function.SimpleFunction
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.function.value.NoneValue
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.SourceLocation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * Tests for [FunctionScope], the functions a context can call.
 */
class FunctionScopeTest {
    private fun library(
        name: String,
        vararg functions: String,
    ) = Library(name, functions.map { SimpleFunction(it, emptyList()) { _, _ -> NoneValue } }.toSet())

    private fun location(start: Int): SourceLocation {
        val input = SourceInput.of(Source.Generated("0123456789"))
        return SourceLocation(input, start, start + 1, expandedFrom = null)
    }

    @Test
    fun `later libraries shadow earlier ones`() {
        val context = MutableContext(QuarkdownFlavor)
        val first = library("first", "f")
        val second = library("second", "f")
        context.loadLibrary(first)
        context.loadLibrary(second)
        assertSame(second.functions.single(), context.functionScope.find("f"))
        assertSame(second.functions.single(), context.getFunctionByName("f"))
        val functions = context.functionScope.functions.map { it.function }
        assertEquals(listOf(second, first).map { it.functions.single() }, functions.toList())
    }

    @Test
    fun `a subdocument sees its own functions, then its parent's`() {
        val parent = MutableContext(QuarkdownFlavor)
        parent.loadLibrary(library("parent", "f", "g"))
        val child = SubdocumentContext(parent, Subdocument.Root)
        val own = library("child", "f")
        child.loadLibrary(own)
        assertSame(own.functions.single(), child.getFunctionByName("f"))
        assertSame(parent.getFunctionByName("g"), child.getFunctionByName("g"))
        val names = child.functionScope.functions.map { it.function.name }
        assertEquals(listOf("f", "f", "g"), names.toList())
        assertNull(parent.functionScope.find("missing"))
    }

    @Test
    fun `a shared context shares its parent's scope`() {
        val parent = MutableContext(QuarkdownFlavor)
        val child = SharedContext(parent)
        child.loadLibrary(library("child", "f"))
        assertSame(parent.functionScope, child.functionScope)
        assertSame(child.getFunctionByName("f"), parent.getFunctionByName("f"))
    }

    @Test
    fun `a function knows where it was declared`() {
        val scope = FunctionScope()
        val declaration = location(3)
        scope.add(library("declared", "f"), declaration)
        scope.add(library("native", "g"))
        assertEquals(mapOf("g" to null, "f" to declaration), scope.functions.associate { it.function.name to it.declaredAt })
    }

    @Test
    fun `replacing a removed library keeps its first declaration`() {
        val scope = FunctionScope()
        val first = location(1)
        scope.add(library("v", "x"), first)
        scope.remove { it.name == "v" }
        scope.add(library("v", "x"), location(5))
        assertEquals(listOf(first), scope.functions.map { it.declaredAt }.toList())
    }

    @Test
    fun `overwriting a function without removal keeps each declaration's own location`() {
        val scope = FunctionScope()
        val first = location(1)
        val second = location(5)
        scope.add(library("__func__greet", "greet"), first)
        scope.add(library("__func__greet", "greet"), second)
        assertEquals(listOf(second, first), scope.functions.map { it.declaredAt }.toList())
    }

    @Test
    fun `including another scope copies its own functions and their declarations`() {
        val other = FunctionScope()
        val declaration = location(2)
        other.add(library("other", "f"), declaration)
        val scope = FunctionScope()
        scope.include(other)
        assertEquals(listOf(declaration), scope.functions.map { it.declaredAt }.toList())
        assertEquals(listOf("other"), scope.libraries.map { it.name })
    }

    @Test
    fun `member locations override library location and preserve parameter markers`() {
        val scope = FunctionScope()
        val locA = location(1)
        val locB = location(4)
        scope.add(
            library("__lambda-parameters__", "a", "b", "super"),
            memberLocations = mapOf("a" to locA, "b" to locB),
            parameterNames = setOf("a", "b"),
        )

        val byName = scope.functions.associateBy { it.function.name }
        assertEquals(locA, byName["a"]?.declaredAt)
        assertEquals(true, byName["a"]?.isParameter)
        assertEquals(locB, byName["b"]?.declaredAt)
        assertEquals(true, byName["b"]?.isParameter)
        assertNull(byName["super"]?.declaredAt)
        assertEquals(false, byName["super"]?.isParameter)

        val copied = FunctionScope().apply { include(scope) }
        assertEquals(locB, copied.functions.first { it.function.name == "b" }.declaredAt)
        assertEquals(true, copied.functions.first { it.function.name == "b" }.isParameter)
    }
}

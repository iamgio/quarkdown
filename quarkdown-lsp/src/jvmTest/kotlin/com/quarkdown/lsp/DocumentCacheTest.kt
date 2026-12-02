package com.quarkdown.lsp

import com.quarkdown.lsp.cache.DocumentCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Tests for document caching functionality, particularly for function calls.
 */
class DocumentCacheTest {
    @Test
    fun `compute creates cache with function calls`() {
        val text = ".function {arg}"
        val cache = DocumentCache.compute(TextDocument(text))

        assertNotNull(cache)
        assertTrue(cache.functionCalls.isNotEmpty())
        assertEquals(1, cache.functionCalls.size)

        val functionCall = cache.functionCalls.first()
        assertEquals(0..text.length, functionCall.range)
        assertTrue(functionCall.tokens.any { it.lexeme == "function" })
    }

    @Test
    fun `compute handles multiple function calls`() {
        val text = ".function1 {arg1} .function2 {arg2}"
        val cache = DocumentCache.compute(TextDocument(text))

        assertEquals(2, cache.functionCalls.size)

        val function1 = cache.functionCalls.first()
        val function2 = cache.functionCalls.last()

        assertTrue(function1.tokens.any { it.lexeme == "function1" })
        assertTrue(function2.tokens.any { it.lexeme == "function2" })
    }

    @Test
    fun `compute handles nested function calls`() {
        val text = ".outer {.inner {arg}}"
        val cache = DocumentCache.compute(TextDocument(text))

        assertTrue(cache.functionCalls.size >= 2)

        // Find the outer and inner function calls
        val outerCall =
            cache.functionCalls.find { call ->
                call.tokens.any { it.lexeme == "outer" }
            }
        val innerCall =
            cache.functionCalls.find { call ->
                call.tokens.any { it.lexeme == "inner" }
            }

        assertNotNull(outerCall)
        assertNotNull(innerCall)

        // Verify the inner call is within the range of the outer call
        assertTrue(innerCall.range.first >= outerCall.range.first)
        assertTrue(innerCall.range.last <= outerCall.range.last)
    }

    @Test
    fun `cache is computed once and reused`() {
        val doc = TextDocument(".function {arg}")
        assertSame(doc.cache, doc.cache)
    }

    @Test
    fun `cache reflects the document's own text`() {
        val doc = TextDocument(".function {arg}")
        assertEquals(1, doc.cache.functionCalls.size)
    }

    @Test
    fun `snapshots of different text have independent caches`() {
        val old = TextDocument(".old {arg}")
        val new = TextDocument(".new {arg} .other")

        // Reading the old snapshot's cache after a newer one exists must not affect the newer one.
        assertTrue(
            old.cache.functionCalls
                .single()
                .tokens
                .any { it.lexeme == "old" },
        )
        assertEquals(2, new.cache.functionCalls.size)
        assertNotSame(old.cache, new.cache)
    }
}

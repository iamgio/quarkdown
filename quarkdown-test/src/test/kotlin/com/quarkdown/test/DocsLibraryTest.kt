package com.quarkdown.test

import com.quarkdown.core.function.error.FunctionCallRuntimeException
import com.quarkdown.test.util.execute
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

/**
 * Tests for the deprecated `docs` library.
 */
class DocsLibraryTest {
    @Test
    fun `docs library emits a deprecation error`() {
        val error =
            assertFailsWith<FunctionCallRuntimeException> {
                execute(
                    ".include {docs}",
                    loadableLibraries = setOf("docs"),
                ) {}
            }
        assertContains(error.message.orEmpty(), "deprecated")
        assertContains(error.message.orEmpty(), ".doctype {docs}")
        assertContains(error.message.orEmpty(), ".include {docs}")
    }
}

package com.quarkdown.core

import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.SharedContext
import com.quarkdown.core.context.SubdocumentContext
import com.quarkdown.core.document.DocumentInfo
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.VirtualFileSystem
import com.quarkdown.core.function.SimpleFunction
import com.quarkdown.core.function.value.NoneValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.data.LambdaParameter
import com.quarkdown.core.function.value.data.LambdaSource
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LambdaForkTest {
    private val context = MutableContext()

    private fun function(name: String) = SimpleFunction(name, emptyList()) { _, _ -> NoneValue }

    @Test
    fun `fork registers explicit parameters and additional functions`() {
        val extra = function("super")
        val lambda = Lambda(context, listOf(LambdaParameter("item"))) { _, _ -> NoneValue }
        val fork = lambda.fork(additionalFunctions = setOf(extra))
        assertNotNull(fork.getFunctionByName("item"))
        assertSame(extra, fork.getFunctionByName("super"))
    }

    @Test
    fun `declared scope is upgraded when the lambda later executes`() {
        val source = Source.Generated("item:\n    .item")
        val input = SourceInput.of(source)
        val declaredSuper = function("super")
        val runtimeSuper = function("super")
        lateinit var invokedContext: Context

        val lambda =
            Lambda(context, listOf(LambdaParameter("item")), source = LambdaSource(input, input)) { _, fork ->
                invokedContext = fork
                NoneValue
            }

        lambda.recordDeclaredScope(additionalFunctions = setOf(declaredSuper))
        val declared = context.attributes.sourceScopes.innermostAt(source, 0)
        assertNotNull(declared)
        assertFalse(declared.isExecuted)
        assertSame(declaredSuper, declared.context.getFunctionByName("super"))

        lambda.invokeDynamic(listOf(StringValue("a")), additionalFunctions = setOf(runtimeSuper))
        val executed = context.attributes.sourceScopes.innermostAt(source, 0)
        assertNotNull(executed)
        assertTrue(executed.isExecuted)
        assertSame(invokedContext, executed.context)
        assertSame(runtimeSuper, executed.context.getFunctionByName("super"))
        assertEquals(
            1,
            context.attributes.sourceScopes
                .scopesIn(source)
                .size,
        )
    }

    @Test
    fun `repeated executions coalesce into a single recorded scope entry`() {
        val source = Source.Generated("body")
        val input = SourceInput.of(source)
        val lambda = Lambda(context, source = LambdaSource(input, input)) { _, _ -> NoneValue }

        repeat(10) { lambda.invokeDynamic(emptyList()) }

        assertEquals(
            1,
            context.attributes.sourceScopes
                .scopesIn(source)
                .size,
        )
    }

    @Test
    fun `cross-subdocument fork uses calling subdocument document state`() {
        val rootContext = MutableContext().apply { documentInfo = DocumentInfo(name = "Root") }
        val sub = Subdocument.Resource(name = "page", path = "/page.qd", content = "")
        val subContext = SubdocumentContext(rootContext, sub).apply { documentInfo = documentInfo.copy(name = "Page") }

        val lambda = Lambda(rootContext) { _, _ -> NoneValue }
        val fork = lambda.fork(callingContext = subContext)

        assertEquals(sub, fork.subdocument)
        assertEquals("Page", fork.documentInfo.name)
        assertSame(subContext.attributes, fork.attributes)
        assertSame(subContext.mediaStorage, fork.mediaStorage)
    }

    @Test
    fun `fork preserves declaration filesystem while using calling document state`() {
        val rootFs = VirtualFileSystem("/project")
        val libFs = rootFs.branch(rootFs.resolve("lib"))
        val rootContext = MutableContext().apply { documentInfo = DocumentInfo(name = "Root") }
        val libContext = SharedContext(rootContext, fileSystem = libFs)
        val sub = Subdocument.Resource(name = "page", path = "/project/page.qd", content = "")
        val subContext =
            SubdocumentContext(rootContext, sub, _fileSystem = rootFs).apply {
                documentInfo = documentInfo.copy(name = "Page")
            }

        val lambda = Lambda(libContext) { _, _ -> NoneValue }
        val fork = lambda.fork(callingContext = subContext)

        assertSame(libFs, fork.fileSystem)
        assertEquals("Page", fork.documentInfo.name)
    }
}

package com.quarkdown.core.pipeline

import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.function.value.NoneValue
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.pipeline.error.PipelineCancelledError
import com.quarkdown.core.pipeline.error.PipelineException
import com.quarkdown.core.pipeline.guard.CancellationGuard
import com.quarkdown.core.pipeline.guard.DepthGuard
import com.quarkdown.core.pipeline.guard.ExecutionGuard
import com.quarkdown.core.pipeline.guard.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class ExecutionGuardTest {
    @Test
    fun `lambda invocations do not count toward the depth limit`() {
        var remaining = 600
        lateinit var lambda: Lambda
        lambda = Lambda(MutableContext()) { _, _ -> if (--remaining > 0) lambda.invokeDynamic(emptyList()) else NoneValue }
        lambda.invokeDynamic(emptyList())
        assertEquals(0, remaining)
    }

    @Test
    fun `a cancelled guard refuses to enter`() {
        var cancelled = false
        val guard = CancellationGuard { cancelled }
        assertEquals(1, guard.enter { 1 })
        cancelled = true
        assertFailsWith<PipelineCancelledError> { guard.enter { 1 } }
    }

    @Test
    fun `depth is released after leaving`() {
        val guard = DepthGuard(maxDepth = 2)
        repeat(5) { guard.enter { guard.enter { } } }
        assertFailsWith<PipelineException> { guard.enter { guard.enter { guard.enter { } } } }
    }

    @Test
    fun `combined guards apply both`() {
        var cancelled = false
        val guard = DepthGuard(maxDepth = 1) + CancellationGuard { cancelled }
        assertFailsWith<PipelineException> { guard.enter { guard.enter { } } }
        cancelled = true
        assertFailsWith<PipelineCancelledError> { guard.enter { } }
    }

    @Test
    fun `none guard is identity under composition`() {
        val guard = DepthGuard(maxDepth = 2)
        assertSame(guard, ExecutionGuard.None + guard)
        assertSame(guard, guard + ExecutionGuard.None)
        assertEquals(42, ExecutionGuard.None.enter { 42 })
    }

    @Test
    fun `context options expose and share execution guards with forks`() {
        var cancelled = false
        val context = MutableContext()
        context.options.addExecutionGuard(CancellationGuard { cancelled })

        val fork = context.fork()
        assertSame(context.options.functionCallGuard, fork.options.functionCallGuard)
        assertSame(context.options.lambdaGuard, fork.options.lambdaGuard)

        cancelled = true
        val lambda = Lambda(fork) { _, _ -> NoneValue }
        assertFailsWith<PipelineCancelledError> { lambda.invokeDynamic(emptyList()) }
    }
}

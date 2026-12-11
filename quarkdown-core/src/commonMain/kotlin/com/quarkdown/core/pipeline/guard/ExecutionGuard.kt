package com.quarkdown.core.pipeline.guard

/**
 * Strategy that guards execution of document code (such as function calls or lambda invocations)
 * by checking or tracking a condition on every entry.
 *
 * Independent guards compose via [plus], with [None] as the identity element.
 *
 * @see DepthGuard
 * @see CancellationGuard
 */
interface ExecutionGuard {
    /**
     * Runs [block] under this guard.
     * @throws Throwable if the guard refuses execution
     */
    fun <T> enter(block: () -> T): T

    /**
     * No-op guard that always permits execution.
     */
    data object None : ExecutionGuard {
        override fun <T> enter(block: () -> T): T = block()
    }
}

/**
 * Composes two guards so that [this] runs outside [other].
 * Short-circuits when either operand is [ExecutionGuard.None].
 */
operator fun ExecutionGuard.plus(other: ExecutionGuard): ExecutionGuard =
    when {
        this === ExecutionGuard.None -> other
        other === ExecutionGuard.None -> this
        else -> CompositeExecutionGuard(this, other)
    }

private class CompositeExecutionGuard(
    private val outer: ExecutionGuard,
    private val inner: ExecutionGuard,
) : ExecutionGuard {
    override fun <T> enter(block: () -> T): T = outer.enter { inner.enter(block) }
}

internal object DetachedGuards {
    val functionCall: ExecutionGuard = DepthGuard()
}

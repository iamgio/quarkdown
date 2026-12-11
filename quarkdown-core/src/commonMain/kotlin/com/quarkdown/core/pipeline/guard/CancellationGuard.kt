package com.quarkdown.core.pipeline.guard

import com.quarkdown.core.pipeline.error.PipelineCancelledError

/**
 * [ExecutionGuard] that aborts execution with [PipelineCancelledError] once [isCancelled] returns `true`.
 */
class CancellationGuard(
    private val isCancelled: () -> Boolean,
) : ExecutionGuard {
    override fun <T> enter(block: () -> T): T {
        if (isCancelled()) throw PipelineCancelledError()
        return block()
    }
}

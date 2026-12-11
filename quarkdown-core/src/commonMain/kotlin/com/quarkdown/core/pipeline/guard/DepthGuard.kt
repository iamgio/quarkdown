package com.quarkdown.core.pipeline.guard

import com.quarkdown.core.RUNTIME_ERROR_EXIT_CODE
import com.quarkdown.core.pipeline.error.PipelineException
import com.quarkdown.core.util.ScopedCounter

private const val DEFAULT_MAX_DEPTH = 512

/**
 * [ExecutionGuard] that prevents infinite recursion by capping call nesting at [maxDepth].
 */
class DepthGuard(
    private val maxDepth: Int = DEFAULT_MAX_DEPTH,
) : ExecutionGuard {
    private val depth =
        ScopedCounter(maxDepth) {
            throw PipelineException(
                "Maximum function call depth ($maxDepth) exceeded. " +
                    "This is likely caused by infinite recursion in a function call.",
                RUNTIME_ERROR_EXIT_CODE,
            )
        }

    override fun <T> enter(block: () -> T): T = depth.incrementScoped(block)
}

/**
 * [PipelineException] wrapping a [StackOverflowError] during function call expansion,
 * which can trigger before [DepthGuard]'s limit on platforms with smaller thread stacks.
 */
internal val stackOverflowPipelineException: PipelineException
    get() =
        PipelineException(
            "Stack overflow during function call expansion. " +
                "This is likely caused by infinite recursion in a function call.",
            RUNTIME_ERROR_EXIT_CODE,
        )

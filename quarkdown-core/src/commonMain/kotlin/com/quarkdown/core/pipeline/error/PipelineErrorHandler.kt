package com.quarkdown.core.pipeline.error

import com.quarkdown.core.function.Function
import com.quarkdown.core.source.SourceLocation

/**
 * Strategy used to handle errors that may occur across the pipeline.
 */
interface PipelineErrorHandler {
    /**
     * Handles an exception thrown during any stage of the pipeline.
     * @param error exception to handle
     * @param sourceFunction function that threw the error, if it was thrown inside a function call
     * @param location where the code that caused the error was written, if known
     * @param action additional custom error handler
     * @see BasePipelineErrorHandler
     * @see StrictPipelineErrorHandler
     * @return the result of the action
     */
    fun <T> handle(
        error: Throwable,
        sourceFunction: Function<*>?,
        location: SourceLocation?,
        action: () -> T,
    ): T
}

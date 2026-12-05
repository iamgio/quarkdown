package com.quarkdown.core.pipeline.error

import com.quarkdown.core.function.Function
import com.quarkdown.core.log.Log
import com.quarkdown.core.source.SourceLocation

/**
 * Simple pipeline error handler that logs the error message.
 */
class BasePipelineErrorHandler : PipelineErrorHandler {
    override fun <T> handle(
        error: Throwable,
        sourceFunction: Function<*>?,
        location: SourceLocation?,
        action: () -> T,
    ): T {
        val message = error.message ?: "Unknown error"
        Log.error(
            location
                ?.stackTrace()
                .orEmpty()
                .joinToString(separator = "") { "\n    at $it" }
                .let { message + it },
        )
        return action()
    }
}

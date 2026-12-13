package com.quarkdown.core.pipeline.error

import com.quarkdown.core.function.Function
import com.quarkdown.core.source.SourceLocation

/**
 * [PipelineErrorHandler] that neither logs nor rethrows, leaving errors recorded on their AST nodes.
 */
object SilentPipelineErrorHandler : PipelineErrorHandler {
    override fun <T> handle(
        error: Throwable,
        sourceFunction: Function<*>?,
        location: SourceLocation?,
        action: () -> T,
    ): T = action()
}

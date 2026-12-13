package com.quarkdown.core.ast.attributes.error

import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.dsl.buildInline
import com.quarkdown.core.ast.quarkdown.block.Box
import com.quarkdown.core.function.error.FunctionException
import com.quarkdown.core.pipeline.error.PipelineErrorHandler
import com.quarkdown.core.pipeline.error.PipelineException
import com.quarkdown.core.source.SourceLocation

/**
 * Converts [this] exception to a renderable [Node], and performs the error handling provided by the [errorHandler] strategy.
 * @param errorHandler strategy to handle the error
 * @param location where the code that caused the error was written, if known
 * @return [this] exception as a renderable [Node]
 */
fun Throwable.asNode(
    errorHandler: PipelineErrorHandler,
    location: SourceLocation? = null,
): Node {
    // The function that the error originated from, if any.
    val sourceFunction = (this as? FunctionException)?.function

    return errorHandler.handle(this, sourceFunction, location) {
        Box.error(
            message =
                when (this) {
                    is PipelineException -> this.richMessage
                    else -> buildInline { text(message ?: this::class.simpleName ?: "Unknown error") }
                },
            title = sourceFunction?.name,
            sourceText = location?.readableText?.trim(),
            stackTrace = location?.stackTrace().orEmpty(),
        )
    }
}

/**
 * @return this error as a renderable [Node], handled by its [NodeError.handler]
 *         and reported at its [NodeError.reportedLocation]
 */
fun NodeError.asNode(): Node = throwable.asNode(handler, reportedLocation)

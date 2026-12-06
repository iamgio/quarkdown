package com.quarkdown.core.ast.attributes.error

import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.dsl.buildInline
import com.quarkdown.core.ast.quarkdown.block.Box
import com.quarkdown.core.context.locationOf
import com.quarkdown.core.function.call.FunctionCall
import com.quarkdown.core.function.error.FunctionException
import com.quarkdown.core.function.error.InvalidFunctionCallException
import com.quarkdown.core.pipeline.error.PipelineErrorHandler
import com.quarkdown.core.pipeline.error.PipelineException
import com.quarkdown.core.source.SourceLocation

/**
 * Converts [this] exception to a renderable [Node], and performs the error handling provided by the [errorHandler] strategy.
 * @param errorHandler strategy to handle the error
 * @param fallbackLocation where the node holding the error was written, used if the error does not tell where it comes from
 * @return [this] exception as a renderable [Node]
 */
fun Throwable.asNode(
    errorHandler: PipelineErrorHandler,
    fallbackLocation: SourceLocation? = null,
): Node {
    // The function that the error originated from, if any.
    val sourceFunction = (this as? FunctionException)?.function

    // Where the failing call was written: the call the error is about, which may be nested in the node's own call.
    val location = (this as? InvalidFunctionCallException)?.call?.location ?: fallbackLocation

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
 * Where this function call was written, if known.
 */
private val FunctionCall<*>.location: SourceLocation?
    get() = sourceNode?.let { context?.locationOf(it) }

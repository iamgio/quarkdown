package com.quarkdown.core.ast.attributes.error

import com.quarkdown.core.function.error.InvalidFunctionCallException
import com.quarkdown.core.pipeline.error.PipelineErrorHandler
import com.quarkdown.core.source.SourceLocation

/**
 * An error that occurred while processing an [ErrorCapableNode].
 * @param throwable the error
 * @param handler strategy to handle the error with, when the node is rendered
 * @param location where the node was written, if known. It is reported when [throwable] itself
 *                 does not tell where it comes from
 */
data class NodeError(
    val throwable: Throwable,
    val handler: PipelineErrorHandler,
    val location: SourceLocation? = null,
) {
    /**
     * Where the error comes from: the location of the failing function call the error is about,
     * which may be nested in the node's own call, or else [location].
     */
    val reportedLocation: SourceLocation?
        get() = (throwable as? InvalidFunctionCallException)?.call?.location ?: location
}

package com.quarkdown.core.ast.attributes.error

import com.quarkdown.core.ast.NestableNode
import com.quarkdown.core.ast.Node
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.errorHandler
import com.quarkdown.core.context.locationOf
import com.quarkdown.core.util.node.flattenedChildren
import com.quarkdown.core.visitor.node.NodeVisitor

/**
 * A [Node] that can hold an error which occurred during its processing (e.g. function call expansion).
 * When an error is present, [accept] accepts the error as a node (via [asNode]) instead of the node itself,
 * allowing graceful inline error reporting in the output document.
 */
interface ErrorCapableNode : Node {
    /**
     * The error that occurred during processing, with the strategy to handle it and where this node was written.
     * If `null`, no error occurred and the node is rendered normally via [acceptOnSuccess].
     */
    var error: NodeError?

    /**
     * Visits this node with the given [visitor] when no error is present.
     * @param visitor the visitor to accept
     * @return the result of visiting this node
     */
    fun <T> acceptOnSuccess(visitor: NodeVisitor<T>): T

    /**
     * Accepts the error as a node if an error is present, otherwise accepts this node normally via [acceptOnSuccess].
     * @param visitor the visitor to accept
     * @return the result of visiting the error node or this node
     */
    override fun <T> accept(visitor: NodeVisitor<T>): T =
        error
            ?.asNode()
            ?.accept(visitor)
            ?: acceptOnSuccess(visitor)
}

/**
 * Sets the given [throwable] as the error of this node, with the error handler from [context]
 * and the location of this node.
 * @param throwable the error to set
 * @param context context to retrieve the error handler from
 */
fun ErrorCapableNode.setError(
    throwable: Throwable,
    context: Context,
) {
    error = NodeError(throwable, context.errorHandler ?: throw throwable, context.locationOf(this))
}

/**
 * @return all [NodeError]s attached to this node and its descendants
 */
fun NestableNode.findErrors(): Sequence<NodeError> =
    (sequenceOf(this) + flattenedChildren())
        .filterIsInstance<ErrorCapableNode>()
        .mapNotNull { it.error }

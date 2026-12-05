package com.quarkdown.core.ast.quarkdown

import com.quarkdown.core.ast.NestableNode
import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.attributes.error.ErrorCapableNode
import com.quarkdown.core.ast.attributes.error.NodeError
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.locationOf
import com.quarkdown.core.function.call.FunctionCallArgument
import com.quarkdown.core.visitor.node.NodeVisitor

/**
 * A call to a function.
 * The call is executed after parsing, and its output is stored in its mutable [children].
 * @param context context this node lies in, which is where symbols will be loaded from upon execution
 * @param name name of the function to call
 * @param arguments arguments to call the function with
 * @param isBlock whether this function call is an isolated block (opposite: inline)
 * @see com.quarkdown.core.context.locationOf for where the call was written
 */
class FunctionCallNode(
    val context: Context,
    val name: String,
    val arguments: List<FunctionCallArgument>,
    val isBlock: Boolean,
) : NestableNode,
    ErrorCapableNode {
    override val children: MutableList<Node> = mutableListOf()

    override var error: NodeError? = null

    override fun <T> acceptOnSuccess(visitor: NodeVisitor<T>): T = visitor.visit(this)
}

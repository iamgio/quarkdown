package com.quarkdown.core.ast

import com.quarkdown.amber.annotations.Diverge
import com.quarkdown.core.ast.attributes.primitive.PrimitiveFunctionBackedNode
import com.quarkdown.core.function.dsl.functionCallArguments
import com.quarkdown.core.visitor.node.NodeVisitor

/**
 * The root of a node tree.
 */
class AstRoot(
    @Diverge override val children: List<Node>,
) : NestableNode,
    PrimitiveFunctionBackedNode {
    override val backingFunctionName: String = "document"

    override fun toFunctionCallArguments() =
        functionCallArguments {
            arg("content", block(children))
        }

    override fun <T> accept(visitor: NodeVisitor<T>) = visitor.visit(this)
}

typealias Document = AstRoot

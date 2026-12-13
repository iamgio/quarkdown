package com.quarkdown.core.parser

import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.attributes.MutableAstAttributes
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.ScopeContext
import com.quarkdown.core.lexer.Token
import com.quarkdown.core.lexer.acceptAll
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.SourceLocation
import com.quarkdown.core.source.SourceLocations
import com.quarkdown.core.util.node.flattenedChildren
import com.quarkdown.core.util.node.group
import com.quarkdown.core.visitor.token.TokenVisitor

/**
 * Parses [tokens] into nodes, recording each node's source location into [locations].
 */
fun MutableContext.parse(
    tokens: Sequence<Token>,
    parser: TokenVisitor<Node> = flavor.parserFactory.newParser(this),
    locations: SourceLocations = attributes.sourceLocations,
): List<Node> = tokens.acceptAll(parser, locations::record).toList()

/**
 * Parses [code] in an isolated forked context without expanding or enqueueing function calls,
 * and without mutating this context's [SourceLocations] (including during recursive block/inline parsing).
 *
 * @return the parsed function calls paired with their source locations, in document order
 */
fun Context.parseLocatedCalls(code: SourceInput): List<Pair<FunctionCallNode, SourceLocation>> {
    val locations = SourceLocations()
    val isolated =
        object : ScopeContext(fork()) {
            override val attributes = MutableAstAttributes(sourceLocations = locations)
        }
    val nodes =
        isolated.lockFunctionCallEnqueuing {
            parse(flavor.lexerFactory.newBlockLexer(code).tokenize())
        }
    return nodes
        .group()
        .flattenedChildren()
        .filterIsInstance<FunctionCallNode>()
        .mapNotNull { call -> locations[call]?.let { call to it } }
        .toList()
}

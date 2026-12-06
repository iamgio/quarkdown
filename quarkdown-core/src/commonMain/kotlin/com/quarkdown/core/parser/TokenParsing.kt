package com.quarkdown.core.parser

import com.quarkdown.core.ast.Node
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.lexer.Token
import com.quarkdown.core.lexer.acceptAll
import com.quarkdown.core.visitor.token.TokenVisitor

/**
 * Parses [tokens] into nodes, recording where each node was written.
 * @param tokens tokens to parse
 * @param parser parser to visit each token with
 * @return the parsed nodes, in order
 * @see com.quarkdown.core.source.SourceLocations.record
 */
fun MutableContext.parse(
    tokens: Sequence<Token>,
    parser: TokenVisitor<Node> = flavor.parserFactory.newParser(this),
): List<Node> = tokens.acceptAll(parser, attributes.sourceLocations::record).toList()

package com.quarkdown.core.lexer.tokens

import com.quarkdown.core.lexer.Token
import com.quarkdown.core.lexer.TokenData
import com.quarkdown.core.parser.walker.WalkerParsingResult
import com.quarkdown.core.parser.walker.funcall.WalkedFunctionCall
import com.quarkdown.core.visitor.token.TokenVisitor

/**
 * A function call token, produced by the lexer's walker subsystem.
 * This is a custom Quarkdown element, and is both a block and inline node.
 *
 * Example:
 * ```
 * .function {arg1} {arg2}
 *     body
 * ```
 * The `body` argument is supported only when used as a block.
 * The token's own data is zero-width, at the position the call starts at: the call's full extent comes from
 * the walker, and is exposed as [extent].
 * @param isBlock whether the function call is a block (opposite: inline)
 * @param walkerResult the result of the walker parsing, containing the structured [WalkedFunctionCall]
 * @param end absolute position just past the call, body argument included
 * @see com.quarkdown.core.ast.quarkdown.FunctionCallNode
 */
class FunctionCallToken(
    data: TokenData,
    val isBlock: Boolean,
    val walkerResult: WalkerParsingResult<WalkedFunctionCall>,
    private val end: Int,
) : Token(data) {
    override val extent: IntRange
        get() = data.position.first until end

    override fun <T> accept(visitor: TokenVisitor<T>) = visitor.visit(this)
}

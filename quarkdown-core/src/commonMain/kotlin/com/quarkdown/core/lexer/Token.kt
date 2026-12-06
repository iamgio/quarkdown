package com.quarkdown.core.lexer

import com.quarkdown.core.visitor.token.TokenVisitor

/**
 * A wrapper of a [TokenData] that may be parsed in order to extract information.
 * A token can be parsed into a [com.quarkdown.core.ast.Node].
 * @param data the wrapped token
 */
abstract class Token(
    val data: TokenData,
) {
    /**
     * Accepts a visitor.
     * @param T output type of the visitor
     * @return output of the visit
     */
    abstract fun <T> accept(visitor: TokenVisitor<T>): T

    /**
     * The absolute range of the source this token stands for.
     * It is the token's own position, unless the token is a marker for a larger construct, such as a function call.
     */
    open val extent: IntRange
        get() = data.position
}

/**
 * Lazily accepts a sequence of tokens to a shared visitor.
 * @param visitor the visitor to visit for each token.
 * @param onEach action to run on each token and the result of its visit, such as recording where a parsed node comes from
 * @return a lazy sequence of results from each visit
 */
fun <T> Sequence<Token>.acceptAll(
    visitor: TokenVisitor<T>,
    onEach: (Token, T) -> Unit = { _, _ -> },
): Sequence<T> = this.map { token -> token.accept(visitor).also { onEach(token, it) } }

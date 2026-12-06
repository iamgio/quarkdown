package com.quarkdown.core.lexer

import com.quarkdown.core.source.SourceInput

/**
 * A scanner that transforms source content into a sequence of tokens.
 * For instance, the Markdown code `Hello _Quarkdown_` is tokenized by its implementation into `Hello `, `_Quarkdown_`.
 *
 * The positions of the produced tokens are absolute positions in the source of [input].
 */
interface Lexer {
    /**
     * The content to be tokenized.
     */
    val input: SourceInput

    /**
     * Disassembles the input into smaller tokens.
     * @return a lazy sequence of tokens, produced on demand
     */
    fun tokenize(): Sequence<Token>
}

package com.quarkdown.core.lexer

import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.util.ConcurrentCache

/**
 * Memoizes tokens by input, so that an input tokenized repeatedly,
 * such as the body of a lambda invoked in a loop, is lexed only once.
 *
 * Lexing is a pure function of the input, hence tokens are safe to share between parses.
 * Tokens hold positions in the input's source, and the cache key is the input itself (its source and ranges),
 * so cached tokens always carry the right positions: equal text at two places of a file is two entries,
 * while equal generated text is one, since [Source.Generated] sources are compared by text.
 *
 * Thread-safe.
 * @param newLexer creates the lexer of an input that was not lexed before
 */
class TokenCache(
    private val newLexer: (SourceInput) -> Lexer,
) {
    private val tokens = ConcurrentCache<SourceInput, List<Token>>()

    /**
     * @param input input to tokenize
     * @return the tokens of [input]
     */
    fun getOrLex(input: SourceInput): Sequence<Token> = tokens.getOrPut(input) { newLexer(input).tokenize().toList() }.asSequence()
}

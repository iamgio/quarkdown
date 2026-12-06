package com.quarkdown.core.lexer

import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.slice

/**
 * Data of a single, usually small, portion of the source code that stores a chunk of information.
 * For instance, the Markdown code `Hello _Quarkdown_` contains the tokens `Hello `, `_`, `Quarkdown`, `_`.
 * @param text the readable characters of the token, also known as _lexeme_
 * @param position absolute position of the token within the source of [input]
 * @param input the input the token was lexed from, if known. It is the lexer's own input, shared by its tokens
 * @see Token
 */
data class TokenData(
    val text: String,
    val position: IntRange,
    val input: SourceInput? = null,
) {
    /**
     * @return the readable characters of the token as an input over its source, gaps excluded,
     *         or an input over [text] alone if the token's input is unknown
     */
    fun sourceInput(): SourceInput = input?.slice(position.first, position.last + 1) ?: SourceInput.of(text)
}

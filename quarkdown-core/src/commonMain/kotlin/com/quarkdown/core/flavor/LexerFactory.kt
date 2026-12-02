package com.quarkdown.core.flavor

import com.quarkdown.core.lexer.Lexer
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput

/**
 * Provider of [Lexer] instances. Each factory method returns a specialized implementation for a specific kind of tokenization.
 *
 * Lexers read a [SourceInput], so the positions of their tokens are absolute positions in its source.
 * Callers holding plain text can use the overloads that take a [CharSequence], which read it as a [Source.Generated].
 */
interface LexerFactory {
    /**
     * @param input content to tokenize
     * @return a new [Lexer] instance that tokenizes macro blocks
     */
    fun newBlockLexer(input: SourceInput): Lexer

    /**
     * @param input content to tokenize
     * @return a new [Lexer] instance that tokenizes list items
     */
    fun newListLexer(input: SourceInput): Lexer

    /**
     * @param input content to tokenize
     * @param variant the variant of inline lexer to create, affecting which tokens are recognized.
     * For example, link labels don't recognize link tokens,
     * so the [InlineLexerVariant.LINK_LABEL] variant can be used
     * @return a new [Lexer] instance that tokenizes inline content
     */
    fun newInlineLexer(
        input: SourceInput,
        variant: InlineLexerVariant = InlineLexerVariant.NORMAL,
    ): Lexer

    /**
     * @param input content to tokenize
     * @param allowBlockFunctionCalls whether block function calls are tokenized too
     * @return a new [Lexer] instance that distinguishes text (static values) from function calls
     */
    fun newExpressionLexer(
        input: SourceInput,
        allowBlockFunctionCalls: Boolean,
    ): Lexer
}

/**
 * @param text text that does not come from a file
 * @return a new block lexer over [text]
 * @see LexerFactory.newBlockLexer
 */
fun LexerFactory.newBlockLexer(text: CharSequence): Lexer = newBlockLexer(SourceInput.of(text))

/**
 * @param text text that does not come from a file
 * @param variant the variant of inline lexer to create
 * @return a new inline lexer over [text]
 * @see LexerFactory.newInlineLexer
 */
fun LexerFactory.newInlineLexer(
    text: CharSequence,
    variant: InlineLexerVariant = InlineLexerVariant.NORMAL,
): Lexer = newInlineLexer(SourceInput.of(text), variant)

/**
 * Variants of inline lexers.
 */
enum class InlineLexerVariant {
    NORMAL,
    LINK_LABEL,
}

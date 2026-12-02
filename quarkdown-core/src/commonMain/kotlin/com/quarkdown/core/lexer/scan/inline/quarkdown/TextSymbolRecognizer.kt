package com.quarkdown.core.lexer.scan.inline.quarkdown

import com.quarkdown.core.lexer.scan.inline.InlineMatch
import com.quarkdown.core.lexer.scan.inline.InlineRecognizer
import com.quarkdown.core.lexer.scan.inline.inlineMatch
import com.quarkdown.core.lexer.tokens.TextSymbolToken
import com.quarkdown.core.source.SourceInput

/**
 * Recognizes a sequence of characters that stands for a symbol.
 * @param replacement the symbol to look for
 */
class TextSymbolRecognizer(
    private val replacement: TextSymbolReplacement,
) : InlineRecognizer {
    override fun recognize(
        input: SourceInput,
        index: Int,
    ): InlineMatch? {
        val length = replacement.matches(input, index) ?: return null
        val end = input.step(index, length)
        return inlineMatch(input, index, end) { TextSymbolToken(it, symbol = replacement) }
    }
}

/**
 * @return a recognizer that looks for this replacement's sequence
 */
fun TextSymbolReplacement.toRecognizer() = TextSymbolRecognizer(this)

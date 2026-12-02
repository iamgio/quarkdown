package com.quarkdown.core.lexer.scan.inline.base

import com.quarkdown.core.lexer.scan.ESCAPE
import com.quarkdown.core.lexer.scan.Scanner
import com.quarkdown.core.lexer.scan.inline.InlineMatch
import com.quarkdown.core.lexer.scan.inline.InlineRecognizer
import com.quarkdown.core.lexer.scan.inline.inlineMatch
import com.quarkdown.core.lexer.tokens.EscapeToken
import com.quarkdown.core.source.SourceInput

private const val ESCAPABLE = "!\"#$%&'()*+,-./:;<=>?@[]\\^_`{|}~"

/**
 * Recognizes a backslash followed by an ASCII punctuation character.
 */
object EscapeRecognizer : InlineRecognizer {
    override fun recognize(
        input: SourceInput,
        index: Int,
    ): InlineMatch? {
        if (input.charAt(index) != ESCAPE) return null
        val scanner = Scanner(input, index = index)
        scanner.take(ESCAPE)
        val escaped = scanner.peek() ?: return null
        if (!scanner.takeIf { it in ESCAPABLE }) return null
        return inlineMatch(input, index, scanner.index) { EscapeToken(it, character = escaped.toString()) }
    }
}

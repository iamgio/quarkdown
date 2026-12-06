package com.quarkdown.core.lexer.scan.inline.quarkdown

import com.quarkdown.core.lexer.TokenData
import com.quarkdown.core.lexer.scan.MAX_BLOCK_INDENT
import com.quarkdown.core.lexer.scan.Scanner
import com.quarkdown.core.lexer.scan.functionCallStartAt
import com.quarkdown.core.lexer.scan.inline.DelimiterRuns
import com.quarkdown.core.lexer.scan.inline.InlineMatch
import com.quarkdown.core.lexer.scan.inline.InlineRecognizer
import com.quarkdown.core.lexer.scan.walkFunctionCallAt
import com.quarkdown.core.lexer.tokens.FunctionCallToken
import com.quarkdown.core.source.SourceInput

/**
 * Recognizes a function call at the start of a line while evaluating an expression.
 *
 * Trailing content on the call's last line never disqualifies it, because an expression draws no distinction
 * between a block and an inline call. Its token covers the line's leading spaces, so it is zero-width only on
 * an unindented line.
 */
object ExpressionFunctionCallRecognizer : InlineRecognizer {
    override fun recognize(
        input: SourceInput,
        index: Int,
    ): InlineMatch? {
        if (!DelimiterRuns.isLineStart(input, index)) return null
        val scanner = Scanner(input, index = index)
        if (index > input.start) {
            repeat(MAX_BLOCK_INDENT) { scanner.take(' ') }
        }
        val flagStart = scanner.index
        if (!functionCallStartAt(input, flagStart)) return null
        val walked = walkFunctionCallAt(input, flagStart) ?: return null
        val data = TokenData(input.text(index, flagStart), index until flagStart, input)
        return InlineMatch(FunctionCallToken(data, isBlock = true, walkerResult = walked.result, end = walked.extentEnd), walked.end)
    }
}

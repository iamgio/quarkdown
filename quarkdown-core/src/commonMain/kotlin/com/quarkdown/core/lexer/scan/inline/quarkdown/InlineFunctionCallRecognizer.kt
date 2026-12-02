package com.quarkdown.core.lexer.scan.inline.quarkdown

import com.quarkdown.core.lexer.TokenData
import com.quarkdown.core.lexer.scan.functionCallStartAt
import com.quarkdown.core.lexer.scan.inline.InlineMatch
import com.quarkdown.core.lexer.scan.inline.InlineRecognizer
import com.quarkdown.core.lexer.scan.isFunctionCallAllowedBefore
import com.quarkdown.core.lexer.scan.walkFunctionCallAt
import com.quarkdown.core.lexer.tokens.FunctionCallToken
import com.quarkdown.core.parser.walker.funcall.FunctionCallGrammar
import com.quarkdown.core.source.SourceInput

/**
 * Recognizes an inline function call.
 * The produced token is zero-width: the call's extent comes from the walker and reaches the parser through
 * the walker result.
 */
object InlineFunctionCallRecognizer : InlineRecognizer {
    override fun recognize(
        input: SourceInput,
        index: Int,
    ): InlineMatch? {
        if (!functionCallStartAt(input, index)) return null
        // Only the `.name` form constrains what precedes it; a wrapped call may follow any character.
        val isWrapped = input.charAt(index) == FunctionCallGrammar.ARGUMENT_BEGIN
        if (!isWrapped && !isFunctionCallAllowedBefore(input, index)) return null
        val walked = walkFunctionCallAt(input, index) ?: return null
        val data = TokenData(text = "", position = index until index, input = input)
        val token = FunctionCallToken(data, isBlock = false, walkerResult = walked.result, end = walked.extentEnd)
        return InlineMatch(token, walked.end)
    }
}

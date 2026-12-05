package com.quarkdown.core.lexer.scan

import com.github.h0tk3y.betterParse.parser.ParseException
import com.quarkdown.core.parser.walker.WalkerInputAdapter
import com.quarkdown.core.parser.walker.WalkerParsingResult
import com.quarkdown.core.parser.walker.funcall.FunctionCallGrammar
import com.quarkdown.core.parser.walker.funcall.FunctionCallWalkerParser
import com.quarkdown.core.parser.walker.funcall.WalkedFunctionCall
import com.quarkdown.core.source.SourceInput

/**
 * What may precede a function call, as an alternation: the start of a line, whitespace, or a character that
 * is not a letter, a digit, a dot or a backslash.
 *
 * The lexers ask [functionCallStartAt]; this spelling exists for the language server, which scans partial
 * documents of its own, so that the rule is stated once.
 */
const val FUNCTION_CALL_PATTERN_BEFORE = "^|\\s|[^a-zA-Z0-9.\\\\]"

/**
 * Detects where a call may begin, without consuming anything. A call begins either at its own `.` followed by
 * an identifier character, or at the `{` of a wrapped call.
 * @param input input to inspect
 * @param index position to test
 * @return whether a function call may begin at [index]
 */
fun functionCallStartAt(
    input: SourceInput,
    index: Int,
): Boolean {
    val char = input.charAt(index)
    if (char == FunctionCallGrammar.ARGUMENT_BEGIN) return true
    if (char != FunctionCallGrammar.BEGIN) return false
    return input.charAt(input.next(index))?.isFunctionCallIdentifier() == true
}

/**
 * At least as wide as the first character [FunctionCallGrammar.IDENTIFIER_PATTERN] accepts: a name the
 * grammar rejects costs one failed walk, while a name this check rejects never reaches the grammar at all.
 * @return whether the character may start a function call's identifier
 */
private fun Char.isFunctionCallIdentifier(): Boolean = isLetterOrDigit() || this == '_'

/**
 * The same rule as [FUNCTION_CALL_PATTERN_BEFORE], as a predicate: the two must agree, since the compiler
 * lexes with this one and the language server matches with that one.
 * @param input input to inspect
 * @param index position the call would start at
 * @return whether a call may start there given what precedes it
 */
fun isFunctionCallAllowedBefore(
    input: SourceInput,
    index: Int,
): Boolean {
    val before = input.previous(index).takeIf { it >= 0 }?.let(input::charAt) ?: return true
    if (before.isWhitespace()) return true
    return !(CharCategories.isAsciiLetterOrDigit(before) || before == FunctionCallGrammar.BEGIN || before == ESCAPE)
}

/**
 * A function call walked from an input.
 * @param result the walker's result, whose offsets are relative to the walked text
 * @param adapter the adapter the call was walked through, which converts the walker's offsets to positions
 */
internal class WalkedCall(
    val result: WalkerParsingResult<WalkedFunctionCall>,
    val adapter: WalkerInputAdapter,
) {
    /**
     * Absolute position the scan resumes at after the call: the first readable position past it.
     */
    val end: Int
        get() = adapter.toPosition(result.endIndex)

    /**
     * Absolute position just past the call's last character, body argument included,
     * which is where the call's extent ends.
     */
    val extentEnd: Int
        get() = adapter.toEndPosition(result.endIndex)
}

/**
 * Walks the function call that starts at [from], body argument included.
 * The walker reads the input from [from] to its end, the virtual trailing newline excluded,
 * so a body argument that reaches the end of the document does not gain a line.
 * @param input input to walk
 * @param from position the call starts at
 * @return the walked call, or `null` when no call parses there
 */
internal fun walkFunctionCallAt(
    input: SourceInput,
    from: Int,
): WalkedCall? {
    val adapter = WalkerInputAdapter(input, from)
    return try {
        WalkedCall(FunctionCallWalkerParser(adapter.text, allowsBody = true, positions = adapter).parse(), adapter)
    } catch (_: ParseException) {
        null
    }
}

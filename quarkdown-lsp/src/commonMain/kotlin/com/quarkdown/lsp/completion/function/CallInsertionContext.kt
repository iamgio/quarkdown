package com.quarkdown.lsp.completion.function

import com.quarkdown.lsp.pattern.QuarkdownPatterns
import com.quarkdown.lsp.util.hasFollowingIndentedLine
import com.quarkdown.lsp.util.lineStartOffset

/**
 * Contextual information about where a function call completion is being inserted,
 * controlling snippet formatting.
 *
 * @param chained whether the call is chained after `::` (first parameter is filled by the chain)
 * @param inline whether the call appears inline (non-whitespace precedes `.` on its line,
 *        including tight `{.fn}` calls), disallowing indented body arguments
 * @param hasFollowingContent whether arguments, a chain separator, or a line continuation
 *        already follow the function name being completed
 * @param hasFollowingBody whether the current line is already followed by a more-indented line
 *        acting as a body block
 */
data class CallInsertionContext(
    val chained: Boolean = false,
    val inline: Boolean = false,
    val hasFollowingContent: Boolean = false,
    val hasFollowingBody: Boolean = false,
) {
    companion object {
        // Matches FunctionCallGrammar's minimum body indentation (at least two spaces or one tab).
        private const val MIN_BODY_INDENT = 2

        private val FOLLOWING_CONTENT_PATTERN =
            with(QuarkdownPatterns.FunctionCall) {
                val argBegin = Regex.escape(ARGUMENT_BEGIN)
                val chainSep = Regex.escape(CHAIN_SEPARATOR)
                val namedArg = "(?:${IDENTIFIER.pattern})${Regex.escape(NAMED_ARGUMENT_DELIMITER)}"
                val lineContinuation = """\\(?:\n|$)"""
                Regex("""[a-zA-Z0-9]*[ \t]*(?:$argBegin|$chainSep|$namedArg|$lineContinuation)""")
            }

        /**
         * Derives a [CallInsertionContext] from the document text around a function call.
         *
         * @param text full document text
         * @param callStartOffset offset of the `.` that starts the call (or root of the chain)
         * @param cursorOffset cursor offset in [text]
         * @param chained whether completing a chained call after `::`
         */
        fun forPosition(
            text: String,
            callStartOffset: Int,
            cursorOffset: Int,
            chained: Boolean,
        ): CallInsertionContext =
            CallInsertionContext(
                chained = chained,
                inline = isInline(text, callStartOffset),
                hasFollowingContent = FOLLOWING_CONTENT_PATTERN.matchesAt(text, cursorOffset.coerceIn(0, text.length)),
                hasFollowingBody = text.hasFollowingIndentedLine(cursorOffset, minExtraIndent = MIN_BODY_INDENT),
            )

        private fun isInline(
            text: String,
            callStartOffset: Int,
        ): Boolean {
            val safeStart = callStartOffset.coerceIn(0, text.length)
            return (text.lineStartOffset(safeStart) until safeStart).any { !text[it].isWhitespace() }
        }
    }
}

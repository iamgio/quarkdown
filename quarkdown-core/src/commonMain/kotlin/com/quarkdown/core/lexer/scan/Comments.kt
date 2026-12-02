package com.quarkdown.core.lexer.scan

import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.without

private const val COMMENT_OPEN = "<!--"

private const val COMMENT_CLOSE = "-->"

private const val ABRUPT_CLOSE = ">"

private const val ABRUPT_DASH_CLOSE = "->"

/**
 * A comment closes either abruptly, with `>` or `->` right after the opening, or at the first `-->`.
 * @param input input to inspect
 * @param index position the comment must start at
 * @return position just past the comment's closing delimiter, or `null` when no comment starts at [index]
 */
fun commentEndAt(
    input: SourceInput,
    index: Int,
): Int? {
    if (!input.startsWith(COMMENT_OPEN, index)) return null
    val afterOpen = input.step(index, COMMENT_OPEN.length)
    if (input.startsWith(ABRUPT_CLOSE, afterOpen)) return input.step(afterOpen, ABRUPT_CLOSE.length)
    if (input.startsWith(ABRUPT_DASH_CLOSE, afterOpen)) return input.step(afterOpen, ABRUPT_DASH_CLOSE.length)
    val close = input.indexOf(COMMENT_CLOSE, afterOpen)
    return if (close < 0) null else input.step(close, COMMENT_CLOSE.length)
}

/**
 * Removes every comment, leaving the rest of the input untouched, by reading around it. A `<!--` that never closes is text, not a
 * comment, so it survives.
 * @return this text without its comments, or this very text when it holds none
 */
fun SourceInput.withoutComments(): SourceInput {
    val comments = generateSequence(commentFrom(start)) { commentFrom(it.last + 1) }.toList()
    return if (comments.isEmpty()) this else without(comments)
}

/**
 * @param from absolute position to start searching from
 * @return the range of the first comment at or after [from], if any
 */
private fun SourceInput.commentFrom(from: Int): IntRange? {
    val start = indexOf(COMMENT_OPEN, from).takeIf { it >= 0 } ?: return null
    return commentEndAt(this, start)?.let { start until it }
}

/**
 * @return this text without comments
 * @see SourceInput.withoutComments
 */
fun CharSequence.withoutComments(): String {
    val input = SourceInput.of(this)
    val stripped = input.withoutComments()
    return if (stripped === input) toString() else stripped.text
}

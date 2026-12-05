package com.quarkdown.core.lexer.scan

import com.quarkdown.core.source.SourceInput

/**
 * A single line of a scanned input, with its indentation precomputed.
 * Lines are produced once per input by [Lines.of] and never re-sliced.
 *
 * Positions are absolute positions in the input's source. A line is contiguous in the source:
 * whatever precedes [start] on the same source line (such as a block quote marker) is not part of it.
 * @param input the input the line belongs to
 * @param start position of the line's first character
 * @param end position just past the line's last character, line terminator excluded
 * @param nextStart position of the next line's first character, or past the end of input for the last line
 */
class Line(
    val input: SourceInput,
    val start: Int,
    val end: Int,
    val nextStart: Int,
) {
    /**
     * The whole text of the source, for reads within this line, which is contiguous in it.
     */
    private val source: String = input.source.text

    /**
     * Columns of leading whitespace, tabs expanded to [TAB_WIDTH] stops.
     */
    val indent: Int

    /**
     * Index of the first non-whitespace character, or [end] when the line is blank.
     */
    val contentStart: Int

    /**
     * Whether the line holds no non-whitespace character.
     */
    val isBlank: Boolean get() = contentStart == end

    /**
     * Whether the line is terminated by a newline, as opposed to ending at the end of input.
     */
    val isTerminated: Boolean get() = nextStart > end

    /**
     * Whether the line holds no character at all, as opposed to [isBlank], which also holds for a line of
     * whitespace.
     */
    val isEmpty: Boolean get() = start == end

    /**
     * Amount of literal spaces the line starts with, tabs excluded. A list's resumption is defined in
     * spaces, where [indent] is defined in columns.
     */
    val leadingSpaces: Int

    init {
        var columns = 0
        var spaces = 0
        var index = start
        var countingSpaces = true
        while (index < end) {
            when (source[index]) {
                ' ' -> {
                    columns++
                    if (countingSpaces) spaces++
                }

                '\t' -> {
                    columns += TAB_WIDTH - columns % TAB_WIDTH
                    countingSpaces = false
                }

                else -> break
            }
            index++
        }
        indent = columns
        contentStart = index
        leadingSpaces = spaces
    }

    private var textCache: String? = null

    private var contentCache: String? = null

    /**
     * Raw text of the line, terminator excluded. Allocates on first access.
     */
    val text: String get() = textCache ?: source.substring(start, end).also { textCache = it }

    /**
     * Text of the line after its leading whitespace, terminator excluded. Allocates on first access.
     */
    val content: String get() = contentCache ?: source.substring(contentStart, end).also { contentCache = it }

    /**
     * @param index absolute index within the source
     * @return the character at [index], or `null` when it falls outside this line
     */
    fun charAt(index: Int): Char? = source.getOrNull(index)?.takeIf { index in start until end }

    /**
     * @param char character to count
     * @return the length of the run of [char] that starts the line's content, possibly zero
     */
    fun countContentRun(char: Char): Int {
        var index = contentStart
        while (index < end && source[index] == char) index++
        return index - contentStart
    }

    /**
     * @param start position of the slice's first character
     * @param end position just past the slice's last character
     * @return the readable text between the two positions, which may extend beyond this line
     */
    fun sourceSlice(
        start: Int,
        end: Int,
    ): String = input.text(start, end)
}

/**
 * Factory of [Line]s.
 */
object Lines {
    /**
     * Splits an input into lines. Only `\n` terminates a line. The input's virtual `\n` terminates its last line,
     * so an input ending with a newline produces one final empty line, and an empty input produces one empty line.
     *
     * Block-lexed inputs may only have gaps at line starts (such as block quote markers):
     * a line is always contiguous in the source.
     * @param input input to split
     * @return the lines of [input], in order
     * @throws IllegalArgumentException if a line of [input] is not contiguous in its source
     */
    fun of(input: SourceInput): List<Line> {
        val lines = ArrayList<Line>((input.end - input.start) / 32 + 1)
        var start = input.start
        while (start <= input.end) {
            val terminator = input.indexOf('\n', start)
            require(terminator == start || input.rangeAtOrBefore(start) == input.rangeAtOrBefore(terminator - 1)) {
                "A line of a block-lexed input must be contiguous in its source"
            }
            val nextStart = input.next(terminator)
            lines += Line(input, start, terminator, nextStart)
            start = nextStart
        }
        return lines
    }
}

/**
 * A construct that may span lines ends where a paragraph does, which is at a line holding nothing.
 * @return whether a line break is followed, after spaces and tabs, by another line break
 */
internal fun CharSequence.holdsBlankLine(): Boolean {
    var index = indexOf('\n')
    while (index >= 0) {
        var next = index + 1
        while (next < length && (this[next] == ' ' || this[next] == '\t')) next++
        if (next < length && this[next] == '\n') return true
        index = indexOf('\n', next)
    }
    return false
}

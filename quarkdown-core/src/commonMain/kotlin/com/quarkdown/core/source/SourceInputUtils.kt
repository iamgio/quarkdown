package com.quarkdown.core.source

// Operations that derive content to lex from other content.
// Each one only removes characters: the result reads a subset of the ranges of its receiver,
// over the same source, so positions stay absolute.

/**
 * @param pieces absolute ranges, ascending and not overlapping
 * @param emptyAt the position the result sits at if it reads nothing
 * @return the readable characters of this input that fall within [pieces]
 */
fun SourceInput.select(
    pieces: List<IntRange>,
    emptyAt: Int = pieces.firstOrNull()?.first ?: start,
): SourceInput = source.inputOf(pieces.flatMap { rangesBetween(it.first, it.last + 1) }, emptyAt)

/**
 * @param from absolute position, inclusive
 * @param until absolute position, exclusive
 * @return the readable characters of this input between [from] and [until]
 */
fun SourceInput.slice(
    from: Int,
    until: Int,
): SourceInput = select(listOf(from until until), emptyAt = from.coerceIn(start, end))

/**
 * @return this input without leading whitespace
 */
fun SourceInput.trimStart(): SourceInput {
    val first = firstReadable { !it.isWhitespace() } ?: return emptyAt(start)
    return slice(first, end)
}

/**
 * @return this input without trailing whitespace
 */
fun SourceInput.trimEnd(): SourceInput {
    val last = lastReadable { !it.isWhitespace() } ?: return emptyAt(start)
    return slice(start, last + 1)
}

/**
 * @return this input without leading and trailing whitespace
 */
fun SourceInput.trim(): SourceInput = trimStart().trimEnd()

/**
 * @return the lines of this input, each one including its `\n` terminator when it has one
 */
fun SourceInput.lines(): List<SourceInput> {
    val lines = mutableListOf<SourceInput>()
    var lineStart = start
    while (lineStart < end) {
        val terminator = indexOf('\n', lineStart)
        lines += slice(lineStart, minOf(terminator + 1, end))
        lineStart = next(terminator)
    }
    return lines
}

/**
 * Removes, from each line, a prefix such as a block quote marker.
 * @param prefixLength amount of leading readable characters to remove from the given line
 * @return this input without the prefix of each line
 */
fun SourceInput.dropLinePrefixes(prefixLength: (line: SourceInput) -> Int): SourceInput =
    joined(lines().map { line -> line.dropReadable(prefixLength(line)) })

/**
 * Like [String.trimIndent]: removes the blank first and last lines,
 * and the indentation all non-blank lines have in common.
 * @return this input without common indentation
 */
fun SourceInput.trimIndent(): SourceInput {
    val lines = lines().toMutableList()
    if (lines.firstOrNull()?.text?.isBlank() == true) lines.removeAt(0)
    if (lines.lastOrNull()?.text?.isBlank() == true) lines.removeAt(lines.lastIndex)

    val indent =
        lines
            .filter { it.text.isNotBlank() }
            .minOfOrNull { line -> line.text.indexOfFirst { !it.isWhitespace() } }
            ?: 0

    return joinedLines(lines.map { it.dropReadable(minOf(indent, it.text.trimEnd('\n').length)) })
}

/**
 * Like `String.trimBlankLines`: removes the leading and trailing blank lines, preserving any other whitespace.
 * @return this input without its leading and trailing blank lines
 */
fun SourceInput.trimBlankLines(): SourceInput = joinedLines(lines().dropWhile { it.text.isBlank() }.dropLastWhile { it.text.isBlank() })

/**
 * Removes, from each line, up to `minIndent + ` the leading whitespace of the first line in leading spaces.
 * This is the de-indentation of the content of a list item.
 * @param minIndent minimum amount of spaces each line is de-indented by
 * @return this input without the indentation
 */
fun SourceInput.dropIndent(minIndent: Int): SourceInput {
    val indent = minIndent + text.takeWhile { it != '\n' && it.isWhitespace() }.length
    return dropLinePrefixes { line ->
        line.text
            .take(indent)
            .takeWhile { it == ' ' }
            .length
    }
}

/**
 * @param cuts absolute ranges to cut this input at, not overlapping
 * @return the pieces of this input between [cuts], in order, which are one more than the cuts
 */
fun SourceInput.split(cuts: List<IntRange>): List<SourceInput> {
    val sorted = cuts.sortedBy { it.first }
    val starts = listOf(start) + sorted.map { it.last + 1 }
    val ends = sorted.map { it.first } + end
    return starts.zip(ends, ::slice)
}

/**
 * @param positions absolute ranges to remove, such as comments, not overlapping
 * @return this input without the characters in [positions]
 */
fun SourceInput.without(positions: List<IntRange>): SourceInput = joined(split(positions))

/**
 * @param char character to find
 * @return the readable positions holding [char], in order
 */
fun SourceInput.indicesOf(char: Char): List<Int> =
    generateSequence(indexOf(char, start)) { indexOf(char, next(it)) }
        .takeWhile { it in 0 until end }
        .toList()

/**
 * @param prefix prefix to remove
 * @param ignoreCase whether to ignore case when matching [prefix]
 * @return this input without [prefix], or `null` if it does not start with it
 */
fun SourceInput.removePrefix(
    prefix: String,
    ignoreCase: Boolean = false,
): SourceInput? = if (endsReadablyAt(prefix, start, ignoreCase)) dropReadable(prefix.length) else null

/**
 * @param suffix suffix to remove
 * @return this input without [suffix], or `null` if it does not end with it
 */
fun SourceInput.removeSuffix(suffix: String): SourceInput? {
    val suffixStart = step(end, -suffix.length)
    return if (suffixStart >= start && endsReadablyAt(suffix, suffixStart)) slice(start, suffixStart) else null
}

/**
 * Removes the delimiters that wrap a title or a caption, such as quotes or parentheses.
 * @return this input without its first and last readable characters, or this input if it has fewer than two
 */
fun SourceInput.trimDelimiters(): SourceInput = if (previous(end) <= start) this else slice(next(start), previous(end))

/**
 * @return the first readable position whose character matches [predicate], if any
 */
private inline fun SourceInput.firstReadable(predicate: (Char) -> Boolean): Int? =
    ranges.firstNotNullOfOrNull { range -> range.firstOrNull { predicate(source.text[it]) } }

/**
 * @return the last readable position whose character matches [predicate], if any
 */
private inline fun SourceInput.lastReadable(predicate: (Char) -> Boolean): Int? =
    ranges.asReversed().firstNotNullOfOrNull { range -> range.reversed().firstOrNull { predicate(source.text[it]) } }

/**
 * @return whether the readable characters from [at] start with [text], without reading past [SourceInput.end]
 */
private fun SourceInput.endsReadablyAt(
    text: String,
    at: Int,
    ignoreCase: Boolean = false,
): Boolean = startsWith(text, at, ignoreCase) && step(at, text.length) <= end

/**
 * @return this input without its first [count] readable characters
 */
private fun SourceInput.dropReadable(count: Int): SourceInput = slice(step(start, count), end)

/**
 * @return this input without its last character, if it is `\n`
 */
private fun SourceInput.withoutTrailingNewline(): SourceInput {
    val last = previous(end)
    return if (last >= 0 && this[last] == '\n') slice(start, last) else this
}

/**
 * @return an empty input over the same source, sitting at [position]
 */
private fun SourceInput.emptyAt(position: Int): SourceInput = SourceInput(source, listOf(position until position))

/**
 * @param parts inputs over the same source as this one, in ascending order
 * @return an input reading every part, in order, or an empty one at this input's start
 */
private fun SourceInput.joined(parts: List<SourceInput>): SourceInput = source.inputOf(parts.flatMap { it.ranges }, emptyAt = start)

/**
 * Joins [lines] without the terminator of the last one, as [String.trimIndent] does.
 */
private fun SourceInput.joinedLines(lines: List<SourceInput>): SourceInput =
    if (lines.isEmpty()) emptyAt(start) else joined(lines.dropLast(1) + lines.last().withoutTrailingNewline())

/**
 * Whether [position] is reached by this input: it lies within its text, or in the whitespace that follows it,
 * at least as indented as the input, such as a blank line at the end of an indented body that is about to be typed in.
 * @param position absolute position in the source
 */
fun SourceInput.reaches(position: Int): Boolean {
    if (position in start..end) return true
    if (position < end || (end until position).any { !source.text[it].isWhitespace() }) return false
    return source.coordinatesAt(position).column >= source.coordinatesAt(start).column
}

/**
 * @param ranges ascending ranges of this source. Empty ones are skipped and touching ones are merged,
 *               so that two inputs reading the same characters are equal
 * @param emptyAt the position the input sits at if it reads nothing
 * @return an input reading [ranges]
 */
private fun Source.inputOf(
    ranges: List<IntRange>,
    emptyAt: Int,
): SourceInput {
    val merged = mutableListOf<IntRange>()
    for (range in ranges.filterNot { it.isEmpty() }) {
        val last = merged.lastOrNull()
        if (last != null && last.last + 1 == range.first) merged[merged.lastIndex] = last.first..range.last else merged += range
    }
    return SourceInput(this, merged.ifEmpty { listOf(emptyAt until emptyAt) })
}

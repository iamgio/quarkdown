package com.quarkdown.core.source

/**
 * What a lexer reads: a [source] and the ordered ranges of it to read.
 *
 * Reading an input means reading the characters of its ranges, in order, as if they were one text.
 * Positions are always absolute positions in [Source.text]: the characters between two ranges (a *gap*),
 * such as the `> ` of a block quote line or an inline comment, are simply skipped.
 *
 * The whole document is an input of a single range. Nested content, such as the lines of a block quote
 * past their `>` marker, is an input over the same source narrowed to the right ranges (see `SourceInputUtils.kt`).
 *
 * Past the last readable character, at [end], the input reads one virtual `\n`. It is the only character
 * an input can read that is not in its source, and it lets constructs that expect a line terminator close
 * at the end of input. A token's text may include it, but no location does: locations end at [end] at the latest.
 * @param source the source to read
 * @param ranges absolute, ascending, non-overlapping ranges of [source] to read. An input that reads nothing
 *               has a single empty range, which tells the position it sits at
 */
data class SourceInput(
    val source: Source,
    val ranges: List<IntRange>,
) {
    init {
        require(ranges.isNotEmpty()) { "An input reads at least one range" }
        require(ranges.size == 1 || ranges.none { it.isEmpty() }) { "Only an input that reads nothing has an empty range" }
        require(ranges.zipWithNext().all { (a, b) -> a.last < b.first }) { "Ranges must be ascending and not overlapping" }
        require(ranges.last().last < source.text.length) { "Ranges must lie within the source" }
    }

    /**
     * Position of the first readable character, or the position the input sits at if it is empty.
     */
    val start: Int = ranges.first().first

    /**
     * Position right after the last readable character, where the virtual `\n` is read.
     */
    val end: Int = ranges.last().last + 1

    /**
     * Whether this input reads no character.
     */
    fun isEmpty(): Boolean = start == end

    /**
     * The whole readable text of this input.
     */
    val text: String by lazy { text(start, end) }

    /**
     * @param position absolute position
     * @return the character at [position], or the virtual `\n` at or past [end]
     */
    operator fun get(position: Int): Char = if (position >= end) '\n' else source.text[position]

    /**
     * @param position absolute position
     * @return whether the character at [position] is read by this input
     */
    fun isReadable(position: Int): Boolean = ranges.getOrNull(rangeAtOrBefore(position))?.contains(position) == true

    /**
     * @param position absolute position
     * @return the character at [position] if it is readable or it is the virtual `\n` at [end], `null` otherwise
     */
    fun charAt(position: Int): Char? =
        when {
            position == end -> '\n'
            isReadable(position) -> source.text[position]
            else -> null
        }

    /**
     * @param position absolute position
     * @param offset amount of readable characters to move by from [position], as in [step]
     * @return the character [offset] readable characters away from [position], as in [charAt]
     */
    fun charAt(
        position: Int,
        offset: Int,
    ): Char? = charAt(step(position, offset))

    /**
     * @param position absolute position
     * @return the first readable position after [position], or [end] if there is none.
     *         At or past [end], the position right after it, so that the virtual `\n` can be stepped past
     */
    fun next(position: Int): Int {
        if (position >= end) return position + 1
        val range = rangeAtOrBefore(position)
        if (range >= 0 && position < ranges[range].last) return position + 1
        return ranges.getOrNull(range + 1)?.first ?: end
    }

    /**
     * @param position absolute position
     * @return the last readable position before [position], or `-1` if there is none
     */
    fun previous(position: Int): Int {
        if (position > end) return position - 1
        val range = rangeAtOrBefore(position - 1)
        return if (range < 0) -1 else minOf(position - 1, ranges[range].last)
    }

    /**
     * @param position absolute position
     * @param offset amount of readable characters to move by: forward if positive, backward if negative
     * @return the position [offset] readable characters away from [position], or `-1` if it falls before the start
     */
    fun step(
        position: Int,
        offset: Int,
    ): Int {
        var result = position
        repeat(offset) { result = next(result) }
        repeat(-offset) { if (result >= 0) result = previous(result) }
        return result
    }

    /**
     * @param from absolute position, inclusive
     * @param until absolute position, exclusive
     * @return the readable characters between [from] and [until], gaps skipped,
     *         followed by the virtual `\n` if [until] is past [end]
     */
    fun text(
        from: Int,
        until: Int,
    ): String {
        val range = ranges.getOrNull(rangeAtOrBefore(from))
        if (range != null && from in range && until <= range.last + 1) return source.text.substring(from, maxOf(from, until))
        val parts = rangesBetween(from, until)
        val text = parts.singleOrNull()?.let(source.text::substring) ?: parts.joinToString("") { source.text.substring(it) }
        return if (until > end && from <= end) text + '\n' else text
    }

    /**
     * @param from absolute position, inclusive
     * @param until absolute position, exclusive
     * @return the non-empty parts of the ranges of this input that lie between [from] and [until], in order
     */
    internal fun rangesBetween(
        from: Int,
        until: Int,
    ): List<IntRange> =
        buildList {
            for (range in ranges.subList(maxOf(0, rangeAtOrBefore(from)), ranges.size)) {
                if (range.first >= until) break
                val part = maxOf(range.first, from) until minOf(range.last + 1, until)
                if (!part.isEmpty()) add(part)
            }
        }

    /**
     * @param prefix text to match
     * @param at absolute position to match [prefix] at
     * @param ignoreCase whether to ignore case
     * @return whether the readable characters from [at] (the virtual `\n` included) start with [prefix]
     */
    fun startsWith(
        prefix: CharSequence,
        at: Int,
        ignoreCase: Boolean = false,
    ): Boolean {
        var position = at
        for (char in prefix) {
            val actual = charAt(position) ?: return false
            if (!actual.equals(char, ignoreCase)) return false
            position = next(position)
        }
        return true
    }

    /**
     * @param char character to find
     * @param from absolute position to start searching from
     * @return the first readable position at or after [from] holding [char], or `-1`
     */
    fun indexOf(
        char: Char,
        from: Int,
    ): Int {
        for (range in ranges.subList(maxOf(0, rangeAtOrBefore(from)), ranges.size)) {
            val index = source.text.indexOf(char, maxOf(from, range.first))
            if (index in range) return index
        }
        return if (char == '\n' && from <= end) end else -1
    }

    /**
     * @param text text to find
     * @param from absolute position to start searching from
     * @return the first readable position at or after [from] where [text] starts, gaps skipped, or `-1`
     */
    fun indexOf(
        text: String,
        from: Int,
    ): Int {
        if (text.isEmpty()) return from
        var position = indexOf(text[0], from)
        while (position >= 0 && !startsWith(text, position)) {
            position = indexOf(text[0], next(position))
        }
        return position
    }

    /**
     * For each range, the amount of readable characters that precede it, followed by the total amount.
     */
    private val readableBefore: List<Int> by lazy {
        ranges.runningFold(0) { count, range -> count + range.last - range.first + 1 }
    }

    /**
     * @param position absolute position
     * @return the amount of readable characters before [position], that is the index of [position] in [text]
     */
    internal fun readableIndexOf(position: Int): Int {
        val range = rangeAtOrBefore(position)
        if (range < 0) return 0
        return readableBefore[range] + minOf(position, ranges[range].last + 1) - ranges[range].first
    }

    /**
     * @param index index of a character in [text], or the length of [text]
     * @return the absolute position of that character, or [end] past the last one
     */
    internal fun positionOfReadable(index: Int): Int {
        if (index >= readableBefore.last()) return end
        val range = readableBefore.binarySearch(index).let { if (it >= 0) it else -it - 2 }
        return ranges[range].first + index - readableBefore[range]
    }

    /**
     * @return the index of the last range that starts at or before [position], or `-1` if there is none
     */
    internal fun rangeAtOrBefore(position: Int): Int =
        when {
            position < start -> -1
            ranges.size == 1 -> 0
            else -> ranges.binarySearch { it.first.compareTo(position) }.let { if (it >= 0) it else -it - 2 }
        }

    /**
     * @return the readable text of this input
     */
    override fun toString(): String = text

    companion object {
        /**
         * @param source the source to read
         * @return an input that reads the whole [source]
         */
        fun of(source: Source): SourceInput = SourceInput(source, listOf(source.text.indices))

        /**
         * @param text text that does not come from a file
         * @return an input that reads the whole [text], as a [Source.Generated]
         */
        fun of(text: CharSequence): SourceInput = of(Source.Generated(text.toString()))
    }
}

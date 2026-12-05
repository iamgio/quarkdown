package com.quarkdown.core.lexer.scan

import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.slice

/**
 * Escapes the character that follows it, wherever escapes are allowed.
 */
internal const val ESCAPE = '\\'

/**
 * A cursor over a bounded portion of a [SourceInput].
 *
 * Positions are absolute positions in the input's source. Moving forward or backward goes through the input,
 * so the characters between two of its ranges (such as the `> ` of a block quote line) are never read.
 * By default the scanner may read the virtual `\n` the input ends with.
 * @param input the input to scan
 * @param index position of the character the scanner points at
 * @param limit position just past the last character the scanner may read
 */
class Scanner(
    val input: SourceInput,
    var index: Int = input.start,
    val limit: Int = input.end + 1,
) {
    /**
     * Whether the scanner has reached its limit.
     */
    val isAtEnd: Boolean get() = index >= limit

    /**
     * @param offset characters past the current index
     * @return the character at [offset], or `null` outside the slice
     */
    fun peek(offset: Int = 0): Char? = input.step(index, offset).takeIf { it in input.start until limit }?.let(input::charAt)

    /**
     * Reads the neighbouring character even when it lies before the slice's own start, which is what a
     * boundary rule needs.
     * @return the character before the current index, or `null` at the source's start
     */
    fun previous(): Char? = input.previous(index).takeIf { it >= 0 }?.let(input::charAt)

    /**
     * @return the current index, to be given back to [reset] or [sliceFrom]
     */
    fun mark(): Int = index

    /**
     * @param mark an index the scanner passed
     * @return the text between [mark] and the current index
     */
    fun sliceFrom(mark: Int): String = input.text(mark, index)

    /**
     * @param mark position a previous [mark] call returned
     * @return the readable characters between [mark] and the current position, as an input over the same source
     */
    fun inputFrom(mark: Int): SourceInput = input.slice(mark, index)

    /**
     * @return whether [char] was next and has been consumed
     */
    fun take(char: Char): Boolean = (peek() == char).also { if (it) index = input.next(index) }

    /**
     * @return whether [text] was next and has been consumed
     */
    fun take(
        text: String,
        ignoreCase: Boolean = false,
    ): Boolean {
        if (!input.startsWith(text, index, ignoreCase)) return false
        val position = input.step(index, text.length)
        if (position > limit) return false
        index = position
        return true
    }

    /**
     * @return whether the next character satisfied [predicate] and has been consumed
     */
    fun takeIf(predicate: (Char) -> Boolean): Boolean {
        if (peek()?.let(predicate) != true) return false
        index = input.next(index)
        return true
    }

    /**
     * Consumes every character satisfying [predicate].
     * @return how many were consumed
     */
    fun takeWhile(predicate: (Char) -> Boolean): Int {
        val mark = index
        while (index < limit && predicate(input[index])) index = input.next(index)
        return index - mark
    }

    /**
     * @return the length of the run of [char] starting here, possibly zero
     */
    fun takeRun(char: Char): Int = takeWhile { it == char }

    /**
     * @return how many spaces and tabs were consumed
     */
    fun takeSpacesAndTabs(): Int = takeWhile { it == ' ' || it == '\t' }

    /**
     * Consumes everything up to the limit.
     * @return the consumed text
     */
    fun takeRest(): String {
        val mark = index
        index = limit
        return input.text(mark, limit)
    }

    /**
     * Runs [block], keeping what it consumed when it returns `true` and rewinding when it returns `false`.
     * @return what [block] returned
     */
    fun step(block: Scanner.() -> Boolean): Boolean {
        val mark = index
        if (block()) return true
        index = mark
        return false
    }

    /**
     * Repeats [block] as a [step] while it succeeds, so a failed iteration consumes nothing. An iteration
     * that succeeds without consuming anything ends the loop and is not counted, because repeating it could
     * never terminate.
     * @return how many times it succeeded while making progress
     */
    fun repeatWhile(block: Scanner.() -> Boolean): Int {
        var count = 0
        while (true) {
            val mark = index
            if (!step(block)) break
            if (index == mark) break
            count++
        }
        return count
    }

    /**
     * Runs [block], keeping what it consumed when it returns a value and rewinding when it returns `null`.
     * @return what [block] returned
     */
    fun <T : Any> attempt(block: Scanner.() -> T?): T? {
        val mark = index
        val result = block()
        if (result == null) index = mark
        return result
    }

    /**
     * Runs [block] and always rewinds, so the scanner only looks and never consumes.
     * @return what [block] returned
     */
    fun <T> lookahead(block: Scanner.() -> T): T {
        val mark = index
        try {
            return block()
        } finally {
            index = mark
        }
    }

    /**
     * Consumes one character.
     * @return whether there was one to consume
     */
    fun advance(): Boolean = takeIf { true }
}

/**
 * Consumes a backslash and the character it escapes, which may not be a line terminator.
 * @return whether an escape was consumed
 */
fun Scanner.takeEscape(): Boolean = step { take(ESCAPE) && takeIf { it != '\n' } }

/**
 * @param from index the scanner starts at, the line's first character by default
 * @param to index just past the last character the scanner may read, the line's end by default
 * @return a scanner over a slice of the line, its terminator excluded
 */
fun Line.scanner(
    from: Int = start,
    to: Int = end,
): Scanner = Scanner(input, index = from, limit = to)

/**
 * @return a scanner over the line's content, its indentation and terminator excluded
 */
fun Line.contentScanner(): Scanner = scanner(from = contentStart)

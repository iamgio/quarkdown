package com.quarkdown.core.source

import com.quarkdown.core.lexer.TokenCoordinates

/**
 * Where a node of the AST comes from: the portion of a [Source] it was written in,
 * and the function call whose expansion led to it being parsed, if any.
 *
 * A location is cheap to keep: it refers to the input its node was lexed from, which is shared by every token
 * of that lexer, and holds no line or column, which are computed on demand by [resolve].
 * @param input the input the node was lexed from
 * @param start position of the node's first character in the source
 * @param endExclusive position just past the node's last character in the source
 * @param expandedFrom location of the function call that produced the node, or `null` if it was written
 *                     directly in the document. Following it outward yields the chain of calls
 */
data class SourceLocation(
    val input: SourceInput,
    val start: Int,
    val endExclusive: Int,
    val expandedFrom: SourceLocation?,
) {
    /**
     * The source the node was written in.
     */
    val source: Source
        get() = input.source

    /**
     * The located characters as they were lexed, without the characters of the source that were not part of
     * the node's content, such as the `> ` of the lines of a block quote.
     */
    val readableText: String
        get() = input.text(start, endExclusive)

    /**
     * Where the node was written, for people to read, as a stack trace: the position of the node,
     * followed by the positions of the function calls whose expansion led to it, innermost first.
     * Each position is `path:line:column`, with lines and columns starting from 1.
     * Only places within files are listed: text that is not in a file, such as the result of an evaluated
     * expression, has no position people can look up, so it is skipped in favor of the call that produced it.
     * @return the positions, empty if neither this location nor any call it was expanded from lies in a file
     */
    fun stackTrace(): List<String> =
        positionsInFiles()
            .map { (file, coordinates) -> "${file.path}:${coordinates.line + 1}:${coordinates.column + 1}" }
            .toList()

    /**
     * @return this location and its enclosing call expansions, innermost first
     */
    fun chain(): Sequence<SourceLocation> = generateSequence(this) { it.expandedFrom }

    /**
     * @return the innermost location in [chain] belonging to [source] (by identity), if any
     */
    fun frameIn(source: Source): SourceLocation? = chain().firstOrNull { it.source === source }

    /**
     * @return the file and the coordinates of the start of this location and of each call it was expanded from,
     *         innermost first, skipping those that do not lie in a file
     */
    private fun positionsInFiles(): Sequence<Pair<Source.File, TokenCoordinates>> =
        chain().mapNotNull { location ->
            (location.source as? Source.File)?.let { it to it.coordinatesAt(location.start) }
        }

    /**
     * @return this location in a consumable form, with file, coordinates and text
     */
    fun resolve(): ResolvedSourceLocation =
        ResolvedSourceLocation(
            path = (source as? Source.File)?.path,
            sourceText = source.text,
            range = start until endExclusive,
            start = source.coordinatesAt(start),
            end = source.coordinatesAt(endExclusive),
            readableText = readableText,
            expandedFrom = expandedFrom?.resolve(),
        )
}

/**
 * A [SourceLocation] in a consumable form.
 * @param path path of the file the location lies in, or `null` if it does not lie in a file
 * @param sourceText the whole text the location lies in, with line separators normalized to `\n`
 * @param range range of the location within [sourceText]
 * @param start line and column of the first character, both starting from 0
 * @param end line and column just past the last character, both starting from 0
 * @param readableText the located characters as they were lexed: [text] without the characters of the source
 *                     that were not part of the node's content, such as the `> ` of the lines of a block quote
 * @param expandedFrom resolved location of the function call that produced the located content, if any
 */
class ResolvedSourceLocation(
    val path: String?,
    val sourceText: String,
    val range: IntRange,
    val start: TokenCoordinates,
    val end: TokenCoordinates,
    val readableText: String,
    val expandedFrom: ResolvedSourceLocation?,
) {
    /**
     * The located portion of [sourceText], as it is written.
     */
    val text: String
        get() = sourceText.substring(range)
}

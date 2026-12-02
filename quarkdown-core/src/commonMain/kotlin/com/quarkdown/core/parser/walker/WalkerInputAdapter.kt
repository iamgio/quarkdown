package com.quarkdown.core.parser.walker

import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.slice
import com.quarkdown.core.util.view

/**
 * How a walker turns the offsets it reports, relative to the text it walks, into positions and inputs.
 * The walked text is either plain text, walked as it is ([PlainWalkerPositions]),
 * or the readable characters of an input ([WalkerInputAdapter]).
 */
internal interface WalkerPositions {
    /**
     * @param offset offset within the walked text, from 0 to its length included
     * @return the corresponding position
     */
    fun toPosition(offset: Int): Int

    /**
     * @param offset offset within the walked text just past a walked character, from 1 to its length included,
     *               or 0 for an empty extent at the start
     * @return the position just past that character. Unlike [toPosition], it never moves past a gap
     *         that follows the character, so an extent ends where its last character does
     */
    fun toEndPosition(offset: Int): Int = if (offset == 0) toPosition(0) else toPosition(offset - 1) + 1

    /**
     * @param range range of offsets within the walked text
     * @return the walked characters in [range], as an input
     */
    fun toInput(range: IntRange): SourceInput
}

/**
 * The positions of a walk over plain text that is not part of any source: offsets are positions in that text,
 * and each value is an input of its own. The text is never copied as a whole.
 * @param text the walked text
 */
internal class PlainWalkerPositions(
    private val text: CharSequence,
) : WalkerPositions {
    override fun toPosition(offset: Int): Int = offset

    override fun toInput(range: IntRange): SourceInput = SourceInput.of(text.subSequence(range.first, range.last + 1))
}

/**
 * Adapts a [SourceInput] to the walkers, whose grammar engine tokenizes a contiguous [CharSequence].
 *
 * The walker reads [text]: the readable characters of [input] from [from] to its end, as one contiguous text.
 * Offsets the walker reports are relative to [text] and are converted back to absolute positions by [toPosition].
 *
 * [text] is a view, so creating an adapter costs the same however much of the input follows [from].
 * When the input has no gap after [from] (the common case), it is a view over the source,
 * and the conversion is an addition. Otherwise, it is a view over the readable text of the input,
 * which is built once per input.
 * @param input the input to walk
 * @param from absolute position the walk starts at
 */
internal class WalkerInputAdapter(
    val input: SourceInput,
    val from: Int,
) : WalkerPositions {
    /**
     * Whether the walked text is contiguous in the source.
     */
    private val isContiguous: Boolean = maxOf(0, input.rangeAtOrBefore(from)) >= input.ranges.lastIndex

    /**
     * Amount of readable characters of the input before [from].
     */
    private val base: Int = if (isContiguous) 0 else input.readableIndexOf(from)

    /**
     * The text the walker reads: a view over the source, or over the input's readable text.
     */
    val text: CharSequence =
        if (isContiguous) {
            input.source.text.view(minOf(from, input.end), input.end)
        } else {
            input.text.view(base, input.text.length)
        }

    /**
     * @param offset offset within [text], from 0 to its length included
     * @return the absolute position of [offset]
     */
    override fun toPosition(offset: Int): Int = if (isContiguous) from + offset else input.positionOfReadable(base + offset)

    override fun toInput(range: IntRange): SourceInput = input.slice(toPosition(range.first), toEndPosition(range.last + 1))
}

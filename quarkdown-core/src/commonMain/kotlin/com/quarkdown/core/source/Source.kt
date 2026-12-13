package com.quarkdown.core.source

import com.quarkdown.core.lexer.TokenCoordinates
import com.quarkdown.core.util.normalizeLineSeparators
import okio.Path.Companion.toPath

/**
 * Something that can be lexed: a file, or text produced at runtime.
 *
 * Every token and every node location refers to positions in the [text] of a source.
 * Line separators are normalized once, when the source is created, so that positions mean the same thing
 * to every lexer and every consumer of locations.
 * @see SourceInput
 */
sealed interface Source {
    /**
     * The whole text of the source, with line separators normalized to `\n`.
     */
    val text: String

    /**
     * Positions of the first character of each line of [text].
     */
    val lineStarts: List<Int>

    /**
     * @param position position of a character within [text], or its length
     * @return the line and column [position] lies at, both starting from 0
     */
    fun coordinatesAt(position: Int): TokenCoordinates {
        val line = lineStarts.binarySearch(position).let { if (it >= 0) it else -it - 2 }
        return TokenCoordinates(line, column = position - lineStarts[line])
    }

    /**
     * A source file.
     * @param path path of the file, preferably absolute
     * @param content content of the file, with any line separator
     */
    data class File(
        val path: String,
        private val content: String,
    ) : Source {
        override val text: String = content.normalized()

        override val lineStarts: List<Int> by lazy { text.lineStarts() }

        /**
         * The name of the file, including its extension.
         */
        val name: String
            get() = path.toPath().name

        override fun toString(): String = "File($path)"
    }

    /**
     * Text that was not read from a file, such as a string computed by a function,
     * or a pipeline input supplied without a path.
     * @param content the text, with any line separator
     */
    data class Generated(
        private val content: String,
    ) : Source {
        override val text: String = content.normalized()

        override val lineStarts: List<Int> by lazy { text.lineStarts() }

        override fun toString(): String = "Generated(${text.length} characters)"
    }
}

/**
 * @return the position of the first character of each line of this text
 */
private fun String.lineStarts(): List<Int> = listOf(0) + indices.filter { this[it] == '\n' }.map { it + 1 }

/**
 * @return this text with normalized line separators, or this very text if it has none to normalize
 */
private fun String.normalized(): String = normalizeLineSeparators().toString()

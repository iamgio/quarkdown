package com.quarkdown.core.lexer

import com.quarkdown.core.lexer.tokens.PlainTextToken
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.slice
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests for [TokenCache].
 */
class TokenCacheTest {
    private val lexed = mutableListOf<SourceInput>()

    /**
     * A lexer that produces one token per readable character, at its position, recording each lexed input.
     */
    private fun newLexer(input: SourceInput): Lexer {
        lexed += input
        return object : Lexer {
            override val input = input

            override fun tokenize() =
                (input.start until input.end).asSequence().filter(input::isReadable).map {
                    PlainTextToken(TokenData(input[it].toString(), it..it, input))
                }
        }
    }

    private val cache = TokenCache(::newLexer)

    private fun tokens(input: SourceInput) = cache.getOrLex(input).toList()

    private fun texts(input: SourceInput) = tokens(input).map { it.data.text }

    @Test
    fun `lexes an input`() {
        assertEquals(listOf("a", "b"), texts(SourceInput.of("ab")))
    }

    @Test
    fun `lexes a repeated input once`() {
        val input = SourceInput.of("ab")
        repeat(3) { assertEquals(listOf("a", "b"), texts(input)) }
        assertEquals(1, lexed.size)
    }

    @Test
    fun `lexes distinct inputs separately`() {
        assertEquals(listOf("a"), texts(SourceInput.of("a")))
        assertEquals(listOf("b"), texts(SourceInput.of("b")))
        assertEquals(2, lexed.size)
    }

    @Test
    fun `equal text at different places of a file is lexed separately, at its own position`() {
        val file = SourceInput.of(Source.File("f.qd", "ab ab"))
        val first = tokens(file.slice(0, 2))
        val second = tokens(file.slice(3, 5))
        assertEquals(listOf(0, 1), first.map { it.data.position.first })
        assertEquals(listOf(3, 4), second.map { it.data.position.first })
        assertEquals(2, lexed.size)
    }

    @Test
    fun `equal generated text shares its tokens`() {
        texts(SourceInput.of("ab"))
        texts(SourceInput.of(Source.Generated("ab")))
        assertEquals(1, lexed.size)
    }
}

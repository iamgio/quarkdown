package com.quarkdown.stdlib

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * [Encoding] module tests.
 */
class EncodingTest {
    @Test
    fun `base64 encodes and decodes`() {
        assertEquals("SGVsbG8sIHdvcmxkIQ==", encode("Hello, world!", EncodingFormat.BASE64).unwrappedValue)
        assertEquals("Hello, world!", decode("SGVsbG8sIHdvcmxkIQ==", EncodingFormat.BASE64).unwrappedValue)
        assertEquals("Hello, world!", decode("SGVsbG8sIHdvcmxkIQ", EncodingFormat.BASE64).unwrappedValue)
        assertEquals("", encode("", EncodingFormat.BASE64).unwrappedValue)
        assertEquals("", decode("", EncodingFormat.BASE64).unwrappedValue)
    }

    @Test
    fun `base64url uses url-safe alphabet`() {
        // UTF-8 bytes of "??>>" produce "Pz8+Pg==" in standard Base64 and "Pz8-Pg==" in URL-safe Base64.
        assertEquals("Pz8+Pg==", encode("??>>", EncodingFormat.BASE64).unwrappedValue)
        assertEquals("Pz8-Pg==", encode("??>>", EncodingFormat.BASE64_URL).unwrappedValue)
        assertEquals("??>>", decode("Pz8-Pg==", EncodingFormat.BASE64_URL).unwrappedValue)
        assertEquals("??>>", decode("Pz8-Pg", EncodingFormat.BASE64_URL).unwrappedValue)
    }

    @Test
    fun `hex encodes lowercase and decodes case-insensitively`() {
        assertEquals("48656c6c6f", encode("Hello", EncodingFormat.HEX).unwrappedValue)
        assertEquals("Hello", decode("48656c6c6f", EncodingFormat.HEX).unwrappedValue)
        assertEquals("Hello", decode("48656C6C6F", EncodingFormat.HEX).unwrappedValue)
        assertEquals("", encode("", EncodingFormat.HEX).unwrappedValue)
        assertEquals("", decode("", EncodingFormat.HEX).unwrappedValue)
    }

    @Test
    fun `url percent-encodes and decodes preserving plus literally`() {
        assertEquals("Hello%2C%20world%21", encode("Hello, world!", EncodingFormat.URL).unwrappedValue)
        assertEquals("Hello, world!", decode("Hello%2C%20world%21", EncodingFormat.URL).unwrappedValue)
        assertEquals("a%2Bb", encode("a+b", EncodingFormat.URL).unwrappedValue)
        assertEquals("a+b", decode("a%2Bb", EncodingFormat.URL).unwrappedValue)
        assertEquals("a+b", decode("a+b", EncodingFormat.URL).unwrappedValue)
        assertEquals("A", decode("%41", EncodingFormat.URL).unwrappedValue)
        assertEquals("\uFFFD", decode("%EF%BF%BD", EncodingFormat.URL).unwrappedValue)
    }

    @Test
    fun `all formats round-trip ascii, symbols, and unicode`() {
        val samples =
            listOf(
                "",
                "Quarkdown",
                "a+b/c=d?e&f#g h",
                "caffè ☕ 日本語 🚀",
            )

        for (format in EncodingFormat.entries) {
            for (sample in samples) {
                val encoded = encode(sample, format).unwrappedValue
                val decoded = decode(encoded, format).unwrappedValue
                assertEquals(sample, decoded, "Round-trip failed for $format on '$sample'")
            }
        }
    }

    @Test
    fun `decode rejects malformed inputs and invalid utf-8`() {
        assertFailsWith<IllegalArgumentException> { decode("!!!not-base64!!!", EncodingFormat.BASE64) }
        assertFailsWith<IllegalArgumentException> { decode("abcde", EncodingFormat.BASE64) }
        assertFailsWith<IllegalArgumentException> { decode("Pz8+Pg==", EncodingFormat.BASE64_URL) }
        // Valid Base64 for bytes [0xFF, 0xFF], which is invalid UTF-8.
        assertFailsWith<IllegalArgumentException> { decode("//8=", EncodingFormat.BASE64) }

        assertFailsWith<IllegalArgumentException> { decode("zzzz", EncodingFormat.HEX) }
        assertFailsWith<IllegalArgumentException> { decode("abc", EncodingFormat.HEX) }
        assertFailsWith<IllegalArgumentException> { decode("ffff", EncodingFormat.HEX) }

        assertFailsWith<IllegalArgumentException> { decode("%ZZ", EncodingFormat.URL) }
        assertFailsWith<IllegalArgumentException> { decode("abc%", EncodingFormat.URL) }
        assertFailsWith<IllegalArgumentException> { decode("abc%2", EncodingFormat.URL) }
    }
}

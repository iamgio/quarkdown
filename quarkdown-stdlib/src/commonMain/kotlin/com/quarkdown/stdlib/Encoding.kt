@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.function.quarkdownName
import com.quarkdown.core.function.reflect.annotation.LikelyChained
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.Base64Codec
import com.quarkdown.stdlib.internal.HexCodec
import com.quarkdown.stdlib.internal.TextCodec
import com.quarkdown.stdlib.internal.UrlCodec
import kotlin.io.encoding.Base64

/**
 * Supported text encoding formats for [encode] and [decode].
 *
 * @param codec bidirectional codec implementing this format
 */
enum class EncodingFormat(
    private val codec: TextCodec,
) {
    /** Standard Base64 encoding (RFC 4648 §4) over UTF-8 bytes. */
    BASE64(Base64Codec(Base64.Default)),

    /** URL- and filename-safe Base64 encoding (RFC 4648 §5) over UTF-8 bytes. */
    BASE64_URL(Base64Codec(Base64.UrlSafe)),

    /** Lowercase hexadecimal encoding over UTF-8 bytes. Decoding accepts both uppercase and lowercase. */
    HEX(HexCodec),

    /** Percent-encoding for URL components, encoding spaces as `%20`. */
    URL(UrlCodec),
    ;

    /** Encodes [input] using this format. */
    fun encode(input: String): String = codec.encode(input)

    /**
     * Decodes [input] using this format.
     * @throws IllegalArgumentException if [input] cannot be decoded in this format
     */
    fun decode(input: String): String =
        try {
            codec.decode(input)
        } catch (e: Exception) {
            val detail = e.message?.let { ": $it" }.orEmpty()
            throw IllegalArgumentException("Failed to decode $quarkdownName input$detail", e)
        }
}

/**
 * Encodes a string into the specified [format].
 *
 * ```
 * .encode {Hello, world!} format:{base64} <!-- SGVsbG8sIHdvcmxkIQ== -->
 * ```
 *
 * ```
 * .encode {Hello, world!} format:{url} <!-- Hello%2C%20world%21 -->
 * ```
 *
 * ```
 * .encode {Hello, world!} {base64}::decode {base64} <!-- Hello, world! -->
 * ```
 *
 * @param string string to encode
 * @param format target encoding format
 * @return the encoded string
 * @see decode
 * @wiki encoding
 */
@QFunction
@LikelyChained
fun encode(
    string: String,
    @LikelyNamed format: EncodingFormat,
): StringValue = format.encode(string).wrappedAsValue()

/**
 * Decodes a string from the specified [format] back into plain text.
 *
 * ```
 * .decode {SGVsbG8sIHdvcmxkIQ==} format:{base64} <!-- Hello, world! -->
 * ```
 *
 * ```
 * .decode {48656c6c6f} format:{hex} <!-- Hello -->
 * ```
 *
 * ```
 * .encode {Hello, world!} {base64}::decode {base64} <!-- Hello, world! -->
 * ```
 *
 * @param string encoded string to decode
 * @param format encoding format of [string]
 * @return the decoded string
 * @throws IllegalArgumentException if [string] is not valid for [format]
 * @see encode
 * @wiki encoding
 */
@QFunction
@LikelyChained
fun decode(
    string: String,
    @LikelyNamed format: EncodingFormat,
): StringValue = format.decode(string).wrappedAsValue()

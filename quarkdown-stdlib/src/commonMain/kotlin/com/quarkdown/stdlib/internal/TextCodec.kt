package com.quarkdown.stdlib.internal

import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.encodeURLParameter
import kotlin.io.encoding.Base64

/**
 * Bidirectional string codec for encoding and decoding text in a specific format.
 */
internal interface TextCodec {
    /**
     * Encodes [input] into this codec's representation.
     *
     * @param input plain text to encode
     * @return the encoded string
     */
    fun encode(input: String): String

    /**
     * Decodes [input] from this codec's representation back into plain text.
     *
     * @param input encoded string to decode
     * @return the decoded plain text
     */
    fun decode(input: String): String
}

/**
 * Base class for byte-oriented codecs operating on UTF-8 bytes.
 */
internal abstract class Utf8ByteCodec : TextCodec {
    protected abstract fun encodeBytes(bytes: ByteArray): String

    protected abstract fun decodeBytes(input: String): ByteArray

    override fun encode(input: String): String = encodeBytes(input.encodeToByteArray())

    override fun decode(input: String): String = decodeBytes(input).decodeToString(throwOnInvalidSequence = true)
}

/**
 * Base64 codec backed by a [Base64] alphabet (standard or URL-safe).
 * Emits padded output on [encode] and accepts both padded and unpadded input on [decode].
 */
internal class Base64Codec(
    private val encoder: Base64,
) : Utf8ByteCodec() {
    private val decoder: Base64 = encoder.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

    override fun encodeBytes(bytes: ByteArray): String = encoder.encode(bytes)

    override fun decodeBytes(input: String): ByteArray = decoder.decode(input)
}

/**
 * Hexadecimal codec emitting lowercase hex digits and accepting both lowercase and uppercase on decode.
 */
internal object HexCodec : Utf8ByteCodec() {
    override fun encodeBytes(bytes: ByteArray): String = bytes.toHexString()

    override fun decodeBytes(input: String): ByteArray = input.hexToByteArray()
}

/**
 * Percent-encoding codec for URL components (RFC 3986 style: spaces encode as `%20`, `+` is preserved literally).
 */
internal object UrlCodec : TextCodec {
    override fun encode(input: String): String = input.encodeURLParameter(spaceToPlus = false)

    override fun decode(input: String): String = input.decodeURLQueryComponent(plusIsSpace = false)
}

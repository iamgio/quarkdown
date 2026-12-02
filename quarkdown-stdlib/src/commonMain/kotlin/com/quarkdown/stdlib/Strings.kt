@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.function.reflect.annotation.LikelyChained
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.IterableValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.util.StringCase
import com.quarkdown.core.util.case
import com.quarkdown.core.util.node.toPlainText
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * Concatenates two strings if a condition is met.
 *
 * ```
 * .concatenate {abc} with:{def} <!-- abcdef -->
 * ```
 *
 * ```
 * .var {condition} {no}
 *
 * .concatenate {abc} with:{def} if:{.condition} <!-- abc -->
 * ```
 *
 * @param a first string
 * @param b string to append to [a]
 * @param condition whether to append [b]. Useful to append it conditionally
 * @return [a] followed by [b] if [condition] is true, [a] alone otherwise
 */
@QFunction
@LikelyChained
fun concatenate(
    a: String,
    @Name("with") b: String,
    @Name("if") condition: Boolean = true,
): StringValue =
    when {
        condition -> a + b
        else -> a
    }.wrappedAsValue()

/**
 * Converts a string to uppercase.
 *
 * Example: `Hello, World!` -> `HELLO, WORLD!`
 *
 * @param string string to convert
 * @return a new uppercase string
 */
@QFunction
@LikelyChained
fun uppercase(string: String) = string.case(StringCase.Upper).wrappedAsValue()

/**
 * Converts a string to lowercase.
 *
 * Example: `Hello, World!` -> `hello, world!`
 *
 * @param string string to convert
 * @return a new lowercase string
 */
@QFunction
@LikelyChained
fun lowercase(string: String) = string.case(StringCase.Lower).wrappedAsValue()

/**
 * Capitalizes the first character of a string. The other characters are left unchanged.
 *
 * Example: `hello, world!` -> `Hello, world!`
 *
 * @param string string to capitalize
 * @return a new string with its first character capitalized
 */
@QFunction
@LikelyChained
fun capitalize(string: String) = string.case(StringCase.Capitalize).wrappedAsValue()

/**
 * Checks whether a string is empty, that is, it has no characters.
 *
 * @param string string to check
 * @return `true` if the string is empty, `false` otherwise
 */
@QFunction
@LikelyChained
@Name("isempty")
fun isEmpty(string: String) = string.isEmpty().wrappedAsValue()

/**
 * Checks whether a string has at least one character.
 *
 * @param string string to check
 * @return `true` if the string is not empty, `false` otherwise
 * @see isEmpty
 */
@QFunction
@Name("isnotempty")
@LikelyChained
fun isNotEmpty(string: String) = string.isNotEmpty().wrappedAsValue()

/**
 * Checks whether a string starts with a given prefix.
 *
 * ```
 * .startswith {Quarkdown} {quark} ignorecase:{yes} <!-- True -->
 * ```
 *
 * @param string string to check
 * @param prefix prefix to look for
 * @param ignoreCase whether uppercase and lowercase letters are considered equal
 * @return `true` if the string starts with the prefix, `false` otherwise
 */
@QFunction
@Name("startswith")
@LikelyChained
fun startsWith(
    string: String,
    prefix: String,
    @Name("ignorecase") ignoreCase: Boolean = false,
) = string.startsWith(prefix, ignoreCase).wrappedAsValue()

/**
 * Splits a string into a collection of its parts, delimited by [separator].
 *
 * ```
 * .split {A, B, C}::foreach
 *     The part is .1
 * ```
 *
 * ```
 * .var {date} {2026-10-24}
 *
 * .date::split separator:{-}::first <!-- 2026 -->
 * ```
 *
 * @param string string to split
 * @param separator string that delimits the parts. Defaults to `, `
 * @return a new collection containing the parts of [string], in order. An empty string produces an empty collection
 */
@QFunction
@LikelyChained
fun split(
    string: String,
    @LikelyNamed separator: String = ", ",
): IterableValue<StringValue> =
    string
        .takeIf { it.isNotEmpty() }
        ?.split(separator)
        .orEmpty()
        .map { it.wrappedAsValue() }
        .wrappedAsValue()

/**
 * Converts inline Markdown content to plain text, removing any formatting.
 *
 * Example: `Hello, **world**!` -> `Hello, world!`
 *
 * @param content inline content to convert
 * @return the text of [content], without formatting
 */
@QFunction
@Name("plaintext")
fun toPlainText(content: InlineMarkdownContent): StringValue = content.children.toPlainText().wrappedAsValue()

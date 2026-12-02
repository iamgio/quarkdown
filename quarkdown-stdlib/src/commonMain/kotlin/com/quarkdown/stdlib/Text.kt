@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.InlineContent
import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.base.inline.CodeSpan
import com.quarkdown.core.ast.base.inline.LineBreak
import com.quarkdown.core.ast.base.inline.Link
import com.quarkdown.core.ast.quarkdown.inline.TextTransform
import com.quarkdown.core.ast.quarkdown.inline.TextTransformData
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.InlineMarkdownContentValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.factory.ValueFactory
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.misc.color.Color
import com.quarkdown.core.util.node.toPlainText
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.replaceMatches

/**
 * Formats a piece of text, beyond what Markdown syntax allows.
 *
 * ```
 * This is .text {important} size:{large} weight:{bold} color:{red} information.
 * ```
 *
 * @param text text to format
 * @param size font size, relative to the surrounding text. Unchanged if unset
 * @param weight font weight, such as `bold`. Unchanged if unset
 * @param style font style, such as `italic`. Unchanged if unset
 * @param decoration text decoration, such as `underline` or `strikethrough`. None if unset
 * @param case letter case transformation, such as `uppercase`. Unchanged if unset
 * @param variant font variant, such as `smallcaps`. Unchanged if unset
 * @param script vertical position: `sub` for subscript, `sup` for superscript. Unchanged if unset
 * @param color text color. Unchanged if unset
 * @param url URL to link the text to. If empty, the text itself is used as the URL
 * @param className CSS class to assign to the text, for custom styling via [css]
 * @return the formatted text
 */
@QFunction
fun text(
    @Body text: InlineMarkdownContent,
    @LikelyNamed size: TextTransformData.Size? = null,
    @LikelyNamed weight: TextTransformData.Weight? = null,
    @LikelyNamed style: TextTransformData.Style? = null,
    @LikelyNamed decoration: TextTransformData.Decoration? = null,
    @LikelyNamed case: TextTransformData.Case? = null,
    @LikelyNamed variant: TextTransformData.Variant? = null,
    @LikelyNamed script: TextTransformData.Script? = null,
    @LikelyNamed color: Color? = null,
    @LikelyNamed url: String? = null,
    @Name("classname") className: String? = null,
): NodeValue {
    val transform =
        TextTransform(
            TextTransformData(size, weight, style, decoration, case, variant, script, color),
            className,
            text.children,
        )

    return when {
        // If URL is specified, wrap the text in a link
        url != null -> {
            Link(
                listOf(transform),
                url = url.takeIf { it.isNotBlank() } ?: text.children.toPlainText(),
                title = null,
            )
        }

        else -> {
            transform
        }
    }.wrappedAsValue()
}

/**
 * Breaks the line, continuing the text on the next line within the same paragraph.
 * This is equivalent to ending a line with two spaces in Markdown, but visible and explicit.
 *
 * ```
 * First line .br Second line
 * ```
 *
 * @return the line break
 */
@QFunction
@Name("br")
fun lineBreak() = LineBreak.wrappedAsValue()

/**
 * Displays inline code, like text between backticks.
 * Unlike backticks, function calls within [text] are evaluated.
 *
 * ```
 * .var {command} {quarkdown c main.qd}
 *
 * Run .codespan {.command} to compile.
 * ```
 *
 * @param text code to display
 * @return the inline code
 */
@QFunction
@Name("codespan")
fun codeSpan(text: String) = CodeSpan(text).wrappedAsValue()

/**
 * Replaces each part of a text that matches a regular expression, for instance to highlight specific words.
 *
 * Existing formatting, such as links and emphasis, is preserved.
 * A match cannot span across differently formatted parts, such as `**bold** and plain` text.
 *
 *
 * ```
 * .match {Quarkdown takes its name from quarks} pattern:{[Qq]uark(down|s)?}
 *     match:
 *     **.match**
 * ```
 *
 * Output:
 *
 * > **Quarkdown** takes its name from **quarks**
 *
 * @param content text to search in
 * @param pattern regular expression to search for. If empty, [content] is returned unchanged
 * @param replacement content to replace each match with. Accepts 1 parameter: the matched text
 * @return [content], with every match replaced
 * @throws IllegalArgumentException if [pattern] is not a valid regular expression
 */
@QFunction
fun match(
    content: InlineMarkdownContent,
    pattern: String,
    @Body replacement: Lambda,
): NodeValue {
    val regex =
        try {
            pattern.toRegex()
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid regular expression: $pattern", e)
        }

    val replacementAction: (String) -> InlineContent = { matched ->
        replacement
            .invoke<InlineMarkdownContent, InlineMarkdownContentValue>(
                matched.wrappedAsValue(),
            ) { ValueFactory.inlineMarkdown(it, replacement.parentContext) }
            .unwrappedValue.children
    }
    val children =
        when {
            pattern.isEmpty() -> content.children
            else -> content.children.flatMap { it.replaceMatches(regex, replacementAction) }
        }
    return NodeValue(InlineMarkdownContent(children))
}

private const val LOREM_IPSUM =
    "Lorem ipsum dolor sit amet, consectetur adipiscing elit. Aliquam aliquet ut erat nec suscipit. Mauris " +
        "vitae massa eu leo molestie ullamcorper. Fusce ornare neque quis faucibus laoreet. Pellentesque mauris " +
        "sapien, pretium sed leo vitae, aliquam suscipit dolor. Aenean egestas congue rutrum. Nunc eget eros eu " +
        "justo fringilla lobortis efficitur non est. In ultrices lectus ac iaculis cursus. Phasellus at luctus " +
        "nibh, non porttitor ex. Vestibulum ligula metus, dignissim ac nisi non, tristique hendrerit purus."

/**
 * Generates a paragraph of *Lorem ipsum* placeholder text, useful to preview layouts.
 * The text is always the same.
 *
 * @return the placeholder text
 */
@QFunction
@Name("loremipsum")
fun loremIpsum() = LOREM_IPSUM.wrappedAsValue()

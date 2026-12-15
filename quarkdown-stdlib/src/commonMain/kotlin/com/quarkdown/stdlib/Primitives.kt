@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.AstGroup
import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.MarkdownContent
import com.quarkdown.core.ast.base.block.Code
import com.quarkdown.core.ast.base.block.Heading
import com.quarkdown.core.ast.base.block.Paragraph
import com.quarkdown.core.ast.base.inline.Image
import com.quarkdown.core.ast.base.inline.Link
import com.quarkdown.core.ast.quarkdown.block.Figure
import com.quarkdown.core.ast.quarkdown.block.Math
import com.quarkdown.core.ast.quarkdown.block.PageBreak
import com.quarkdown.core.ast.quarkdown.inline.MathSpan
import com.quarkdown.core.context.Context
import com.quarkdown.core.document.size.Size
import com.quarkdown.core.function.call.FunctionCall
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyBody
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.data.EvaluableString
import com.quarkdown.core.function.value.data.Range
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.processor.annotation.Spread

/**
 * Wraps the root content of a document or subdocument.
 *
 * Extending this function via [extend] wraps the entire document and every subdocument it spawns:
 *
 * ```markdown
 * .extend {document}
 *     content:
 *     .super
 *         .footer {Copyright 2026}
 *
 *         .content
 * ```
 *
 * @param content root content of the document
 * @return the document content
 */
@QFunction
fun document(
    @Body content: MarkdownContent,
): NodeValue = AstGroup(content.children).wrappedAsValue()

/**
 * Creates a heading, like `#`, `##` and so on, with fine-grained control over its behavior:
 * numbering, page breaks, table of contents, and cross-reference ID.
 *
 * Example:
 * ```markdown
 * .heading {My heading} depth:{2} numbered:{no}
 * ```
 *
 * Since this function backs the `#` syntax, extending it via [extend] affects all headings in the document:
 *
 * ```markdown
 * .extend {heading} where:{depth: .depth::equals {1}}
 *     content:
 *     .super foreground:{blue}
 *         *.content*
 * ```
 *
 * @param content text of the heading
 * @param depth depth of the heading, from 1 (`#`) to 6 (`######`). For an invisible heading, see [marker]
 * @param customId ID to cross-reference the heading via [reference]. If unset, it is generated from the text
 * @param canTrackLocation whether the heading is numbered, according to the format set via [numbering]
 * @param includeInTableOfContents whether the heading appears in the table of contents and navigation sidebar,
 *                                 independently of [canTrackLocation]
 * @param canBreakPage whether the heading can start a new page, according to [autoPageBreak]
 * @return the heading
 * @throws IllegalArgumentException if [depth] is not in the 1-6 range
 */
@QFunction
fun heading(
    @Body content: InlineMarkdownContent,
    @LikelyNamed depth: Int,
    @Name("ref") customId: String? = null,
    @Name("numbered") canTrackLocation: Boolean = true,
    @Name("indexed") includeInTableOfContents: Boolean = true,
    @Name("breakpage") canBreakPage: Boolean = true,
    @Spread style: StyleOptions = StyleOptions.DEFAULT,
): NodeValue {
    require(depth in Heading.MIN_DEPTH..Heading.MAX_DEPTH) {
        "Heading depth must be between ${Heading.MIN_DEPTH} and ${Heading.MAX_DEPTH}, but got $depth."
    }

    return Heading(
        depth = depth,
        text = content.children,
        customId = customId,
        canBreakPage = canBreakPage,
        canTrackLocation = canTrackLocation,
        excludeFromTableOfContents = !includeInTableOfContents,
        style = style.toNodeStyle(),
    ).let(::NodeValue)
}

/**
 * Creates a paragraph, which can be styled.
 *
 * ```markdown
 * .paragraph foreground:{gray}
 *     This paragraph is gray.
 * ```
 *
 * Since this function backs regular paragraphs, extending it via [extend] affects all paragraphs in the document:
 *
 * ```markdown
 * .extend {paragraph}
 *     .super foreground:{gray}
 * ```
 *
 * @param content text of the paragraph
 * @return the paragraph
 */
@QFunction
fun paragraph(
    @Body content: InlineMarkdownContent,
    @Spread style: StyleOptions = StyleOptions.DEFAULT,
) = Paragraph(
    text = content.children,
    style = style.toNodeStyle(),
).wrappedAsValue()

/**
 * Creates a link, like `[label](url "title")`, which can be styled.
 *
 * ```markdown
 * .link url:{https://quarkdown.com}
 *     Quarkdown
 * ```
 *
 * Since this function backs the `[label](url)` syntax, extending it via [extend] affects all links in the document:
 *
 * ```markdown
 * .extend {link} where:{url: .url::startswith {https://}}
 *     .super foreground:{blue}
 * ```
 *
 * @param content text of the link
 * @param url URL or path the link points to. Links to `.qd` and `.md` files point to subdocuments
 * @param title tooltip displayed when hovering over the link
 * @return the link
 */
@QFunction
fun link(
    @Injected context: Context,
    @Body content: InlineMarkdownContent,
    url: String,
    @LikelyNamed title: InlineMarkdownContent? = null,
    @Spread style: StyleOptions = StyleOptions.DEFAULT,
) = Link(
    label = content.children,
    url = url,
    title = title?.children,
    fileSystem = context.fileSystem,
    style = style.toNodeStyle(),
).wrappedAsValue()

/**
 * Displays an image, like `![label](url "title")`, with fine-grained control over its properties.
 *
 * Example:
 * ```markdown
 * .image {image.png} label:{An image}
 *
 * .image {photo.jpg} label:{A photo} title:{A beautiful photo} width:{200px}
 * ```
 *
 * @param url path or URL of the image. Relative paths are resolved from the current file's location
 * @param label alternative text, read by screen readers and displayed if the image cannot be loaded
 * @param title text used as both the tooltip and the caption
 * @param width width of the image. If only one of [width] and [height] is set, the other scales proportionally
 * @param height height of the image. If only one of [width] and [height] is set, the other scales proportionally
 * @param referenceId ID to cross-reference the image via [reference]
 * @param wrapInFigure whether to display the image as a standalone block, with its caption, as a [figure].
 *                     If `false`, the image is inline, and no caption is displayed
 * @param usesMediaStorage whether the image is copied into the output directory, so that the output works on its own.
 *                         If `false`, [url] is used as-is, which is useful to reference a file that is published separately
 * @return the image
 */
@QFunction
fun image(
    @Injected context: Context,
    url: String,
    @LikelyNamed label: InlineMarkdownContent,
    @LikelyNamed title: InlineMarkdownContent? = null,
    @LikelyNamed width: Size? = null,
    @LikelyNamed height: Size? = null,
    @Name("ref") referenceId: String? = null,
    @Name("figure") wrapInFigure: Boolean = true,
    @Name("mediastorage") usesMediaStorage: Boolean = true,
): NodeValue {
    val image =
        Image(
            Link(
                label = label.children,
                url = url,
                title = title?.children,
                fileSystem = context.fileSystem,
            ),
            width = width,
            height = height,
            referenceId = referenceId,
            usesMediaStorage = usesMediaStorage,
        )
    return if (wrapInFigure) {
        Figure(
            child = image,
            caption = title?.children,
            referenceId = referenceId,
        )
    } else {
        image
    }.wrappedAsValue()
}

/**
 * Starts a new page, or a new slide in `slides` documents. This is equivalent to `<<<` on its own line,
 * but it can also be used within other function calls.
 *
 * ```markdown
 * .pagebreak
 * ```
 *
 * Since this function backs the `<<<` syntax, extending it via [extend] affects all page breaks in the document:
 *
 * ```markdown
 * .extend {pagebreak}
 *     .container border:{gray} borderstyle:{dashed}
 *
 *     .super
 * ```
 *
 * @return the page break
 */
@QFunction
@Name("pagebreak")
fun pageBreak() = PageBreak().wrappedAsValue()

/**
 * Displays a code block, with syntax highlighting.
 * Unlike fenced code blocks, function calls within [code] are evaluated,
 * so code can be loaded from a file via [read], for example.
 *
 * Example of a code block loaded from file via [read]:
 *
 * ```markdown
 * .code lang:{python} focus:{2..5}
 *     .read {snippet.py}
 * ```
 *
 * [callouts] annotate specific lines of code with explanations:
 *
 * ```markdown
 * .code lang:{javascript} callouts:{
 *     - 1: Declares the function.
 *     - 3: Builds the greeting.
 * }
 *     function greet() {
 *         const name = "World";
 *         return `Hello, ${name}!`;
 *     }
 * ```
 *
 * Since this function backs fenced code blocks, extending it via [extend] affects all code blocks in the document:
 *
 * ```markdown
 * .extend {code} where:{lang: .lang::equals {javascript}}
 *     .super linenumbers:{no}
 * ```
 *
 * @param language language of the code for syntax highlighting, such as `python`. If unset, it is detected automatically
 * @param caption caption of the code block
 * @param showLineNumbers whether to show line numbers
 * @param focusedLines lines to highlight, as a range of line numbers starting at 1, such as `2..5` or `3..`.
 *                     The other lines are dimmed. Requires [showLineNumbers] in HTML output
 * @param callouts Markdown list of `line: text` items, where `line` is a line number starting at 1.
 *                 Requires [showLineNumbers] in HTML output
 * @param referenceId ID to cross-reference the code block via [reference]
 * @param code code to display. Function calls within it are evaluated
 * @return the code block
 * @throws IllegalArgumentException if a callout line number is not a positive integer
 */
@QFunction
fun code(
    @Name("lang") language: String? = null,
    @LikelyNamed caption: InlineMarkdownContent? = null,
    @Name("linenumbers") showLineNumbers: Boolean = true,
    @Name("focus") focusedLines: Range? = null,
    @LikelyNamed callouts: Map<String, OutputValue<String>> = emptyMap(),
    @Name("ref") referenceId: String? = null,
    @LikelyBody code: EvaluableString,
): NodeValue =
    Code(
        content = code.content,
        language = language,
        showLineNumbers = showLineNumbers,
        focusedLines = focusedLines,
        callouts = codeCalloutsByLine(callouts),
        caption = caption?.children,
        referenceId = referenceId,
    ).wrappedAsValue()

/**
 * Validates and converts the raw callout dictionary of [code] into a map of
 * 1-based line numbers to their callout content, sorted by line number.
 * @param callouts raw callout dictionary, keyed by line number
 * @return a map of line numbers to callout content, sorted by line number
 * @throws IllegalArgumentException if a key is not a positive integer
 */
private fun codeCalloutsByLine(callouts: Map<String, OutputValue<String>>): Map<Int, String> =
    callouts
        .asSequence()
        .map { (rawLineNumber, content) ->
            val lineNumber =
                requireNotNull(rawLineNumber.toIntOrNull()) { "Callout keys must be integers, but got '$rawLineNumber'." }
            require(lineNumber > 0) { "Callout line numbers must be positive, but got $lineNumber." }
            lineNumber to content.unwrappedValue
        }.sortedBy { it.first }
        .toMap()

/**
 * Displays a TeX math expression, either inline, like `$ ... $`, or as a standalone block.
 * Unlike the `$` syntax, function calls within [content] are evaluated.
 *
 * ```markdown
 * .math {2 + 2}
 *
 * .math {E = mc^2} block:{yes} ref:{einstein}
 * ```
 *
 * Since this function backs the `$` syntax, extending it via [extend] affects all math expressions in the document:
 *
 * ```markdown
 * .extend {math} where:{block: .block::not}
 *     .super foreground:{gray}
 * ```
 *
 * @param content TeX expression
 * @param block whether the expression is displayed as a standalone block rather than inline.
 *              If unset, it is a block if the function call is on its own line, and inline otherwise
 * @param referenceId ID to cross-reference the expression via [reference]. Only applies to blocks, which are then numbered
 * @return the math expression
 */
@QFunction
fun math(
    @Injected call: FunctionCall<*>,
    @Body content: EvaluableString,
    @LikelyNamed block: Boolean? = null,
    @Name("ref") referenceId: String? = null,
    @Spread style: StyleOptions = StyleOptions.DEFAULT,
): NodeValue {
    val isBlock = block ?: call.sourceNode?.isBlock ?: false
    return when {
        isBlock -> {
            Math(
                expression = content.content,
                referenceId = referenceId,
                style = style.toNodeStyle(),
            ).wrappedAsValue()
        }

        else -> {
            MathSpan(
                expression = content.content,
                style = style.toNodeStyle(),
            ).wrappedAsValue()
        }
    }
}

/**
 * Displays content as a figure, a standalone block with an optional caption.
 *
 * ```markdown
 * .figure caption:{Monthly sales}
 *     .csv {sales.csv}
 * ```
 *
 * If either [caption] or [referenceId] is set, the figure is numbered according to the `figures` format of [numbering].
 *
 * Since this function backs standalone images, such as `![alt](url)` on its own line,
 * extending it via [extend] affects all of them:
 *
 * ```markdown
 * .extend {figure} where:{ref: .ref::equals {logo}}
 *     .container border:{1px solid gray}
 *         .super
 * ```
 *
 * @param caption caption of the figure
 * @param referenceId ID to cross-reference the figure via [reference]
 * @param body content of the figure, such as an image or a diagram
 * @return the figure
 */
@QFunction
fun figure(
    @LikelyNamed caption: InlineMarkdownContent? = null,
    @Name("ref") referenceId: String? = null,
    @Body body: MarkdownContent,
): NodeValue =
    Figure(
        body,
        caption = caption?.children,
        referenceId = referenceId,
    ).wrappedAsValue()

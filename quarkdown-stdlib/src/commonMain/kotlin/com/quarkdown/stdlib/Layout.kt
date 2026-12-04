@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.InlineContent
import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.MarkdownContent
import com.quarkdown.core.ast.attributes.style.NodeStyle
import com.quarkdown.core.ast.base.block.Table
import com.quarkdown.core.ast.dsl.buildInline
import com.quarkdown.core.ast.quarkdown.block.Box
import com.quarkdown.core.ast.quarkdown.block.Clipped
import com.quarkdown.core.ast.quarkdown.block.Collapse
import com.quarkdown.core.ast.quarkdown.block.Container
import com.quarkdown.core.ast.quarkdown.block.Landscape
import com.quarkdown.core.ast.quarkdown.block.Numbered
import com.quarkdown.core.ast.quarkdown.block.Stacked
import com.quarkdown.core.ast.quarkdown.inline.InlineCollapse
import com.quarkdown.core.ast.quarkdown.inline.TextTransformData
import com.quarkdown.core.ast.quarkdown.inline.Whitespace
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.localization.localizeOrDefault
import com.quarkdown.core.context.localization.localizeOrNull
import com.quarkdown.core.document.size.Size
import com.quarkdown.core.document.size.Sizes
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyBody
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.MarkdownContentValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.factory.ValueFactory
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.log.Log
import com.quarkdown.core.misc.color.Color
import com.quarkdown.core.util.node.toPlainText
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.processor.annotation.Spread

/**
 * Visual style options shared by functions that produce styleable elements.
 *
 * Sizes, such as [margin], accept 1 to 4 values as in CSS: `1cm` applies to all sides,
 * `1cm 2cm` to vertical and horizontal sides, and `1cm 2cm 3cm 4cm` to top, right, bottom, and left.
 *
 * @param foregroundColor text color. If unset, the theme's text color is used
 * @param backgroundColor background color. Transparent if unset
 * @param borderColor border color. If unset and [borderWidth] is set, the theme's border color is used
 * @param borderWidth border width, accepting 1 to 4 sizes. If unset and [borderColor] is set, a default width is used
 * @param borderStyle border style. Solid if unset and either [borderColor] or [borderWidth] is set
 * @param alignment horizontal alignment of the content. If unset, the parent's alignment is used
 * @param textAlignment alignment of the text. If unset, it follows [alignment]
 * @param margin space outside the border, accepting 1 to 4 sizes. None if unset
 * @param padding space between the border and the content, accepting 1 to 4 sizes. None if unset
 * @param cornerRadius roundness of the corners, accepting 1 to 4 sizes. Square corners if unset
 * @param fontSize font size, relative to the surrounding text. Unchanged if unset
 * @param fontWeight font weight, such as `bold`. Unchanged if unset
 * @param fontStyle font style, such as `italic`. Unchanged if unset
 * @param fontVariant font variant, such as `smallcaps`. Unchanged if unset
 * @param textDecoration text decoration, such as `underline` or `strikethrough`. None if unset
 * @param textCase letter case transformation, such as `uppercase`. Unchanged if unset
 */
data class StyleOptions(
    @Name("foreground") val foregroundColor: Color? = null,
    @Name("background") val backgroundColor: Color? = null,
    @Name("border") val borderColor: Color? = null,
    @Name("borderwidth") val borderWidth: Sizes? = null,
    @Name("borderstyle") val borderStyle: NodeStyle.BorderStyle? = null,
    @LikelyNamed val alignment: NodeStyle.Alignment? = null,
    @Name("textalignment") val textAlignment: NodeStyle.TextAlignment? = null,
    @Name("margin") val margin: Sizes? = null,
    @Name("padding") val padding: Sizes? = null,
    @Name("radius") val cornerRadius: Sizes? = null,
    @Name("fontsize") val fontSize: TextTransformData.Size? = null,
    @Name("fontweight") val fontWeight: TextTransformData.Weight? = null,
    @Name("fontstyle") val fontStyle: TextTransformData.Style? = null,
    @Name("fontvariant") val fontVariant: TextTransformData.Variant? = null,
    @Name("textdecoration") val textDecoration: TextTransformData.Decoration? = null,
    @Name("textcase") val textCase: TextTransformData.Case? = null,
) {
    /** @see com.quarkdown.core.ast.attributes.style.StylableNode */
    fun toNodeStyle(): NodeStyle {
        if (this == DEFAULT) return NodeStyle.DEFAULT
        return NodeStyle(
            foregroundColor = foregroundColor,
            backgroundColor = backgroundColor,
            borderColor = borderColor,
            borderWidth = borderWidth,
            borderStyle = borderStyle,
            margin = margin,
            padding = padding,
            cornerRadius = cornerRadius,
            alignment = alignment,
            textAlignment = textAlignment ?: alignment?.let(NodeStyle.TextAlignment::fromAlignment),
            textTransform =
                TextTransformData(
                    size = fontSize,
                    weight = fontWeight,
                    style = fontStyle,
                    variant = fontVariant,
                    decoration = textDecoration,
                    case = textCase,
                ),
        )
    }

    companion object {
        val DEFAULT = StyleOptions()
    }
}

/**
 * Groups content into a block, which can be sized and styled.
 *
 * ```
 * .container background:{lightyellow} padding:{1em} radius:{8px}
 *     **Note:** this is a highlighted block.
 * ```
 *
 * Layout rules inherited from the parent, such as those of [align], [row], [column] and [grid], do not apply inside a container.
 *
 * @param width width of the container. If unset, it fits its content
 * @param height height of the container. If unset, it fits its content
 * @param fullWidth whether the container takes up the full width of its parent. Ignored if [width] is set
 * @param float side the container floats on, letting the following content wrap around it. See [float]
 * @param fullColumnSpan whether the container spans across all columns in a multi-column layout,
 *                       set via the `columns` parameter of [pageFormat]
 * @param className CSS class to assign to the container, for custom styling via [css]
 * @param body content of the container. If unset, the container is empty
 * @return the container
 * @wiki container
 */
@QFunction
fun container(
    @LikelyNamed width: Size? = null,
    @LikelyNamed height: Size? = null,
    @Name("fullwidth") fullWidth: Boolean = false,
    @LikelyNamed float: Container.FloatAlignment? = null,
    @Name("fullspan") fullColumnSpan: Boolean = false,
    @Name("classname") className: String? = null,
    @Spread style: StyleOptions = StyleOptions.DEFAULT,
    @Body body: MarkdownContent? = null,
) = Container(
    width,
    height,
    fullWidth,
    float,
    fullColumnSpan,
    className,
    style.toNodeStyle(),
    body?.children ?: emptyList(),
).wrappedAsValue()

/**
 * Aligns content and text horizontally within its parent.
 *
 * ```
 * .align {end}
 *     Signed, the author
 * ```
 *
 * @param alignment horizontal alignment of the content and its text
 * @param body content to align
 * @return the aligned content
 * @see container
 * @wiki align
 */
@QFunction
fun align(
    alignment: NodeStyle.Alignment,
    @Body body: MarkdownContent,
) = container(
    fullWidth = true,
    style = StyleOptions(alignment = alignment),
    body = body,
)

/**
 * Centers content and text horizontally within its parent. This is a shorthand for `.align {center}`.
 *
 * ```
 * .center
 *     ![Logo](logo.png)
 * ```
 *
 * @param body content to center
 * @return the centered content
 * @see align
 * @wiki align
 */
@QFunction
fun center(
    @Body body: MarkdownContent,
) = align(NodeStyle.Alignment.CENTER, body)

/**
 * Moves content to one side, letting the following content wrap around it,
 * as commonly done with images within text.
 *
 * ```
 * .float {start}
 *     ![Portrait](portrait.png)
 *
 * This paragraph wraps around the image.
 * ```
 *
 * @param alignment side to move the content to
 * @param body content to float
 * @return the floating content
 * @wiki float
 */
@QFunction
fun float(
    @LikelyNamed alignment: Container.FloatAlignment,
    @Body body: MarkdownContent,
) = container(
    float = alignment,
    body = body,
)

/**
 * The [StyleOptions] component that stack functions leave out, since `alignment` is already
 * their main-axis alignment parameter.
 */
private const val STACK_EXCLUDED_STYLE_OPTION = "alignment"

/**
 * Stacks content together, according to the specified type.
 * @param layout stack type
 * @param mainAxisAlignment content alignment along the main axis
 * @param crossAxisAlignment content alignment along the cross axis
 * @param rowGap blank space between rows. If omitted, the default value is used. Only applicable to [Stacked.Column] and [Stacked.Grid]
 * @param columnGap blank space between columns. If omitted, the default value is used. Only applicable to [Stacked.Row] and [Stacked.Grid]
 * @param width width of the stack. No constraint if unset
 * @param height height of the stack. No constraint if unset
 * @param style visual style of the stack
 * @param body content to stack
 * @return the new [Stacked] node
 * @see row
 * @see column
 * @see grid
 */
private fun stack(
    layout: Stacked.Layout,
    mainAxisAlignment: Stacked.MainAxisAlignment? = null,
    crossAxisAlignment: Stacked.CrossAxisAlignment? = null,
    rowGap: Size? = null,
    columnGap: Size? = null,
    width: Size?,
    height: Size?,
    style: StyleOptions,
    body: MarkdownContent,
) = Stacked(
    layout,
    mainAxisAlignment,
    crossAxisAlignment,
    rowGap,
    columnGap,
    width,
    height,
    style.toNodeStyle(),
    body.children,
).wrappedAsValue()

/**
 * Stacks content horizontally, from left to right.
 *
 * ```
 * .row alignment:{spacebetween} gap:{1cm}
 *     ![A](a.png)
 *
 *     ![B](b.png)
 * ```
 *
 * ```text
 * main axis ─────────────▶
 * ┌─────┐ ┌─────┐ ┌─────┐
 * │  A  │ │  B  │ │  C  │
 * └─────┘ └─────┘ └─────┘
 * ```
 *
 * @param mainAxisAlignment how children are distributed horizontally. If unset, the parent's alignment is used
 * @param crossAxisAlignment how children are aligned vertically
 * @param gap space between adjacent children. If unset, a default gap is used
 * @param width width of the stack. If unset, it fits its content
 * @param height height of the stack. If unset, it fits its content
 * @param body content to stack. Each block, such as a paragraph or an image, is a separate child
 * @return the stack
 * @wiki stacks
 */
@QFunction
fun row(
    @Name("alignment") mainAxisAlignment: Stacked.MainAxisAlignment? = null,
    @Name("cross") crossAxisAlignment: Stacked.CrossAxisAlignment? = null,
    @LikelyNamed gap: Size? = null,
    @LikelyNamed width: Size? = null,
    @LikelyNamed height: Size? = null,
    @Spread(exclude = [STACK_EXCLUDED_STYLE_OPTION]) style: StyleOptions = StyleOptions.DEFAULT,
    @Body body: MarkdownContent,
) = stack(Stacked.Row, mainAxisAlignment, crossAxisAlignment, null, gap, width, height, style, body)

/**
 * Stacks content vertically, from top to bottom.
 * This is useful to group elements within a [row] or to control the gap between them.
 *
 * ```text
 * ┌─────┐  │
 * │  A  │  │
 * └─────┘  │
 * ┌─────┐  │ main
 * │  B  │  │ axis
 * └─────┘  │
 * ┌─────┐  │
 * │  C  │  ▼
 * └─────┘
 * ```
 *
 * @param mainAxisAlignment how children are distributed vertically. If unset, the parent's alignment is used
 * @param crossAxisAlignment how children are aligned horizontally
 * @param gap space between adjacent children. If unset, a default gap is used
 * @param width width of the stack. If unset, it fits its content
 * @param height height of the stack. If unset, it fits its content
 * @param body content to stack. Each block, such as a paragraph or an image, is a separate child
 * @return the stack
 * @wiki stacks
 */
@QFunction
fun column(
    @Name("alignment") mainAxisAlignment: Stacked.MainAxisAlignment? = null,
    @Name("cross") crossAxisAlignment: Stacked.CrossAxisAlignment? = null,
    @LikelyNamed gap: Size? = null,
    @LikelyNamed width: Size? = null,
    @LikelyNamed height: Size? = null,
    @Spread(exclude = [STACK_EXCLUDED_STYLE_OPTION]) style: StyleOptions = StyleOptions.DEFAULT,
    @Body body: MarkdownContent,
) = stack(Stacked.Column, mainAxisAlignment, crossAxisAlignment, gap, null, width, height, style, body)

/**
 * Arranges content in a grid with a fixed number of columns.
 * Children fill the grid row by row, and a new row starts every [columnCount] children.
 *
 * ```text
 * ├────── columns:{3} ──────┤
 * ┌─────┐   ┌─────┐   ┌─────┐
 * │  1  │ ↔ │  2  │   │  3  │
 * └─────┘   └─────┘   └─────┘
 *    ↕
 * ┌─────┐   ┌─────┐   ┌─────┐
 * │  4  │   │  5  │   │  6  │
 * └─────┘   └─────┘   └─────┘
 *
 * ┌─────┐   ┌─────┐
 * │  7  │   │  8  │
 * └─────┘   └─────┘
 *
 * ↔ hgap   ↕ vgap
 * ```
 *
 * @param columnCount number of columns, at least 1
 * @param mainAxisAlignment horizontal alignment of the grid's columns
 * @param crossAxisAlignment vertical alignment of each child within its row
 * @param gap space between rows and between columns. If unset, a default gap is used
 * @param rowGap space between rows. Overrides [gap]
 * @param columnGap space between columns. Overrides [gap]
 * @param width width of the grid. If unset, it fits its content
 * @param height height of the grid. If unset, it fits its content
 * @param body content to arrange. Each block, such as a paragraph or an image, is a separate cell
 * @return the grid
 * @throws IllegalArgumentException if [columnCount] is non-positive
 * @wiki stacks
 */
@QFunction
fun grid(
    @Name("columns") columnCount: Int,
    @Name("alignment") mainAxisAlignment: Stacked.MainAxisAlignment = Stacked.MainAxisAlignment.CENTER,
    @Name("cross") crossAxisAlignment: Stacked.CrossAxisAlignment = Stacked.CrossAxisAlignment.CENTER,
    @LikelyNamed gap: Size? = null,
    @Name("vgap") rowGap: Size? = gap,
    @Name("hgap") columnGap: Size? = gap,
    @LikelyNamed width: Size? = null,
    @LikelyNamed height: Size? = null,
    @Spread(exclude = [STACK_EXCLUDED_STYLE_OPTION]) style: StyleOptions = StyleOptions.DEFAULT,
    @Body body: MarkdownContent,
) = when {
    columnCount <= 0 -> {
        throw IllegalArgumentException("Column count must be at least 1")
    }

    else -> {
        stack(
            Stacked.Grid(columnCount),
            mainAxisAlignment,
            crossAxisAlignment,
            rowGap ?: gap,
            columnGap ?: gap,
            width,
            height,
            style,
            body,
        )
    }
}

/**
 * Rotates content 90 degrees counter-clockwise, to display it in landscape orientation within a portrait page.
 * This is useful for wide content, such as tables and diagrams, that does not fit the page width.
 *
 * This feature is experimental and may render inconsistently.
 *
 * @param body content to rotate
 * @return the rotated content
 * @wiki landscape-content
 */
@QFunction
fun landscape(
    @Body body: MarkdownContent,
) = Landscape(body.children).wrappedAsValue()

/**
 * Makes content span across all columns in a multi-column layout, set via the `columns` parameter of [pageFormat].
 * This is a shorthand for `.container fullspan:{yes}`.
 *
 * ```
 * .pageformat columns:{2}
 *
 * .fullspan
 *     # A title across both columns
 * ```
 *
 * In a single-column layout, it behaves like [container].
 *
 * @param body content to span across all columns
 * @return the spanning content
 * @wiki multi-column-layout
 */
@QFunction
@Name("fullspan")
fun fullColumnSpan(
    @Body body: MarkdownContent,
) = container(fullColumnSpan = true, body = body)

/**
 * Adds empty space to the layout.
 *
 * ```
 * Before .whitespace width:{2cm} after
 * ```
 *
 * If at least one of the dimensions is set, the space is an empty rectangle of that size.
 * If both are unset, it is a single non-breaking space character, which is useful for spacing and blank lines.
 *
 * @param width width of the space. If unset and [height] is set, it is zero
 * @param height height of the space. If unset and [width] is set, it is zero
 * @return the empty space
 */
@QFunction
fun whitespace(
    @LikelyNamed width: Size? = null,
    @LikelyNamed height: Size? = null,
) = Whitespace(width, height).wrappedAsValue()

/**
 * Clips content to a shape, hiding the parts outside of it. A common use is displaying a picture as a circle.
 *
 * ```
 * .clip {circle}
 *     ![Profile picture](me.png)
 * ```
 *
 * @param clip shape to clip the content to
 * @param body content to clip
 * @return the clipped content
 * @wiki clip
 */
@QFunction
fun clip(
    clip: Clipped.Clip,
    @Body body: MarkdownContent,
) = Clipped(clip, body.children).wrappedAsValue()

/**
 * Displays content in a highlighted box, such as a tip, a warning, or an error.
 *
 * ```
 * .box {Did you know?} type:{tip}
 *     Quarkdown documents can be compiled to slides.
 * ```
 *
 * @param title title of the box. If unset, a localized title matching [type], such as *Warning*, is used,
 *              if the document language is set via [docLanguage] and supported. Otherwise, the box has no title
 * @param type kind of box, which determines its colors and default title
 * @param padding space between the border and the content. If unset, the theme's padding is used
 * @param backgroundColor background color. If unset, it depends on [type]
 * @param foregroundColor text color. If unset, it depends on [type]
 * @param body content of the box
 * @return the box
 * @wiki box
 */
@QFunction
fun box(
    @Injected context: Context,
    title: InlineMarkdownContent? = null,
    @LikelyNamed type: Box.Type = Box.Type.CALLOUT,
    @LikelyNamed padding: Size? = null,
    @Name("background") backgroundColor: Color? = null,
    @Name("foreground") foregroundColor: Color? = null,
    @Body body: MarkdownContent,
): NodeValue {
    // Localizes the title according to the box type,
    // if the title is not manually set.
    fun localizedTitle(): InlineContent? =
        context.localizeOrNull(key = type.name)?.let {
            buildInline { text(it) }
        }

    return Box(
        title?.children ?: localizedTitle(),
        type,
        padding,
        backgroundColor,
        foregroundColor,
        body.children,
    ).wrappedAsValue()
}

/**
 * Displays a warning box with a *TO DO* title, to mark unfinished work.
 * Each to-do is also printed as a warning while compiling, so none is forgotten.
 *
 * ```
 * .todo {Add the final results.}
 * ```
 *
 * The title is translated to the document language set via [docLanguage], if supported, or English otherwise.
 *
 * @param body description of what needs to be done
 * @return the box
 */
@QFunction
@Name("todo")
fun toDo(
    @Injected context: Context,
    @LikelyBody body: MarkdownContent,
): NodeValue {
    val title = context.localizeOrDefault(key = "todo")!!
    return Box(
        title = buildInline { text(title.uppercase()) },
        type = Box.Type.WARNING,
        content = body.children,
    ).wrappedAsValue().also {
        Log.warn("$title: ${body.children.toPlainText()}")
    }
}

/**
 * Displays a block whose content can be shown or hidden by clicking its title.
 *
 * ```
 * .collapse {Show solution}
 *     The answer is 42.
 * ```
 *
 * @param title text that is always visible, and toggles the content when clicked
 * @param open whether the content is initially visible
 * @param body content to show or hide
 * @return the collapsible block
 * @wiki collapsible
 */
@QFunction
fun collapse(
    title: InlineMarkdownContent,
    @LikelyNamed open: Boolean = false,
    @Body body: MarkdownContent,
) = Collapse(title.children, open, body.children).wrappedAsValue()

/**
 * Displays text that switches between a short and a full version when clicked.
 *
 * ```
 * .textcollapse full:{Hypertext Markup Language} short:{HTML}
 * ```
 *
 * @param full text to display when expanded
 * @param short text to display when collapsed
 * @param open whether the text is initially expanded
 * @return the collapsible text
 * @wiki collapsible
 */
@QFunction
@Name("textcollapse")
fun inlineCollapse(
    @LikelyNamed full: InlineMarkdownContent,
    @LikelyNamed short: InlineMarkdownContent,
    @LikelyNamed open: Boolean = false,
) = InlineCollapse(full.children, short.children, open).wrappedAsValue()

/**
 * Displays custom content that is numbered automatically, like headings and figures.
 * Elements that share the same [key] share the same counter.
 *
 * The numbering format of [key] must be set via [numbering]. Without one, the number is an empty string.
 *
 * ```
 * .numbering
 *     - headings: 1.1
 *     - greetings: 1.a
 *
 * # Title 1
 *
 * .numbered {greetings}
 *     number:
 *     Hello! This block has the number .number, which is `1.a`. The next one will be `1.b`.
 * ```
 *
 * @param key name of the counter. Elements with the same key are numbered together
 * @param referenceId ID to cross-reference this element via [reference]
 * @param body content to display. Accepts 1 parameter: the formatted number, such as `1.a`
 * @return the numbered element
 * @wiki numbering
 */
@QFunction
fun numbered(
    @LikelyNamed key: String,
    @Name("ref") referenceId: String? = null,
    @Body body: Lambda,
): NodeValue {
    val node =
        Numbered(
            key,
            referenceId = referenceId,
        ) { number ->
            body
                .invoke<MarkdownContent, MarkdownContentValue>(number.wrappedAsValue()) {
                    ValueFactory.blockMarkdown(it, body.parentContext)
                }.unwrappedValue
                .children
        }
    return node.wrappedAsValue()
}

/**
 * Builds a table by joining multiple tables side by side, each providing one or more columns.
 * This is useful to generate columns dynamically, such as via [repeat] or [forEach].
 *
 * The following example joins 5 columns via [repeat]:
 *
 * ```
 * .table
 *     .repeat {5}
 *         | Header .1 |
 *         |-----------|
 *         |  Cell .1  |
 * ```
 *
 * @param subTables tables whose columns are joined, in order, into a single table.
 *                  Their rows are matched by position
 * @return the joined table
 * @wiki table-generation
 */
@QFunction
fun table(
    @Injected context: Context,
    @Body subTables: Iterable<Value<String>>,
): NodeValue {
    val columns =
        subTables
            .asSequence()
            .map { it.unwrappedValue }
            .map { ValueFactory.blockMarkdown(it, context).unwrappedValue }
            .map { it.children.first() }
            .filterIsInstance<Table>()
            .flatMap { it.columns }

    return Table(columns.toList()).wrappedAsValue()
}

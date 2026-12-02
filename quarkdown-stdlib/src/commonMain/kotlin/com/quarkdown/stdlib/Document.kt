@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.AstGroup
import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.MarkdownContent
import com.quarkdown.core.ast.attributes.style.NodeStyle
import com.quarkdown.core.ast.base.block.Heading
import com.quarkdown.core.ast.base.block.createSectionHeading
import com.quarkdown.core.ast.base.block.marker
import com.quarkdown.core.ast.quarkdown.block.NavigationContainer
import com.quarkdown.core.ast.quarkdown.block.toc.TableOfContentsView
import com.quarkdown.core.ast.quarkdown.inline.LastHeading
import com.quarkdown.core.ast.quarkdown.inline.PageCounter
import com.quarkdown.core.ast.quarkdown.invisible.PageMarginContentInitializer
import com.quarkdown.core.ast.quarkdown.invisible.PageNumberFormatter
import com.quarkdown.core.ast.quarkdown.invisible.PageNumberReset
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.document.DocumentAuthor
import com.quarkdown.core.document.DocumentInfo
import com.quarkdown.core.document.DocumentTheme
import com.quarkdown.core.document.DocumentType
import com.quarkdown.core.document.deepCopy
import com.quarkdown.core.document.layout.caption.CaptionPosition
import com.quarkdown.core.document.layout.caption.CaptionPositionInfo
import com.quarkdown.core.document.layout.caption.merge
import com.quarkdown.core.document.layout.font.FontInfo
import com.quarkdown.core.document.layout.page.PageFormatInfo
import com.quarkdown.core.document.layout.page.PageFormatSelector
import com.quarkdown.core.document.layout.page.PageMarginPosition
import com.quarkdown.core.document.layout.page.PageOrientation
import com.quarkdown.core.document.layout.page.PageSide
import com.quarkdown.core.document.layout.page.PageSizeFormat
import com.quarkdown.core.document.layout.paragraph.ParagraphStyleInfo
import com.quarkdown.core.document.layout.paragraph.merge
import com.quarkdown.core.document.numbering.DocumentNumbering
import com.quarkdown.core.document.numbering.NumberingFormat
import com.quarkdown.core.document.numbering.merge
import com.quarkdown.core.document.size.Size
import com.quarkdown.core.document.size.Sizes
import com.quarkdown.core.document.tex.TexInfo
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyBody
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.reflect.annotation.NotForDocumentType
import com.quarkdown.core.function.value.DictionaryValue
import com.quarkdown.core.function.value.DynamicValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.VoidValue
import com.quarkdown.core.function.value.data.Range
import com.quarkdown.core.function.value.dictionaryOf
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.localization.LocaleLoader
import com.quarkdown.core.misc.color.Color
import com.quarkdown.core.misc.font.FontFamily
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.loadFontFamily

/**
 * If [value] is not `null`, it updates document information (according to [modify]).
 * Document information is fetched from [this] context via [Context.documentInfo].
 * If it's `null`, the needed value (according to [get]) from the current document is returned.
 * @param value (optional) value to assign to a document info field
 * @param get function to fetch the needed value from [DocumentInfo] if [value] is `null`
 * @param modify function to modify [DocumentInfo] if [value] is not `null` (returns the modified copy)
 * @return the result of [get], wrapped in a [StringValue], if [value] is `null`. [VoidValue] otherwise
 */
private fun <T> MutableContext.modifyOrEchoDocumentInfo(
    value: T?,
    get: DocumentInfo.() -> OutputValue<*>,
    modify: DocumentInfo.(T) -> DocumentInfo,
): OutputValue<*> {
    if (value == null) {
        return get(this.documentInfo)
    }

    this.documentInfo = modify(this.documentInfo, value)
    return VoidValue
}

/**
 * Sets the document type, which affects the document's output, style, numbering format, and more.
 *
 * - `plain` (default): a continuous document, suitable for notes and websites.
 * - `paged`: a document split into pages, suitable for books, articles, and reports.
 * - `slides`: a presentation.
 * - `docs`: a technical documentation website.
 *
 * It should be called at the beginning of the main file.
 *
 * ```
 * .doctype {paged}
 * ```
 *
 * If [type] is unset, the current document type is returned instead.
 *
 * ```
 * The current document type is .doctype
 * ```
 *
 * @param type document type to set
 * @return the current document type, such as `paged`, if [type] is unset. Nothing otherwise
 * @wiki document-types
 */
@QFunction
@Name("doctype")
fun docType(
    @Injected context: MutableContext,
    type: DocumentType? = null,
): OutputValue<*> =
    context.modifyOrEchoDocumentInfo(
        type,
        get = {
            this.type.name
                .lowercase()
                .wrappedAsValue()
        },
        modify = { copy(type = it) },
    )

/**
 * Sets the document name, which is used as the title of the output, such as the browser tab title,
 * and as the name of the output file.
 *
 * ```
 * .docname {My document}
 * ```
 *
 * If [name] is unset, the current document name is returned instead.
 *
 * ```
 * The current document name is .docname
 * ```
 *
 * @param name non-blank name to set
 * @return the current document name, or an empty string if not set, if [name] is unset. Nothing otherwise
 * @throws IllegalArgumentException if [name] is blank
 * @wiki document-metadata
 */
@QFunction
@Name("docname")
fun docName(
    @Injected context: MutableContext,
    name: String? = null,
): OutputValue<*> =
    context.modifyOrEchoDocumentInfo(
        name,
        get = { (this.name ?: "").wrappedAsValue() },
        modify = {
            require(it.isNotBlank()) { "Document name cannot be blank." }
            copy(name = it)
        },
    )

/**
 * Sets the document description.
 * In HTML output, it is included in the page metadata, which search engines and link previews can display.
 *
 * ```
 * .docdescription {This is a sample document}
 * ```
 *
 * If [description] is unset, the current description is returned instead.
 *
 * ```
 * The current document description is .docdescription
 * ```
 *
 * @param description description to set
 * @return the current description, or an empty string if not set, if [description] is unset. Nothing otherwise
 * @wiki document-metadata
 */
@QFunction
@Name("docdescription")
fun docDescription(
    @Injected context: MutableContext,
    description: String? = null,
): OutputValue<*> =
    context.modifyOrEchoDocumentInfo(
        description,
        get = { (this.description ?: "").wrappedAsValue() },
        modify = { copy(description = it) },
    )

/**
 * Adds an author to the document.
 * This is a shorthand for [docAuthors] for an author without additional information.
 * Calling it multiple times adds multiple authors.
 *
 * ```
 * .docauthor {John Doe}
 * ```
 *
 * If [author] is unset, the name of the first author is returned instead.
 * To iterate over all authors, use [forEach] over [docAuthors].
 *
 * ```
 * The current document author is .docauthor
 * ```
 *
 * @param author name of the author to add
 * @return the name of the first author, or an empty string if there are none, if [author] is unset. Nothing otherwise
 * @wiki document-metadata
 */
@QFunction
@Name("docauthor")
fun docAuthor(
    @Injected context: MutableContext,
    author: String? = null,
): OutputValue<*> =
    context.modifyOrEchoDocumentInfo(
        author,
        get = { (this.authors.firstOrNull()?.name ?: "").wrappedAsValue() },
        modify = { copy(authors = authors + DocumentAuthor(name = it)) },
    )

/**
 * Adds one or more authors to the document, each with optional additional information,
 * such as their email or website.
 * Any information key is allowed, and how it is displayed depends on the theme.
 *
 * ```
 * .docauthors
 *   - John Doe
 *     - email: johndoe@email.com
 *     - website: https://github.com/iamgio/quarkdown
 *   - Jane Doe
 *     - email: janedoe@email.com
 * ```
 *
 * If [authors] is unset, the current authors are returned instead, as a dictionary
 * that maps each author's name to a dictionary of their additional information.
 *
 * The following example iterates over all authors and their information via [forEach]:
 *
 * ```
 * .foreach {.docauthors}
 *     name info:
 *     .name, .info::get {email}
 * ```
 *
 * > Output:
 * >
 * > John Doe, johndoe@email.com
 * >
 * > Jane Doe, janedoe@email.com
 *
 * @param authors Markdown list of author names, each with an optional nested list of `key: value` information
 * @return the current authors if [authors] is unset. Nothing otherwise
 * @wiki document-metadata
 */
@QFunction
@Name("docauthors")
fun docAuthors(
    @Injected context: MutableContext,
    authors: Map<String, DictionaryValue<OutputValue<String>>>? = null,
): OutputValue<*> =
    context.modifyOrEchoDocumentInfo(
        authors,
        get = {
            // List<(String, Map<String, String>)> -> Map<String, Map<String, String>>
            dictionaryOf(
                this.authors.map {
                    it.name to
                        DictionaryValue(
                            it.info.mapValues { (_, value) -> value.wrappedAsValue() }.toMutableMap(),
                        )
                },
            )
        },
        modify = {
            // Map<String, Map<String, String>> -> List<(String, Map<String, String>)>
            val authors =
                this.authors +
                    it.map { (name, info) ->
                        DocumentAuthor(
                            name = name,
                            info = info.unwrappedValue.mapValues { (_, value) -> value.unwrappedValue },
                        )
                    }
            copy(authors = authors)
        },
    )

/**
 * Sets the document keywords, replacing any previous ones.
 * In HTML output, they are included in the page metadata, which search engines can use.
 *
 * ```
 * .dockeywords
 *   - quarkdown
 *   - markdown
 *   - documentation
 * ```
 *
 * If [keywords] is unset, the current keywords are returned instead, as a collection.
 *
 * ```
 * .foreach {.dockeywords}
 *     keyword:
 *     .keyword
 * ```
 *
 * @param keywords Markdown list of keywords to set
 * @return the current keywords if [keywords] is unset. Nothing otherwise
 * @wiki document-metadata
 */
@QFunction
@Name("dockeywords")
fun docKeywords(
    @Injected context: MutableContext,
    @LikelyBody keywords: Iterable<DynamicValue>? = null,
): OutputValue<*> =
    context.modifyOrEchoDocumentInfo(
        keywords,
        get = { this.keywords.map(::StringValue).wrappedAsValue() },
        modify = {
            copy(keywords = it.map { value -> value.unwrappedValue.toString() }.toList())
        },
    )

/**
 * Sets the document language, which affects the language of built-in labels such as *Table of contents*,
 * hyphenation, and other language-specific behavior, including [localize].
 *
 * Any language can be set, while built-in labels are available for the languages listed
 * [here](https://quarkdown.com/wiki/localization).
 *
 * ```
 * .doclang {en}
 * ```
 *
 * or
 *
 * ```
 * .doclang {English}
 * ```
 *
 * If [locale] is unset, the English name of the current language, such as `Italian`, is returned instead.
 *
 * ```
 * The current document language is .doclang
 * ```
 *
 * @param locale language to set, case-insensitive. Either a language tag, such as `en`, `en-US`, `it`, or `fr-CA`,
 *               or an English name, such as `English`, `English (United States)`, `Italian`, or `French (Canada)`
 * @return the English name of the current language, or an empty string if not set, if [locale] is unset. Nothing otherwise
 * @throws IllegalArgumentException if the language is not recognized
 * @wiki document-metadata
 */
@QFunction
@Name("doclang")
fun docLanguage(
    @Injected context: MutableContext,
    locale: String? = null,
): OutputValue<*> =
    context.modifyOrEchoDocumentInfo(
        locale,
        get = { (this.locale?.displayName ?: "").wrappedAsValue() },
        modify = {
            copy(
                locale =
                    LocaleLoader.SYSTEM.find(it)
                        ?: throw IllegalArgumentException("Locale $it not found"),
            )
        },
    )

/**
 * Sets the document theme, made of two independent components:
 * - a color theme, which defines the colors of text, backgrounds, and other elements;
 * - a layout theme, which defines fonts, spacing, and the structure of elements.
 *
 * ```
 * .theme {darko} layout:{minimal}
 * ```
 *
 * A component that is not specified uses the default theme, even if it was set by a previous call.
 * See the wiki page for the available themes. An unknown theme name causes an error when the document is rendered.
 *
 * @param color name of the color theme, case-insensitive
 * @param layout name of the layout theme, case-insensitive
 * @wiki themes
 */
@QFunction
fun theme(
    @Injected context: MutableContext,
    color: String? = null,
    @LikelyNamed layout: String? = null,
): VoidValue {
    val theme =
        DocumentTheme(
            color = color?.lowercase(),
            layout = layout?.lowercase(),
        )

    // Update global theme.
    context.documentInfo = context.documentInfo.copy(theme = theme)

    return VoidValue
}

/**
 * Sets the global numbering format across the document.
 * Numbering is applied to elements that support it, such as headings and figures.
 *
 * - If a format is `none`, that kind of numbering is disabled.
 *
 * - Otherwise, it accepts a string where each character represents a symbol.
 *   Some characters are reserved for counting:
 *     - `1` for decimal (`1, 2, 3, ...`)
 *     - `a` for lowercase latin alphabet (`a, b, c, ...`)
 *     - `A` for uppercase latin alphabet (`A, B, C, ...`)
 *     - `i` for lowercase roman numerals (`i, ii, iii, ...`)
 *     - `I` for uppercase roman numerals (`I, II, III, ...`)
 *
 *     Any other character is considered a fixed symbol.
 *
 * Sample numbering strings are `1.1.1`, `1.A.a`, `A.A`.
 *
 * ```yaml
 * .numbering
 *     - headings: 1.1
 *     - figures: 1.a
 * ```
 *
 * If this function is not called, the default numbering of the document type is used.
 *
 * @param merge if `true`, formats that are not specified keep their current value.
 *              If `false`, formats that are not specified are disabled
 * @param formats Markdown list of `key: format` items, one per element type.
 * Built-in keys are:
 * - `headings`, used for headings (titles) and [tableOfContents] entries;
 * - `figures`, used for captioned images;
 * - `tables`, used for captioned tables;
 * - `equations`, used for math blocks;
 * - `code`, used for code blocks;
 * - `footnotes`, used for footnotes and references to them.
 * Any other key can be addressed by custom elements (see [numbered]).
 * @wiki numbering
 */
@QFunction
fun numbering(
    @Injected context: MutableContext,
    @LikelyNamed merge: Boolean = true,
    @LikelyBody formats: Map<String, Value<String>>,
): VoidValue {
    fun parse(format: Value<String>): NumberingFormat =
        when (val unwrapped = format.unwrappedValue) {
            // Disable numbering. Setting to null would instead trigger the default one.
            "none" -> NumberingFormat(symbols = emptyList())

            // Parse the format string.
            else -> NumberingFormat.fromString(unwrapped)
        }

    val numbering =
        DocumentNumbering(
            headings = formats["headings"]?.let(::parse),
            figures = formats["figures"]?.let(::parse),
            tables = formats["tables"]?.let(::parse),
            math = formats["equations"]?.let(::parse),
            codeBlocks = formats["code"]?.let(::parse),
            footnotes = formats["footnotes"]?.let(::parse),
            extra = formats.map { (key, value) -> key to parse(value) }.toMap(),
        )

    context.documentInfo =
        context.documentInfo.copy(
            numbering =
                if (merge) {
                    numbering.merge(context.documentInfo.numberingOrDefault)
                } else {
                    numbering
                },
        )

    return VoidValue
}

/**
 * Disables all numbering across the document, including the default numbering of the document type.
 * @see numbering
 * @wiki numbering
 */
@QFunction
@Name("nonumbering")
fun disableNumbering(
    @Injected context: MutableContext,
) = numbering(context, merge = false, formats = emptyMap())

/**
 * Updates the global font configuration of the document.
 *
 * Font families can be loaded from any of the following sources:
 * - From file: `path/to/font.ttf`
 * - From URL: `https://example.com/font.ttf`
 * - From system fonts: `Arial`, `Times New Roman`
 * - From Google Fonts: `GoogleFonts:Roboto`
 *
 * Local and remote font resources are processed by the [media storage](https://quarkdown.com/wiki/media-storage).
 * This means, for instance, HTML output will carry local fonts into the output directory for increased portability.
 *
 * This function can be called multiple times to add multiple font configurations.
 * Latter configurations have higher priority. This can be useful to specify fallback fonts for different glyphs.
 * The following example applies the `Inter` font for Latin characters, and the `Ma Shan Zheng` font for Chinese characters.
 * This happens because `Inter` does not support Chinese glyphs, so the renderer falls back to the next configuration.
 *
 * ```
 * .font {GoogleFonts:Ma Shan Zheng}
 * .font {GoogleFonts:Inter}
 * ```
 *
 * The [size] parameter does not stack instead, and only the last specified size is used among all configurations.
 *
 * @param main main font family of regular content: paragraphs, lists, blockquotes, tables and other textual elements
 * @param heading font family of headings.
 *                If unset, [main] is applied to headings too
 *                only if the layout [theme] does not enforce a specific heading font
 * @param code font family of code blocks and code spans
 * @param size main font size of the text on each page. Other elements, such as headings, will scale accordingly
 * @wiki font-configuration
 */
@QFunction
fun font(
    @Injected context: MutableContext,
    main: String? = null,
    @LikelyNamed heading: String? = null,
    @LikelyNamed code: String? = null,
    @LikelyNamed size: Size? = null,
): VoidValue {
    fun fontFamily(name: String?): FontFamily? = name?.let { loadFontFamily(it, context) }

    val fontInfo =
        FontInfo(
            mainFamily = fontFamily(main),
            headingFamily = fontFamily(heading),
            codeFamily = fontFamily(code),
            size = size,
        )

    // Update global font info.
    context.documentInfo = context.documentInfo.deepCopy(layoutFonts = context.documentInfo.layout.fonts + fontInfo)

    return VoidValue
}

/**
 * Sets the style of all paragraphs in the document.
 * Values are relative to the font size: for instance, `1.5` means one and a half times the font size.
 *
 * ```
 * .paragraphstyle lineheight:{1.8} indent:{2}
 * ```
 *
 * Each value that is not specified keeps its current value, or the theme's default.
 * The defaults may also depend on the document language set via [docLanguage]:
 * for instance, Chinese (`zh`) uses a 2-character indentation and no spacing between paragraphs.
 *
 * @param lineHeight height of each line, relative to the font size
 * @param letterSpacing extra space between letters, relative to the font size
 * @param spacing vertical space between paragraphs, relative to the font size.
 *                It also slightly affects the space around lists and between list items
 * @param indent indentation of the first line of each paragraph, relative to the font size.
 *               As in LaTeX, paragraphs right after a heading, figure or table, as well as aligned paragraphs, are not indented
 * @wiki paragraph-style
 */
@QFunction
@Name("paragraphstyle")
fun paragraphStyle(
    @Injected context: MutableContext,
    @Name("lineheight") lineHeight: Number? = null,
    @Name("letterspacing") letterSpacing: Number? = null,
    @LikelyNamed spacing: Number? = null,
    @LikelyNamed indent: Number? = null,
): VoidValue {
    val currentStyle = context.documentInfo.layout.paragraphStyle

    val style =
        ParagraphStyleInfo(
            lineHeight = lineHeight?.toDouble(),
            letterSpacing = letterSpacing?.toDouble(),
            spacing = spacing?.toDouble(),
            indent = indent?.toDouble(),
        )

    // Update global paragraph style.
    context.documentInfo = context.documentInfo.deepCopy(layoutParagraphStyle = style.merge(currentStyle))

    return VoidValue
}

/**
 * Sets whether captions are placed above or below the content they describe.
 *
 * ```
 * .captionposition default:{bottom} tables:{top}
 * ```
 *
 * Each value that is not specified keeps its current value.
 *
 * @param default position of all captions, unless overridden by the other parameters. Initially `bottom`
 * @param figures position of image captions. Overrides [default]
 * @param tables position of table captions. Overrides [default]
 * @param codeBlocks position of code block captions. Overrides [default]
 * @wiki caption-position
 */
@QFunction
@Name("captionposition")
fun captionPosition(
    @Injected context: MutableContext,
    @LikelyNamed default: CaptionPosition? = null,
    @LikelyNamed figures: CaptionPosition? = null,
    @LikelyNamed tables: CaptionPosition? = null,
    @Name("code") codeBlocks: CaptionPosition? = null,
): VoidValue {
    val currentPosition = context.documentInfo.layout.captionPosition
    val position =
        CaptionPositionInfo(
            default = default ?: currentPosition.default,
            figures = figures,
            tables = tables,
            codeBlocks = codeBlocks,
        )

    // Update global caption position.
    context.documentInfo = context.documentInfo.deepCopy(layoutCaptionPosition = position.merge(currentPosition))

    return VoidValue
}

/**
 * Defines a TeX macro, which can be used in any math expression of the document.
 *
 * ```
 * .texmacro {\R}
 *     \mathbb{R}
 *
 * $ x \in \R $
 * ```
 *
 * @param name name of the macro, including the leading backslash
 * @param macro TeX code that the macro expands to. It can contain parameters such as `#1`
 * @wiki tex-macros
 */
@QFunction
@Name("texmacro")
fun texMacro(
    @Injected context: MutableContext,
    name: String,
    @LikelyBody macro: String,
) = VoidValue.also {
    val texInfo: TexInfo =
        context.documentInfo.tex.copy(
            macros =
                context.documentInfo.tex.macros + (name to macro),
        )

    context.documentInfo = context.documentInfo.copy(tex = texInfo)
}

/**
 * Sets the page layout format of the document.
 * If a value is unset, the default value supplied by the underlying renderer is used.
 *
 * - In case of `paged` documents, this function defines the properties of each page.
 * - In case of `slides` documents, this function defines the properties of each slide.
 * - In case of `plain` documents, this function defines some properties of the whole document, seeing it as just one page.
 *   Not all effects of this function are supported in plain documents.
 *
 * This function can be called multiple times. Each call appends a new format layer, and later layers
 * take priority over earlier ones. When [side] or [range] is specified, the format is scoped only to specific pages
 * of `paged` documents, or specific slides of `slides` documents, enabling distinct formatting per side, such as mirrored margins:
 *
 * ```
 * .pageformat size:{A4}
 * .pageformat side:{left} margin:{2cm 3cm 2cm 1cm}
 * .pageformat side:{right} margin:{2cm 1cm 2cm 3cm}
 * ```
 *
 * If both [format] and [width] or [height] are set, the latter overrides the former.
 * If both [format] and [width] or [height] are unset, the default value is used.
 *
 * If any of [borderTop], [borderRight], [borderBottom], [borderLeft] or [borderColor] is set,
 * the border will be applied around the content area of each page.
 * If only [borderColor] is set, the border will be applied with a default width to each side.
 *
 * @param format standard size format of each page (overridden by [width] and [height])
 * @param side the page side this format applies to: `left` (verso) or `right` (recto).
 *             In `slides` documents, `right` matches odd slides and `left` matches even slides.
 *             If unset, the format applies to all pages. Combinable with [range].
 *             Only supported in `paged` and `slides` documents
 * @param range pages to restrict this format to, as a range of page numbers starting at 1, both included, such as `2..5`.
 *              If unset, the format applies to all pages. Combinable with [side].
 *              Only supported in `paged` and `slides` documents.
 *              Page size and margin cannot be scoped in `slides` documents
 * @param orientation orientation of each page.
 *                    If not specified, the preferred orientation of the document type is used.
 *                    Does not take effect if [format] is not specified.
 * @param width width of each page
 * @param height height of each page
 * @param margin blank space around the content area of each page, between the page edge and the content area.
 *               As in CSS, it accepts 1 to 4 sizes, such as `2cm` or `2cm 3cm 2cm 1cm` (top, right, bottom, left).
 *               Not supported in slides documents
 * @param padding blank space inside the content area of each page, between its border and the content.
 *                Not supported in docs documents
 * @param borderTop border width of the top content area of each page
 * @param borderRight border width of the right content area of each page
 * @param borderBottom border width of the bottom content area of each page
 * @param borderLeft border width of the left content area of each page
 * @param borderColor color of the border around the content area of each page
 * @param backgroundColor background color of each page
 * @param columns positive number of columns on each page.
 *                If set and greater than 1, the layout becomes multi-column. If < 1, the value is discarded
 * @param alignment text alignment of the content on each page
 * @throws IllegalArgumentException if [range] is open-ended (has no finite end)
 * @wiki page-format
 */
@QFunction
@Name("pageformat")
fun pageFormat(
    @Injected context: MutableContext,
    @Name("size") format: PageSizeFormat? = null,
    @LikelyNamed side: PageSide? = null,
    @Name("pages") range: Range? = null,
    @LikelyNamed orientation: PageOrientation = context.documentInfo.type.preferredOrientation,
    @LikelyNamed width: Size? = null,
    @LikelyNamed height: Size? = null,
    @LikelyNamed margin: Sizes? = null,
    @LikelyNamed padding: Sizes? = null,
    @Name("bordertop") borderTop: Size? = null,
    @Name("borderright") borderRight: Size? = null,
    @Name("borderbottom") borderBottom: Size? = null,
    @Name("borderleft") borderLeft: Size? = null,
    @Name("bordercolor") borderColor: Color? = null,
    @Name("background") backgroundColor: Color? = null,
    @LikelyNamed columns: Int? = null,
    @LikelyNamed alignment: NodeStyle.TextAlignment? = null,
): VoidValue {
    require(range == null || range.end != null) { "Page range must have a finite end." }

    // If, for instance, the document is landscape and the given format is portrait,
    // the format is converted to landscape.
    val formatBounds = format?.getBounds(orientation)

    // Whether at least one border property is set.
    val hasBorder = borderTop != null || borderRight != null || borderBottom != null || borderLeft != null

    val format =
        PageFormatInfo(
            selector =
                PageFormatSelector(
                    side = side,
                    range = range,
                ).takeUnless { it.isGlobal },
            pageWidth = width ?: formatBounds?.width,
            pageHeight = height ?: formatBounds?.height,
            margin = margin,
            padding = padding,
            columnCount = columns?.takeIf { it > 0 },
            alignment = alignment,
            contentBorderWidth =
                Sizes(
                    top = borderTop ?: Size.ZERO,
                    right = borderRight ?: Size.ZERO,
                    bottom = borderBottom ?: Size.ZERO,
                    left = borderLeft ?: Size.ZERO,
                ).takeIf { hasBorder },
            contentBorderColor = borderColor,
            backgroundColor = backgroundColor,
        )

    // Update global page format.
    context.documentInfo =
        context.documentInfo.deepCopy(layoutPageFormats = context.documentInfo.layout.pageFormats + format)

    return VoidValue
}

/**
 * Displays content in a margin of each page, such as a header or a page number.
 *
 * ```
 * .pagemargin {topright}
 *     .currentpage
 * ```
 *
 * - In `paged` documents, the content is displayed in a dedicated area along the page edges.
 * - In `slides` documents, the content is displayed on each slide, and may overlap the slide content.
 * - In `plain` documents, the content is displayed once, in a fixed position that is not affected by scrolling.
 *
 * In `paged` and `slides` documents, the content appears from the page where this function is called onward.
 * Calling it again for the same [position] replaces the content from that page onward.
 *
 * @param position area of the page to display the content in. `inside` and `outside` positions
 *                 refer to the binding edge, and alternate between left and right pages
 * @param content content to display on each page
 * @return the page margin content, which is not displayed where the function is called
 * @wiki page-margin-content
 */
@QFunction
@Name("pagemargin")
fun pageMarginContent(
    position: PageMarginPosition,
    @LikelyBody content: MarkdownContent,
): NodeValue =
    PageMarginContentInitializer(
        content.children,
        position,
    ).wrappedAsValue()

/**
 * Displays a footer at the bottom center of each page.
 *
 * This is a shorthand for [pageMarginContent] with `bottomcenter` as its position,
 * although some themes may style footers differently.
 *
 * @param content content of the footer
 * @return the footer, which is not displayed where the function is called
 * @see pageMarginContent
 * @wiki page-margin-content
 */
@QFunction
fun footer(
    @LikelyBody content: MarkdownContent,
): NodeValue =
    pageMarginContent(
        PageMarginPosition.BOTTOM_CENTER,
        content,
    )

/**
 * Displays the number of the page it appears in, starting from 1.
 * It is commonly used within [pageMarginContent] to number each page:
 *
 * ```
 * .pagemargin {bottomcenter}
 *     .currentpage / .totalpages
 * ```
 *
 * The number follows the format set via [formatPageNumber] and resets set via [resetPageNumber].
 * In documents without pages, such as `plain` ones, `-` is displayed instead.
 *
 * @return the current page number
 * @wiki page-counter
 */
@QFunction
@Name("currentpage")
fun currentPage() = PageCounter(PageCounter.Target.CURRENT).wrappedAsValue()

/**
 * Displays the total number of pages in the document.
 *
 * In documents without pages, such as `plain` ones, `-` is displayed instead.
 *
 * @return the total number of pages
 * @wiki page-counter
 */
@QFunction
@Name("totalpages")
fun totalPages() = PageCounter(PageCounter.Target.TOTAL).wrappedAsValue()

/**
 * Changes how page numbers are displayed, from the page where this function appears onward.
 * For instance, front matter is commonly numbered with roman numerals:
 *
 * ```
 * .formatpagenumber {i}
 * ```
 *
 * @param format numbering format, with the same syntax as [numbering]: `1` (decimal), `a`/`A` (letters), `i`/`I` (roman numerals)
 * @return an invisible element that applies the format
 */
@QFunction
@Name("formatpagenumber")
fun formatPageNumber(format: String): NodeValue = PageNumberFormatter(format).wrappedAsValue()

/**
 * Restarts page numbering from the page where this function appears.
 * Subsequent pages are numbered incrementally from there.
 *
 * ```
 * .resetpagenumber start:{5}
 * ```
 *
 * This affects the page numbers displayed by [currentPage].
 *
 * @param startFrom number to assign to the page where this function appears
 * @return an invisible element that resets the numbering
 */
@QFunction
@Name("resetpagenumber")
fun resetPageNumber(
    @Name("start") startFrom: Int = 1,
): NodeValue = PageNumberReset(startFrom).wrappedAsValue()

/**
 * Displays the text of the last heading of the given [depth] in the current page.
 * It is typically used in [pageMarginContent] to display the current chapter or section name.
 *
 * ```markdown
 * # The heading
 *
 * .lastheading depth:{1} <!-- Displays "The heading" -->
 * ```
 *
 * If the current page does not contain any, the last one from the previous pages is used.
 * If there is none at all, nothing is displayed.
 *
 * ```markdown
 * <!-- Page 1 -->
 *
 * # Heading 1
 *
 * ## Heading 2
 *
 * <!-- Page 2 -->
 *
 * .lastheading depth:{2} <!-- Displays "Heading 2" -->
 * ```
 *
 * For instance, the following displays the current chapter at the bottom of each page:
 *
 * ```
 * .pagemargin {bottomcenter}
 *     .lastheading depth:{1}
 * ```
 *
 * A heading of a lower depth than [depth] resets the last heading, so that the section title of a previous chapter
 * does not carry over to a new chapter:
 *
 * ```markdown
 * <!-- Page 1 -->
 *
 * # Heading 1
 *
 * ## Heading 2
 *
 * <!-- Page 2 -->
 *
 * # Heading 3
 *
 * .lastheading depth:{2} <!-- Empty -->
 * ```
 *
 * @param depth depth of the heading to display, from 1 (`#`) to 6 (`######`)
 * @return the text of the last heading of the given depth
 * @see pageMarginContent
 * @wiki persistent-headings
 */
@QFunction
@NotForDocumentType(DocumentType.PLAIN)
@Name("lastheading")
fun lastHeading(depth: Int) = LastHeading(depth).wrappedAsValue()

/**
 * Sets which headings automatically start a new page: those whose depth, the number of leading `#`,
 * is less than or equal to [maxDepth].
 *
 * ```
 * .autopagebreak maxdepth:{2} <!-- Both # and ## start a new page -->
 * ```
 *
 * If this function is not called, the default of the document type is used.
 * For instance, in `paged` documents, each `#` heading starts a new page.
 *
 * Automatic page breaks can be disabled via [disableAutoPageBreak], or by setting [maxDepth] to `0`.
 * Manual page breaks via `<<<` are not affected.
 *
 * @param maxDepth maximum depth of the headings that start a new page, or `0` to disable
 * @throws IllegalArgumentException if [maxDepth] is a negative value
 * @see disableAutoPageBreak
 * @wiki page-break
 */
@QFunction
@Name("autopagebreak")
fun autoPageBreak(
    @Injected context: MutableContext,
    @Name("maxdepth") maxDepth: Int,
): VoidValue {
    if (maxDepth < 0) {
        throw IllegalArgumentException("Heading depth cannot be negative.")
    }

    context.options.autoPageBreakHeadingMaxDepth = maxDepth
    return VoidValue
}

/**
 * Disables automatic page breaks before headings. Manual page breaks via `<<<` are not affected.
 * @see autoPageBreak
 * @wiki page-break
 */
@QFunction
@Name("noautopagebreak")
fun disableAutoPageBreak(
    @Injected context: MutableContext,
) = autoPageBreak(context, 0)

/**
 * Creates an invisible heading, which appears in the [tableOfContents] without being displayed in the document.
 * Selecting its entry in the table of contents navigates to the marker's location.
 *
 * ```
 * .marker {Appendix}
 * ```
 *
 * @param name text of the entry in the table of contents
 * @return the invisible marker
 * @see tableOfContents
 * @wiki table-of-contents
 */
@QFunction
fun marker(name: InlineMarkdownContent) = Heading.marker(name.children).wrappedAsValue()

/**
 * Marks content as a navigation section, such as a menu or a list of pages.
 *
 * It does not change the layout by itself, but themes and assistive technologies, such as screen readers,
 * can recognize it and provide navigation features and styling accordingly.
 *
 * For example, this can be useful in `docs` documents to mark sidebar navigation sections,
 * in combination with [pageMarginContent], in order to list links to subdocuments:
 *
 * ```
 * .pagemargin {lefttop}
 *     .navigation role:{pagelist}
 *         - [Page 1](page-1.qd)
 *         - [Page 2](page-2.qd)
 * ```
 *
 * @param role purpose of the navigation section, which themes can style accordingly
 * @param content content of the navigation section, typically a list of links
 * @return the navigation section
 */
@QFunction
@Name("navigation")
fun navigationContainer(
    role: NavigationContainer.Role? = null,
    @Body content: MarkdownContent,
): NodeValue =
    NavigationContainer(
        role,
        content.children,
    ).wrappedAsValue()

/**
 * Displays a table of contents, preceded by a heading, listing the document's headings as a nested list.
 *
 * ```
 * .tableofcontents maxdepth:{2}
 * ```
 *
 * It can be placed anywhere, and also lists headings that come after it.
 * Decorative headings, such as `#! Title`, are excluded,
 * while invisible entries can be added via [marker].
 *
 * @param title text of the heading. If unset, a localized title, such as *Table of contents*, is used.
 *              If blank, no heading is displayed
 * @param maxDepth maximum depth of the headings to list: `2` lists `#` and `##` headings
 * @param breakPage whether the heading can start a new page, following the document's page break rules
 * @param headingDepth depth of the heading: 1 is equivalent to `#`, 2 to `##`, and so on.
 *                     If unset, it depends on the document type
 * @param trackHeadingLocation whether the heading is numbered like other headings
 * @param indexHeading whether the heading appears in the table of contents itself
 * @param focusedItem text of an entry to highlight, ignoring formatting such as bold.
 *                    When an entry is highlighted, the other entries are de-emphasized
 * @return the table of contents, preceded by its heading
 * @wiki table-of-contents
 */
@QFunction
@Name("tableofcontents")
fun tableOfContents(
    @Injected context: Context,
    @LikelyNamed title: InlineMarkdownContent? = null,
    @Name("maxdepth") maxDepth: Int = 3,
    @Name("breakpage") breakPage: Boolean = true,
    @Name("headingdepth") headingDepth: Int? = null,
    @Name("numberheading") trackHeadingLocation: Boolean = false,
    @Name("indexheading") indexHeading: Boolean = false,
    @Name("focus") focusedItem: InlineMarkdownContent? = null,
): NodeValue {
    val isDocs = context.documentInfo.type == DocumentType.DOCS

    return AstGroup(
        listOfNotNull(
            Heading.createSectionHeading(
                title?.children,
                localizationKey = if (isDocs) "tableofcontents/docs" else "tableofcontents",
                context,
                depth = headingDepth ?: if (isDocs) 3 else 1,
                customId = "table-of-contents",
                canBreakPage = breakPage,
                canTrackLocation = trackHeadingLocation,
                includeInTableOfContents = indexHeading,
            ),
            TableOfContentsView(
                maxDepth,
                focusedItem?.children,
            ),
        ),
    ).wrappedAsValue()
}

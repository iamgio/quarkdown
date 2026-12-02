@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.AstGroup
import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.base.block.Heading
import com.quarkdown.core.ast.base.block.createSectionHeading
import com.quarkdown.core.ast.quarkdown.bibliography.BibliographyCitation
import com.quarkdown.core.ast.quarkdown.bibliography.BibliographyView
import com.quarkdown.core.bibliography.style.csl.CslBibliographyStyle
import com.quarkdown.core.context.Context
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.permissions.Permission
import com.quarkdown.core.util.trimEntries
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * The default [CSL](https://citationstyles.org) style used when no explicit style is specified.
 */
internal const val DEFAULT_CSL_STYLE = "ieee"

/**
 * Displays a bibliography, preceded by a heading unless [title] is empty, from a bibliography file.
 *
 * Supported formats are [BibTeX](https://www.bibtex.org) (`.bib`), CSL JSON, YAML, EndNote, and RIS.
 *
 * Entries are formatted according to a [CSL](https://citationstyles.org) style,
 * chosen from a curated selection of the
 * [CSL Style Repository](https://github.com/citation-style-language/styles).
 * Labels and wording follow the document language set via [docLanguage].
 *
 * Entries can be cited anywhere in the document via [cite], even before the bibliography appears.
 *
 * ```markdown
 * .bibliography {bibliography.bib} style:{apa}
 * ```
 *
 * @param path path to the bibliography file, with extension.
 *             Relative paths are resolved from the current file's location
 * @param style CSL style identifier, such as `ieee`, `apa`, or `chicago-author-date`.
 *              The available styles are listed [here](https://github.com/quarkdown-labs/kotlin-bibliographer/tree/main/styles)
 * @param title text of the heading. If unset, a localized title, such as *Bibliography*, is used.
 *              If empty, no heading is displayed
 * @param breakPage whether the heading can start a new page, following the document's page break rules
 * @param headingDepth depth of the heading: 1 is equivalent to `#`, 2 to `##`, and so on
 * @param trackHeadingLocation whether the heading is numbered like other headings
 * @param indexHeading whether the heading appears in the table of contents
 * @return the bibliography, preceded by its heading
 * @see cite to cite bibliography entries
 * @throws java.io.IOException if the bibliography file cannot be read or parsed
 * @throws IllegalArgumentException if the specified style does not exist or is invalid
 * @permission [Permission.ProjectRead] to read bibliography files located in the project directory
 * @permission [Permission.GlobalRead] to read bibliography files located outside the project directory
 * @wiki bibliography
 */
@QFunction
fun bibliography(
    @Injected context: Context,
    path: String,
    @LikelyNamed style: String = DEFAULT_CSL_STYLE,
    @LikelyNamed title: InlineMarkdownContent? = null,
    @Name("breakpage") breakPage: Boolean = true,
    @Name("headingdepth") headingDepth: Int = 1,
    @Name("numberheading") trackHeadingLocation: Boolean = false,
    @Name("indexheading") indexHeading: Boolean = false,
): NodeValue {
    val file = file(context, path)
    val resolvedStyle =
        CslBibliographyStyle.from(
            cslStyleName = style,
            source = file.readText(),
            filename = file.name,
            locale = context.documentInfo.locale,
        )

    val heading =
        Heading.createSectionHeading(
            title?.children,
            localizationKey = "bibliography",
            context,
            depth = headingDepth,
            canBreakPage = breakPage,
            canTrackLocation = trackHeadingLocation,
            includeInTableOfContents = indexHeading,
        )

    return AstGroup(
        listOfNotNull(
            heading,
            BibliographyView(
                bibliography = resolvedStyle.bibliography,
                style = resolvedStyle,
            ),
        ),
    ).wrappedAsValue()
}

/**
 * Cites one or more entries of the document's [bibliography].
 *
 * The citation label, such as `[1]` or `(Einstein, 1905)`, depends on the bibliography style.
 * Multiple keys can be cited at once as a comma-separated list,
 * producing a single combined label, such as `[1], [3]` or `(Einstein, 1905; Hawking, 1988)`.
 *
 * If a key does not match any bibliography entry, the label `[???]` is displayed.
 *
 * Example:
 *
 * `bibliography.bib`
 *
 * ```bibtex
 * @article{einstein,
 *   ...
 * }
 *
 * ...
 * ```
 *
 * Quarkdown:
 *
 * ```markdown
 * Einstein's work .cite {einstein} is fundamental to modern physics.
 *
 * These results .cite {einstein, latexcompanion} are well-known.
 *
 * .bibliography {bibliography.bib}
 * ```
 *
 * Result:
 * ```text
 * Einstein's work [1] is fundamental to modern physics.
 *
 * These results [1], [2] are well-known.
 * ```
 * @param key key of the bibliography entry to cite, or comma-separated keys to cite multiple entries
 * @return the citation label
 * @throws IllegalArgumentException if no non-blank citation key is provided
 * @wiki bibliography#citations
 */
@QFunction
fun cite(key: String): NodeValue {
    val keys = key.split(",").trimEntries()

    require(keys.isNotEmpty()) { "At least one citation key must be specified." }

    return BibliographyCitation(keys).wrappedAsValue()
}

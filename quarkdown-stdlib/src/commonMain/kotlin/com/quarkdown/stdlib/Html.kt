@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.AstGroup
import com.quarkdown.core.ast.base.block.Html
import com.quarkdown.core.ast.quarkdown.block.Markdown
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.options.HtmlOptions
import com.quarkdown.core.context.options.merge
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.document.sub.getOutputFileName
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyBody
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.VoidValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.permissions.Permission
import com.quarkdown.core.permissions.requirePermission
import com.quarkdown.core.util.Escape
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.applyImportantToCSS

/**
 * Configures options specific to HTML output, typically for publishing the document as a website.
 *
 * ```markdown
 * .htmloptions baseurl:{https://example.com} title:{My Page}
 * ```
 *
 * Options that are not specified keep their value from previous calls.
 *
 * @param baseUrl URL where the website is published, such as `https://example.com`. A trailing slash is ignored.
 *                If set, search engines are informed of each page's canonical URL, and a sitemap is generated
 * @param title title displayed in the browser tab. If unset, the document name set via [docName] is used
 * @wiki html-options
 */
@QFunction
@Name("htmloptions")
fun htmlOptions(
    @Injected context: MutableContext,
    @Name("baseurl") baseUrl: String? = null,
    title: String? = null,
) = VoidValue.also {
    context.options.html =
        HtmlOptions(
            baseUrl = baseUrl?.trimEnd('/'),
            title = title,
        ).merge(context.options.html)
}

/**
 * Inserts raw HTML, displayed as-is without any processing or escaping.
 * It has no effect on output formats that do not support HTML, such as plain text.
 *
 * ```html
 * .html
 *     <div class="my-container">
 *       My HTML container
 *     </div>
 * ```
 *
 * ```markdown
 * **Hello** .html {<em>world</em>}!
 * ```
 *
 * @param content HTML code to insert
 * @return the HTML content
 * @permission [Permission.NativeContent] to inject native HTML content
 * @throws com.quarkdown.core.permissions.MissingPermissionException if [Permission.NativeContent] is not granted
 * @wiki html
 */
@QFunction
fun html(
    @Injected context: Context,
    @LikelyBody content: String,
): NodeValue {
    context.requirePermission(
        Permission.NativeContent,
        message = "Cannot inject native HTML content",
    )
    return Html(content).wrappedAsValue()
}

/**
 * Applies custom CSS styles to the document.
 * It has no effect on output formats that do not support HTML, such as plain text.
 *
 * Each property is automatically marked as `!important`, so that it takes priority over the theme's styles.
 * Styles apply to the whole document, regardless of where this function is called.
 *
 * ```css
 * .css
 *   body {
 *     background-color: green;
 *   }
 * ```
 *
 * @param content CSS code to apply
 * @return an invisible element that applies the styles
 * @permission [Permission.NativeContent] to inject native CSS content
 * @throws com.quarkdown.core.permissions.MissingPermissionException if [Permission.NativeContent] is not granted
 * @see [cssProperties] for a more structured way to override CSS properties.
 * @wiki css
 */
@QFunction
fun css(
    @Injected context: Context,
    @LikelyBody content: String,
) = html(
    context,
    "<style data-hidden=\"\">${applyImportantToCSS(content)}</style>",
)

private const val CSS_ROOT_SELECTOR = ":root"
private const val CSS_PROPERTY_PREFIX = "--qd-"

/**
 * Overrides Quarkdown's style properties, such as colors and sizes used by the theme.
 * This is a simpler, safer alternative to [css] for common customizations.
 *
 * ```yaml
 * .cssproperties
 *   - background-color: green
 *   - main-font-size: 20px
 * ```
 *
 * For the complete list of properties, see the `--qd-` variables in the
 * [global theme](https://github.com/iamgio/quarkdown/blob/main/quarkdown-html/src/main/scss/global.scss),
 * and omit the `--qd-` prefix. Unknown properties are ignored.
 *
 * @param properties Markdown list of `name: value` items, where each value is a CSS value
 * @return an invisible element that applies the properties
 * @permission [Permission.NativeContent] to inject native CSS properties
 * @throws com.quarkdown.core.permissions.MissingPermissionException if [Permission.NativeContent] is not granted
 * @wiki css
 */
@QFunction
@Name("cssproperties")
fun cssProperties(
    @Injected context: Context,
    properties: Map<String, Value<*>>,
) = css(
    context,
    buildString {
        append(CSS_ROOT_SELECTOR)
        append(" { ")
        properties.forEach { (name, value) ->
            append("$CSS_PROPERTY_PREFIX$name: ${value.unwrappedValue}; ")
        }
        append("}")
    },
)

/**
 * Generates an [llms.txt](https://llmstxt.org) file for the website, an index of its pages
 * that helps AI assistants and other automated tools find and read its content.
 *
 * The page where this function is called also gets a pointer to `llms.txt`, which is invisible to readers.
 * To add it to every page, call this function in a file shared by all pages, such as `_setup.qd` in `docs` projects.
 *
 * It requires the website URL to be set via [htmlOptions], since `llms.txt` uses absolute URLs.
 *
 * ```markdown
 * .llmstxt markdownavailable:{yes}
 *     My site's short description, used as the summary in llms.txt.
 * ```
 *
 * @param content short summary of the website, displayed at the top of `llms.txt`
 * @param isMarkdownMirrorAvailable whether a Markdown version of each page is also published, alongside its HTML version.
 *                                  If `true`, each page also points to its Markdown version
 * @return the invisible pointer to `llms.txt`
 * @throws IllegalStateException if the website URL is not set via [htmlOptions]
 * @wiki seo-aeo-optimization
 */
@QFunction
@Name("llmstxt")
fun llmsTxt(
    @Injected context: MutableContext,
    @Body content: String,
    @Name("markdownavailable") isMarkdownMirrorAvailable: Boolean,
): NodeValue {
    val baseUrl =
        checkNotNull(context.options.html.baseUrl) {
            "Cannot emit llms.txt directive: base URL is not set via .htmloptions baseurl:{...}"
        }

    val path = "$baseUrl/llms.txt"
    val markdownUrl = if (isMarkdownMirrorAvailable) getCurrentPageMarkdownUrl(context) else null

    context.options.html =
        context.options.html.copy(
            llmsTxtContent = content.trim(),
            isMarkdownMirrorAvailable = isMarkdownMirrorAvailable,
        )

    return AstGroup(
        listOf(
            Markdown("> For the complete documentation index, see [llms.txt]($path)."),
            Html(
                buildString {
                    append("<p class=\"sr-only\" data-hidden=\"\">")
                    append("For the complete documentation index, see <a href=\"$path\">llms.txt</a>.")
                    if (markdownUrl != null) {
                        append(" This page is also available as <a href=\"$markdownUrl\">Markdown</a>.")
                    }
                    append("</p>")
                },
            ),
        ),
    ).wrappedAsValue()
}

/**
 * Page-relative URL of the current subdocument's Markdown counterpart.
 * - Root: `index.md` sits next to `index.html`.
 * - Subdocument: `<name>.md` sits one directory above `<name>/index.html`.
 */
private fun getCurrentPageMarkdownUrl(context: Context): String {
    val name = context.subdocument.getOutputFileName(context).let(Escape.Url::escape)
    return when (context.subdocument) {
        Subdocument.Root -> "index.md"
        else -> "../$name.md"
    }
}

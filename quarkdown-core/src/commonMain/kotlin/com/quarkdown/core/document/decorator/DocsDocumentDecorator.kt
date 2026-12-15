package com.quarkdown.core.document.decorator

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.ast.base.block.Heading
import com.quarkdown.core.ast.base.inline.Text
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.ast.quarkdown.block.NavigationContainer
import com.quarkdown.core.ast.quarkdown.block.toc.TableOfContentsView
import com.quarkdown.core.ast.quarkdown.invisible.PageMarginContentInitializer
import com.quarkdown.core.context.Context
import com.quarkdown.core.document.layout.page.PageMarginPosition
import com.quarkdown.core.function.dsl.functionCallArguments

private const val DOCS_NAV_FILE_NAME = "_nav.qd"
private const val INCLUDE_FUNCTION_NAME = "include"

private val PAGE_LIST_POSITION = PageMarginPosition.LEFT_TOP
private val TABLE_OF_CONTENTS_POSITION = PageMarginPosition.RIGHT_TOP

/**
 * Implicit [DocumentDecorator] for [com.quarkdown.core.document.DocumentType.DOCS] documents.
 *
 * Prepends:
 * - the navigation sidebar included from `_nav.qd` at the project root (if present),
 * - the table of contents in the right margin,
 * - a decorative H1 title from `.docname` (if set).
 */
object DocsDocumentDecorator : DocumentDecorator {
    override fun decorate(
        root: AstRoot,
        context: Context,
        expand: (FunctionCallNode) -> Unit,
    ): AstRoot {
        val chrome =
            listOfNotNull(
                pageListMargin(context, expand),
                tableOfContentsMargin(context),
                titleHeading(context),
            )
        return AstRoot(chrome + root.children)
    }

    private fun pageListMargin(
        context: Context,
        expand: (FunctionCallNode) -> Unit,
    ): PageMarginContentInitializer? {
        val navFile =
            context.rootFileSystem
                ?.workingDirectory
                ?.resolve(DOCS_NAV_FILE_NAME)
                ?.takeIf { it.exists && !it.isDirectory }
                ?: return null

        val includeCall =
            FunctionCallNode(
                context = context,
                name = INCLUDE_FUNCTION_NAME,
                arguments = functionCallArguments { arg("path", string(navFile.fullPath)) },
                isBlock = true,
            ).also(expand)

        return PageMarginContentInitializer(
            children = listOf(NavigationContainer(NavigationContainer.Role.PAGE_LIST, listOf(includeCall))),
            position = PAGE_LIST_POSITION,
        )
    }

    private fun tableOfContentsMargin(context: Context): PageMarginContentInitializer =
        PageMarginContentInitializer(
            children = listOf(TableOfContentsView.createSection(context)),
            position = TABLE_OF_CONTENTS_POSITION,
        )

    private fun titleHeading(context: Context): Heading? {
        val name = context.documentInfo.name?.takeUnless { it.isBlank() } ?: return null
        return Heading(
            depth = Heading.MIN_DEPTH,
            text = listOf(Text(name)),
            canBreakPage = false,
            canTrackLocation = false,
            excludeFromTableOfContents = true,
        )
    }
}

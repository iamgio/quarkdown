package com.quarkdown.core.ast.quarkdown.block.toc

import com.quarkdown.core.ast.AstGroup
import com.quarkdown.core.ast.InlineContent
import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.attributes.AstAttributes
import com.quarkdown.core.ast.base.block.Heading
import com.quarkdown.core.ast.base.block.createSectionHeading
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.toc.TableOfContents
import com.quarkdown.core.document.DocumentType
import com.quarkdown.core.util.node.toPlainText
import com.quarkdown.core.visitor.node.NodeVisitor

/**
 * When this node is rendered, the current table of contents,
 * retrieved from the auto-generated [AstAttributes.tableOfContents], is displayed.
 * @param maxDepth maximum depth the table of contents to display.
 *                 For instance, if `maxDepth` is 2, only headings of level 1 and 2 will be displayed
 * @param focusedItem if not `null`, adds focus to the item of the table of contents with the same text content as this value
 */
class TableOfContentsView(
    val maxDepth: Int,
    private val focusedItem: InlineContent? = null,
) : Node {
    override fun <T> accept(visitor: NodeVisitor<T>): T = visitor.visit(this)

    /**
     * @param item table of contents item to compare
     * @return whether the given item of a table of contents should be focused, according to the [focusedItem] property.
     *         Their pure text content (ignoring formatting) is compared.
     */
    fun hasFocus(item: TableOfContents.Item) =
        focusedItem != null &&
            item.text.toPlainText() == focusedItem.toPlainText()

    companion object {
        private const val DEFAULT_MAX_DEPTH = 3

        /**
         * Creates a table of contents preceded by its localized section heading, adapting defaults to [context]'s [DocumentType].
         */
        fun createSection(
            context: Context,
            title: InlineContent? = null,
            maxDepth: Int = DEFAULT_MAX_DEPTH,
            canBreakPage: Boolean = true,
            headingDepth: Int? = null,
            canTrackLocation: Boolean = false,
            includeInTableOfContents: Boolean = false,
            focusedItem: InlineContent? = null,
        ): AstGroup {
            val isDocs = context.documentInfo.type == DocumentType.DOCS
            return AstGroup(
                listOfNotNull(
                    Heading.createSectionHeading(
                        title,
                        localizationKey = if (isDocs) "tableofcontents/docs" else "tableofcontents",
                        context = context,
                        depth = headingDepth ?: if (isDocs) 3 else 1,
                        customId = "table-of-contents",
                        canBreakPage = canBreakPage,
                        canTrackLocation = canTrackLocation,
                        includeInTableOfContents = includeInTableOfContents,
                    ),
                    TableOfContentsView(maxDepth, focusedItem),
                ),
            )
        }
    }
}

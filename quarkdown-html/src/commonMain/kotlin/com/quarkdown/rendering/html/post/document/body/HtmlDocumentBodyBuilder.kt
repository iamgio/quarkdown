package com.quarkdown.rendering.html.post.document.body

import com.quarkdown.core.document.DocumentType
import kotlinx.html.BODY

/**
 * Strategy that builds the `<body>` HTML structure for a specific [DocumentType].
 */
sealed interface HtmlDocumentBodyBuilder {
    /**
     * Populates the `<body>` element with the document-type-specific structure wrapping [content].
     *
     * @param content the rendered body content to embed
     */
    fun BODY.build(content: CharSequence)

    companion object {
        /**
         * @return the body builder strategy matching [type]
         */
        fun forDocumentType(type: DocumentType): HtmlDocumentBodyBuilder =
            when (type) {
                DocumentType.PLAIN -> PlainDocumentBodyBuilder
                DocumentType.SLIDES -> SlidesDocumentBodyBuilder
                DocumentType.PAGED -> PagedDocumentBodyBuilder
                DocumentType.DOCS -> DocsDocumentBodyBuilder
            }
    }
}

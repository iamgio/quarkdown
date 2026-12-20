package com.quarkdown.rendering.html.post.document.body

import kotlinx.html.BODY
import kotlinx.html.div
import kotlinx.html.unsafe

/**
 * [HtmlDocumentBodyBuilder] for [paged][com.quarkdown.core.document.DocumentType.PAGED] documents.
 */
data object PagedDocumentBodyBuilder : HtmlDocumentBodyBuilder {
    override fun BODY.build(content: CharSequence) {
        div("paged-content-wrapper") {
            unsafe { raw(content.toString()) }
        }
    }
}

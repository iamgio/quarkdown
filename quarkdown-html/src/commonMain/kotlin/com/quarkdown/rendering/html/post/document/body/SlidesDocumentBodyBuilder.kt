package com.quarkdown.rendering.html.post.document.body

import kotlinx.html.BODY
import kotlinx.html.div
import kotlinx.html.unsafe

/**
 * [HtmlDocumentBodyBuilder] for [slides][com.quarkdown.core.document.DocumentType.SLIDES] documents.
 */
data object SlidesDocumentBodyBuilder : HtmlDocumentBodyBuilder {
    override fun BODY.build(content: CharSequence) {
        div("reveal") {
            div("slides") {
                unsafe { raw(content.toString()) }
            }
        }
    }
}

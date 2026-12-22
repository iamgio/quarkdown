package com.quarkdown.rendering.html.post.document.body

import kotlinx.html.BODY
import kotlinx.html.aside
import kotlinx.html.id
import kotlinx.html.main
import kotlinx.html.unsafe

/**
 * [HtmlDocumentBodyBuilder] for [plain][com.quarkdown.core.document.DocumentType.PLAIN] documents.
 */
data object PlainDocumentBodyBuilder : HtmlDocumentBodyBuilder {
    override fun BODY.build(content: CharSequence) {
        aside("margin-area") { id = "margin-area-left" }
        main { unsafe { raw(content.toString()) } }
        aside("margin-area") { id = "margin-area-right" }
    }
}

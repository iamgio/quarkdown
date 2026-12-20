package com.quarkdown.rendering.html.post.document.body

import kotlinx.html.BODY
import kotlinx.html.ButtonType
import kotlinx.html.DIV
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.aside
import kotlinx.html.button
import kotlinx.html.dialog
import kotlinx.html.div
import kotlinx.html.footer
import kotlinx.html.header
import kotlinx.html.i
import kotlinx.html.id
import kotlinx.html.input
import kotlinx.html.kbd
import kotlinx.html.main
import kotlinx.html.span
import kotlinx.html.unsafe

/**
 * [HtmlDocumentBodyBuilder] for [docs][com.quarkdown.core.document.DocumentType.DOCS] documents,
 * constructing the header with navigation toggle and search command palette, 3-column layout,
 * footnote area, sibling page navigation container, and footer.
 */
data object DocsDocumentBodyBuilder : HtmlDocumentBodyBuilder {
    override fun BODY.build(content: CharSequence) {
        docsHeader()
        div("content-wrapper") {
            docsSidebar("margin-area-left")
            main {
                unsafe { raw(content.toString()) }
                div {
                    id = "footnote-area"
                    div("footnote-rule")
                }
                div { id = "sibling-pages-button-area" }
                footer {
                    div("position-left")
                    div("position-center")
                    div("position-right")
                }
            }
            docsSidebar("margin-area-right")
        }
    }

    private fun BODY.docsHeader() {
        header {
            aside("margin-area") {
                button(type = ButtonType.button, classes = "docs-icon-button") {
                    id = "docs-nav-toggle"
                    attributes["aria-label"] = "Toggle navigation"
                    attributes["aria-expanded"] = "false"
                    attributes["aria-controls"] = "margin-area-left"
                    i("bi bi-list") {
                        attributes["aria-hidden"] = "true"
                    }
                }
            }
            main {
                docsSearch()
            }
            aside("margin-area")
        }
    }

    private fun FlowContent.docsSearch() {
        div("search-wrapper") {
            button(type = ButtonType.button, classes = "search-field") {
                id = "search-trigger"
                attributes["aria-label"] = "Search"
                attributes["aria-haspopup"] = "dialog"
                attributes["aria-controls"] = "search-dialog"
                i("bi bi-search") {
                    attributes["aria-hidden"] = "true"
                }
                span("search-placeholder") { +"Search" }
                kbd("search-shortcut") {
                    attributes["data-mac"] = "\u2318K"
                    +"Ctrl K"
                }
            }
            docsSearchDialog()
        }
    }

    private fun DIV.docsSearchDialog() {
        dialog(classes = "search-dialog") {
            id = "search-dialog"
            attributes["aria-label"] = "Search documentation"
            div("search-dialog-header") {
                i("bi bi-search") {
                    attributes["aria-hidden"] = "true"
                }
                input(type = InputType.search) {
                    id = "search-input"
                    placeholder = "Search documentation…"
                    attributes["autocomplete"] = "off"
                    attributes["role"] = "combobox"
                    attributes["aria-autocomplete"] = "list"
                    attributes["aria-controls"] = "search-results"
                    attributes["aria-expanded"] = "false"
                }
                button(type = ButtonType.button, classes = "docs-icon-button") {
                    id = "search-clear"
                    attributes["aria-label"] = "Clear search"
                    attributes["hidden"] = ""
                    i("bi bi-x-lg") {
                        attributes["aria-hidden"] = "true"
                    }
                }
                button(type = ButtonType.button, classes = "search-close") {
                    id = "search-close"
                    attributes["aria-label"] = "Close search"
                    kbd { +"Esc" }
                }
            }
            div {
                id = "search-results"
                attributes["role"] = "listbox"
                attributes["hidden"] = ""
            }
            div("search-empty") {
                id = "search-empty"
                attributes["hidden"] = ""
            }
            div("search-dialog-footer") {
                span {
                    kbd { +"↑" }
                    kbd { +"↓" }
                    +" Navigate"
                }
                span {
                    kbd { +"↵" }
                    +" Open"
                }
                span {
                    kbd { +"Esc" }
                    +" Close"
                }
            }
        }
    }

    private fun DIV.docsSidebar(sidebarId: String) {
        aside("margin-area") {
            id = sidebarId
            div("position-top")
            div("position-middle")
            div("position-bottom")
        }
    }
}

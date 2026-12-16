package com.quarkdown.test

import com.quarkdown.core.context.subdocument.subdocumentGraph
import com.quarkdown.core.document.DocumentType
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.VirtualFileSystem
import com.quarkdown.test.util.execute
import com.quarkdown.test.util.getSubdocumentResource
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Tests for `.extend {document}`, automatic pre-expansion `_setup.qd` inclusion
 * ([com.quarkdown.core.pipeline.stages.DocumentSetupStage]), and the implicit `docs`
 * [com.quarkdown.core.document.decorator.DocsDocumentDecorator]
 * ([com.quarkdown.core.pipeline.stages.DocumentDecorationStage]).
 */
class DocsSetupTest {
    @Test
    fun `document extension wraps root content via super override`() {
        execute(
            """
            .extend {document}
                content:
                .super
                    #! .docname

                    .content

            .docname {My Title}

            Body
            """.trimIndent(),
        ) {
            assertEquals("<h1 data-decorative=\"\">My Title</h1><p>Body</p>", it)
        }
    }

    @Test
    fun `document extension composes with element primitive extensions`() {
        execute(
            """
            .extend {heading}
                .container
                    .super

            .extend {document}
                content:
                .super
                    .content

                    Footer

            # Title
            """.trimIndent(),
        ) {
            assertEquals("<div class=\"container\"><h1>Title</h1></div><p>Footer</p>", it)
        }
    }

    @Test
    fun `document extension and where condition evaluate against each subdocument`() {
        val page = Subdocument.Resource(name = "page", path = "page.qd", content = ".docname {Subpage}\n\nSub body")
        execute(
            """
            .docname {Root}
            .extend {document} where:{.docname::equals {Root}::not}
                content:
                .super
                    #! .docname

                    .content

            Root body
            """.trimIndent(),
            subdocumentGraph = { it.addVertex(page).addEdge(Subdocument.Root, page) },
            outputResourceHook = { group ->
                val subHtml = getSubdocumentResource(group, page, this).content
                assertContains(subHtml, "<h1 data-decorative=\"\">Subpage</h1>")
                assertContains(subHtml, "<p>Sub body</p>")
            },
        ) {
            if (subdocument == Subdocument.Root) {
                assertEquals("<p>Root body</p>", it)
            }
        }
    }

    @Test
    fun `implicit docs setup renders title and toc without nav file`() {
        execute(
            """
            .docname {My Docs}
            .doctype {docs}

            ## Section
            """.trimIndent(),
        ) {
            assertContains(it, "page-margin-right-top")
            assertContains(it, "data-role=\"table-of-contents\"")
            assertContains(it, "<h1 data-decorative=\"\">My Docs</h1>")
            assertFalse("data-role=\"page-list\"" in it)
        }
    }

    @Test
    fun `automatic _setup applies declarations, chrome, and non-stacking extensions across root and subdocuments`() {
        val fs =
            VirtualFileSystem("/project").apply {
                write(
                    "_setup.qd",
                    """
                    .doctype {docs}
                    .doclang {en}
                    .docdescription {Common description}
                    .theme {darko} layout:{minimal}

                    .function {badge}
                        label:
                        **[.label]**

                    .pagemargin {topleft}
                        [Home](@)

                    .extend {document}
                        content:
                        .ifnot {.docname::equals {Home}}
                            .htmloptions title:{.docname | Home}

                        .super
                            .content

                            FooterMarker
                    """.trimIndent(),
                )
                write(
                    "_nav.qd",
                    """
                    - [Page 1](page-1.qd)
                    - [Nested](nested/page-2.qd)
                    """.trimIndent(),
                )
                write("page-1.qd", ".docname {Page 1}\n\n## Intro\n\n.badge {v1}")
                write("nested/page-2.qd", ".docname {Nested Page}\n.theme {paperwhite}\n\n## Details\n\n.badge {v2}")
            }

        val renderedByName = mutableMapOf<String, String>()
        val themesByName = mutableMapOf<String, String?>()
        execute(
            """
            .docname {Home}

            ## Welcome

            .badge {root}
            """.trimIndent(),
            fileSystem = fs,
        ) {
            val title = documentInfo.name ?: ""
            renderedByName[title] = it.toString()
            themesByName[title] = documentInfo.theme?.color
            assertEquals(DocumentType.DOCS, documentInfo.type)
            assertEquals("en", documentInfo.locale?.code)
            assertEquals("Common description", documentInfo.description)
            assertEquals(3, subdocumentGraph.vertices.size)
            if (title != "Home") {
                assertEquals("$title | Home", options.html.title)
            }
        }

        assertEquals(setOf("Home", "Page 1", "Nested Page"), renderedByName.keys)
        assertEquals("darko", themesByName["Home"])
        assertEquals("darko", themesByName["Page 1"])
        assertEquals("paperwhite", themesByName["Nested Page"])

        assertContains(renderedByName.getValue("Home"), "<strong>[root]</strong>")
        assertContains(renderedByName.getValue("Page 1"), "<strong>[v1]</strong>")
        assertContains(renderedByName.getValue("Nested Page"), "<strong>[v2]</strong>")

        for ((title, html) in renderedByName) {
            assertContains(html, "page-margin-top-left", message = "Missing user top-left margin in $title")
            assertContains(html, "page-margin-left-top", message = "Missing page list margin in $title")
            assertContains(html, "data-role=\"page-list\"", message = "Missing page list nav in $title")
            assertContains(html, "page-margin-right-top", message = "Missing ToC margin in $title")
            assertContains(html, "data-role=\"table-of-contents\"", message = "Missing ToC nav in $title")
            assertContains(html, "<h1 data-decorative=\"\">$title</h1>", message = "Missing title heading in $title")
            // `.extend {document}` declared in `_setup.qd` must run exactly once on every page, never stacking on subdocuments.
            assertEquals(
                1,
                Regex("FooterMarker").findAll(html).count(),
                message = "Expected single FooterMarker in $title",
            )
        }
    }

    @Test
    fun `automatic _setup applies to non-docs projects too`() {
        val fs =
            VirtualFileSystem("/project").apply {
                write(
                    "_setup.qd",
                    """
                    .function {greet}
                        name:
                        Hello **.name**!
                    """.trimIndent(),
                )
            }

        execute(".greet {world}", fileSystem = fs) {
            assertEquals("<p>Hello <strong>world</strong>!</p>", it)
        }
    }

    @Test
    fun `nested _setup files apply from root down to each subdocument directory`() {
        val fs =
            VirtualFileSystem("/project").apply {
                write(
                    "_setup.qd",
                    """
                    .doctype {docs}
                    .theme {darko}

                    .function {rootfn}
                        content:
                        [R:.content]

                    .pagemargin {topleft}
                        RootMargin

                    .extend {document}
                        content:
                        .super
                            .content

                            RootFooter
                    """.trimIndent(),
                )
                write(
                    "guides/_setup.qd",
                    """
                    .theme {paperwhite}

                    .function {guidefn}
                        content:
                        .rootfn {G:.content}

                    .pagemargin {bottomleft}
                        GuideMargin

                    .extend {document}
                        content:
                        .super
                            .content

                            GuideFooter
                    """.trimIndent(),
                )
                write(
                    "_nav.qd",
                    """
                    - [Guide](guides/intro.qd)
                    - [Deep Guide](guides/advanced/deep.qd)
                    - [Other](other/page.qd)
                    """.trimIndent(),
                )
                write("guides/intro.qd", ".docname {Intro}\n\n.guidefn {a}\n\n[Deep](advanced/deep.qd)")
                write("guides/advanced/deep.qd", ".docname {Deep}\n\n.guidefn {b}")
                write("other/page.qd", ".docname {Other}\n\n.rootfn {c}")
            }

        val renderedByName = mutableMapOf<String, String>()
        val themesByName = mutableMapOf<String, String?>()
        execute(".docname {Home}\n\n.rootfn {home}", fileSystem = fs) {
            val title = documentInfo.name ?: ""
            renderedByName[title] = it.toString()
            themesByName[title] = documentInfo.theme?.color
        }

        assertEquals(setOf("Home", "Intro", "Deep", "Other"), renderedByName.keys)
        assertEquals("darko", themesByName["Home"])
        assertEquals("paperwhite", themesByName["Intro"])
        assertEquals("paperwhite", themesByName["Deep"])
        assertEquals("darko", themesByName["Other"])

        assertContains(renderedByName.getValue("Home"), "[R:home]")
        assertContains(renderedByName.getValue("Intro"), "[R:G:a]")
        assertContains(renderedByName.getValue("Deep"), "[R:G:b]")
        assertContains(renderedByName.getValue("Other"), "[R:c]")

        // Guide pages get both root and guide margins/footers, each applied exactly once.
        for (guidePage in listOf("Intro", "Deep")) {
            val html = renderedByName.getValue(guidePage)
            assertContains(html, "RootMargin")
            assertContains(html, "GuideMargin")
            assertEquals(1, Regex("RootFooter").findAll(html).count(), "Expected single RootFooter in $guidePage")
            assertEquals(1, Regex("GuideFooter").findAll(html).count(), "Expected single GuideFooter in $guidePage")
        }

        // Non-guide pages do not receive `guides/_setup.qd`.
        for (nonGuide in listOf("Home", "Other")) {
            val html = renderedByName.getValue(nonGuide)
            assertContains(html, "RootMargin")
            assertFalse("GuideMargin" in html)
            assertFalse("GuideFooter" in html)
            assertEquals(1, Regex("RootFooter").findAll(html).count(), "Expected single RootFooter in $nonGuide")
        }
    }

    @Test
    fun `implicit docs setup is inactive when switching doctype away from docs`() {
        execute(
            """
            .docname {Plain}
            .doctype {docs}
            .doctype {plain}

            ## Section
            """.trimIndent(),
        ) {
            assertFalse("data-role=\"table-of-contents\"" in it)
            assertFalse("<h1 " in it)
        }
    }
}

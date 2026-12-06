package com.quarkdown.test

import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.pipeline.error.BasePipelineErrorHandler
import com.quarkdown.test.util.execute
import com.quarkdown.test.util.getSubdocumentResource
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests for non-strict error handling, where errors are reported in the output instead of throwing exceptions.
 */
class NonStrictErrorHandlingTest {
    @Test
    fun `at binding time`() {
        execute(".sum {a} {3}", errorHandler = BasePipelineErrorHandler()) {
            assertEquals(
                "<div class=\"box error\">" +
                    "<header><h4>Error: sum</h4></header>" +
                    "<div class=\"box-content\"><p>" +
                    "Cannot call function sum" +
                    "<span class=\"inline-collapse\" data-full-text=\"(Number a, Number b)\" " +
                    "data-collapsed-text=\"(...)\" data-collapsed=\"false\">" +
                    "(Number a, Number b)" +
                    "</span>" +
                    " with arguments " +
                    "<span class=\"inline-collapse\" data-full-text=\"(a, 3)\" " +
                    "data-collapsed-text=\"(...)\" data-collapsed=\"false\">" +
                    "(a, 3)" +
                    "</span>: <br />" +
                    "<em>Not a numeric value: a</em>" +
                    "</p>" +
                    "<pre><code class=\"no-highlight nohljsln\">.sum {a} {3}</code></pre>" +
                    "</div></div>",
                it,
            )
        }
    }

    @Test
    fun `in nested expression`() {
        execute(".if {yes}\n\t.sum {a} {3}", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<h4>Error: sum</h4>")
            assertContains(it, ".sum {a} {3}")
        }
    }

    @Test
    fun `in nested expression, in nested content`() {
        execute(".if {yes}\n\t.row\n\t\t.sum {2} {1} {5}", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<h4>Error: sum</h4>")
        }
    }

    @Test
    fun `invalid value reference`() {
        execute(".if {yes}\n\t.column alignment:{x}\n\t\tHi", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<header><h4>Error: column</h4></header>")
            assertContains(it, "Cannot call function column")
            assertContains(it, "No such element 'x' among values [")
            assertContains(it, "<pre><code class=\"no-highlight nohljsln\">.column alignment:{x}\n\tHi</code></pre>")
        }
    }

    @Test
    fun `at runtime`() {
        execute(".csv {nonexistent}", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<h4>Error: csv</h4>")
            assertContains(it, "Cannot call function csv")
            assertContains(it, "with arguments")
            assertContains(it, "nonexistent does not exist")
            assertContains(it, ".csv {nonexistent}</code></pre>")
        }
    }

    @Test
    fun `multiple layers of nesting`() {
        execute(
            """
            .container
                a

                .row alignment:{center}
                    .if {invalid}
                        b
            """.trimIndent(),
            errorHandler = BasePipelineErrorHandler(),
        ) {
            assertContains(it, "<div class=\"container\"><p>a</p>")
            assertContains(it, "<h4>Error: if</h4>")
            assertContains(it, "Cannot call function if")
            assertContains(it, ".if {invalid}")
        }
    }

    @Test
    fun `infinite recursion renders error box`() {
        execute(
            """
            .function {myfunc}
                .myfunc
            .myfunc
            """.trimIndent(),
            errorHandler = BasePipelineErrorHandler(),
        ) {
            assertContains(it, "box error")
            // The error message depends on the platform: the call depth limit may be reached first, or a stack overflow may occur earlier.
            assertTrue("Maximum function call depth" in it || "Stack overflow" in it)
        }
    }

    @Test
    fun `long source snippet should be folded`() {
        execute(
            """
            .sum {1}
                1
                2
                3
                4
                5
                6
                7
                8
                9
                10
                11
            """.trimIndent(),
            errorHandler = BasePipelineErrorHandler(),
        ) {
            assertContains(it, "9\n... (2 more lines)")
        }
    }

    @Test
    fun `source of a multi-line call in a blockquote`() {
        execute("> .column alignment:{x}\n>     Hi", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<pre><code class=\"no-highlight nohljsln\">.column alignment:{x}\n    Hi</code></pre>")
        }
    }

    @Test
    fun `source of a multi-line call in a list item`() {
        execute("- .column alignment:{x}\n      Hi", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<pre><code class=\"no-highlight nohljsln\">.column alignment:{x}\n    Hi</code></pre>")
        }
    }

    @Test
    fun `source of a call nested in an argument`() {
        execute("x\n\n.center {.column alignment:{x}}", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<pre><code class=\"no-highlight nohljsln\">.column alignment:{x}</code></pre>")
        }
    }

    @Test
    fun `source of a failing call in a chain`() {
        execute("x\n\n.column alignment:{x}::uppercase", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<pre><code class=\"no-highlight nohljsln\">.column alignment:{x}::uppercase</code></pre>")
        }
    }

    @Test
    fun `error box shows where the failing call was written`() {
        execute("a\n\n.sum {a} {3}\n", sourcePath = "/docs/main.qd", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<h4>Error: sum</h4>")
            assertContains(it, "<pre><code class=\"no-highlight nohljsln\">.sum {a} {3}</code></pre><p>at /docs/main.qd:3:1</p>")
        }
    }

    @Test
    fun `error box escapes the file position`() {
        execute("a\n\n.sum {a} {3}\n", sourcePath = "/docs/<b>&.qd", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "at /docs/&lt;b&gt;&amp;.qd:3:1")
            assertFalse(it.contains("<b>&.qd"))
        }
    }

    @Test
    fun `error box of an unresolved function shows where it was written`() {
        execute("a\n\n.nonexistent\n", sourcePath = "/docs/main.qd", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "at /docs/main.qd:3:1")
        }
    }

    @Test
    fun `error box of a call in a quote shows its position in the file`() {
        execute("> a\n> .sum {a} {3}\n", sourcePath = "/docs/main.qd", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "at /docs/main.qd:2:3")
        }
    }

    @Test
    fun `error box of a call in a custom function lists the call it came from`() {
        execute(
            ".function {f}\n    .sum {a} {3}\n\n.f\n",
            sourcePath = "/docs/main.qd",
            errorHandler = BasePipelineErrorHandler(),
        ) {
            assertContains(it, "at /docs/main.qd:2:5<br />at /docs/main.qd:4:1")
        }
    }

    @Test
    fun `error box of a call in an included file shows its position in that file`() {
        execute(".include {location/failing.qd}\n", sourcePath = "/docs/main.qd", errorHandler = BasePipelineErrorHandler()) {
            assertContains(it, "<h4>Error: sum</h4>")
            assertContains(it, Regex("at [^<]*location[/\\\\]failing\\.qd:3:1<br />at /docs/main\\.qd:1:1"))
        }
    }

    @Test
    fun `error box of a call in a file included as a subdocument shows its position in that file`() {
        execute(
            ".include {location/failing.qd} sandbox:{subdocument}\n",
            sourcePath = "/docs/main.qd",
            errorHandler = BasePipelineErrorHandler(),
        ) {
            assertContains(it, Regex("at [^<]*location[/\\\\]failing\\.qd:3:1<br />at /docs/main\\.qd:1:1"))
        }
    }

    @Test
    fun `error box in a linked subdocument shows its position in the subdocument`() {
        val subdocument = Subdocument.Resource(name = "failing", path = "/docs/failing.qd", content = "Text\n\n.sum {a} {3}\n")
        execute(
            "",
            sourcePath = "/docs/main.qd",
            errorHandler = BasePipelineErrorHandler(),
            subdocumentGraph = { it.addVertex(subdocument).addEdge(Subdocument.Root, subdocument) },
            outputResourceHook = { group ->
                assertContains(getSubdocumentResource(group, subdocument, this).content, "at /docs/failing.qd:3:1")
            },
        ) {}
    }

    @Test
    fun `error box shows no position for a document that is not a file`() {
        execute(".sum {a} {3}", errorHandler = BasePipelineErrorHandler()) {
            assertFalse(it.contains("<p>at "))
        }
    }
}

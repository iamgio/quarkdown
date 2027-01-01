package com.quarkdown.test

import com.quarkdown.core.ast.attributes.presence.hasCode
import com.quarkdown.core.function.error.FunctionCallRuntimeException
import com.quarkdown.rendering.markdown.extension.gfm
import com.quarkdown.test.util.execute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Tests for code blocks and inline code.
 */
class CodeTest {
    @Test
    fun inline() {
        execute("`println(\"Hello, world!\")`") {
            assertEquals(
                "<p><span class=\"codespan-content\"><code>println(&quot;Hello, world!&quot;)</code></span></p>",
                it,
            )
            assertFalse(attributes.hasCode)
        }
    }

    @Test
    fun `hex color preview`() {
        execute("`#FF0000`") {
            assertEquals(
                "<p>" +
                    "<span class=\"codespan-content\">" +
                    "<code>#FF0000</code>" +
                    "<span style=\"background-color: rgba(255, 0, 0, 1.0);\" class=\"color-preview\"></span>" +
                    "</span>" +
                    "</p>",
                it,
            )
            assertFalse(attributes.hasCode)
        }
    }

    @Test
    fun `rgb color preview`() {
        execute("`rgba(200, 100, 50, 0.5)`") {
            assertEquals(
                "<p>" +
                    "<span class=\"codespan-content\">" +
                    "<code>rgba(200, 100, 50, 0.5)</code>" +
                    "<span style=\"background-color: rgba(200, 100, 50, 0.5);\" class=\"color-preview\"></span>" +
                    "</span>" +
                    "</p>",
                it,
            )
            assertFalse(attributes.hasCode)
        }
    }

    @Test
    fun block() {
        execute("```\nprintln(\"Hello, world!\")\n```") {
            assertEquals("<pre><code>println(&quot;Hello, world!&quot;)</code></pre>", it)
            assertTrue(attributes.hasCode)
        }
    }

    @Test
    fun `block with language`() {
        execute("```kotlin\nprintln(\"Hello, world!\")\n```") {
            assertEquals("<pre><code class=\"language-kotlin\">println(&quot;Hello, world!&quot;)</code></pre>", it)
            assertTrue(attributes.hasCode)
        }
    }

    @Test
    fun `block with language and caption (gfm)`() {
        execute(
            """
            .code {kotlin} caption:{A snippet}
                fun main() = println("hi")
            """.trimIndent(),
            renderer = { factory, ctx -> factory.gfm(ctx) },
        ) {
            assertEquals(
                "```kotlin\n" +
                    "fun main() = println(\"hi\")\n```\n" +
                    "A snippet\n\n",
                it,
            )
        }
    }

    @Test
    fun `block with language and indentation`() {
        execute("```kotlin\nfun hello() {\n    println(\"Hello, world!\")\n}\n```") {
            assertEquals(
                "<pre><code class=\"language-kotlin\">fun hello() {\n    println(&quot;Hello, world!&quot;)\n}</code></pre>",
                it,
            )
            assertTrue(attributes.hasCode)
        }
    }

    @Test
    fun `block with callouts`() {
        execute(
            """
            .code callouts:{
                - 1: First line
                - 3: Third line
            }
                code 1
                code 2
                code 3
            """.trimIndent(),
        ) {
            assertEquals(
                "<pre class=\"has-code-callouts\"><code data-callouts=\"1,3\">code 1\ncode 2\ncode 3</code></pre>" +
                    "<ul class=\"code-callouts\">" +
                    "<li class=\"code-callout\"><span class=\"code-callout-marker\">1</span>First line</li>" +
                    "<li class=\"code-callout\"><span class=\"code-callout-marker\">2</span>Third line</li>" +
                    "</ul>",
                it,
            )
            assertTrue(attributes.hasCode)
        }
    }

    @Test
    fun `block with callouts from file content`() {
        execute(
            """
            .code callouts:{
                - 2: Second line
            }
                .read {code.txt}
            """.trimIndent(),
        ) {
            assertEquals(
                "<pre class=\"has-code-callouts\"><code data-callouts=\"2\">Line 1\nLine 2\n\nLine 3</code></pre>" +
                    "<ul class=\"code-callouts\">" +
                    "<li class=\"code-callout\"><span class=\"code-callout-marker\">1</span>Second line</li>" +
                    "</ul>",
                it,
            )
        }
    }

    @Test
    fun `block with non-positive callout line number`() {
        assertFailsWith<FunctionCallRuntimeException> {
            execute(
                """
                .code callouts:{
                    - 0: Invalid
                }
                    code 1
                """.trimIndent(),
            ) {}
        }.also { exception ->
            assertIs<IllegalArgumentException>(exception.cause)
        }
    }

    @Test
    fun `block with callouts and focused lines`() {
        execute(
            """
            .code focus:{2..3} callouts:{
                - 2: Focused and marked
            }
                code 1
                code 2
                code 3
            """.trimIndent(),
        ) {
            assertEquals(
                "<pre class=\"has-code-callouts\">" +
                    "<code class=\"focus-lines\" data-callouts=\"2\" data-focus-start=\"2\" data-focus-end=\"3\">" +
                    "code 1\ncode 2\ncode 3" +
                    "</code>" +
                    "</pre>" +
                    "<ul class=\"code-callouts\">" +
                    "<li class=\"code-callout\"><span class=\"code-callout-marker\">1</span>Focused and marked</li>" +
                    "</ul>",
                it,
            )
        }
    }

    @Test
    fun `whitespace-only line does not begin an indented block`() {
        execute("Text\n\n     \n") {
            assertEquals("<p>Text</p>", it)
            assertFalse(attributes.hasCode)
        }
    }

    @Test
    fun `blank lines within an indented block`() {
        execute("    line 1\n\n\n    line 2") {
            assertEquals("<pre><code>line 1\n\n\nline 2</code></pre>", it)
        }
    }

    @Test
    fun `whitespace-only line within an indented block`() {
        execute("    line 1\n     \n    line 2") {
            assertEquals("<pre><code>line 1\n \nline 2</code></pre>", it)
        }
    }

    @Test
    fun `blank line of few spaces within an indented block`() {
        execute("    line 1\n  \n    line 2") {
            assertEquals("<pre><code>line 1\n\nline 2</code></pre>", it)
        }
    }

    // #259
    @Test
    fun `indented block`() {
        execute(
            """
            - indented context .br
                ```
                aaaa
                bbbb
                cccc
                ```
            """.trimIndent(),
        ) {
            assertEquals(
                "<ul><li>indented context <br />" +
                    "<pre><code>aaaa\nbbbb\ncccc</code></pre>" +
                    "</li></ul>",
                it,
            )
        }
    }

    // #32
    @Test
    fun `long block`() {
        execute(
            """
            ```nohighlight
                 1/1       file.ext   - this_is_a_very_long_function_name_indeed()
                 59/59     file.ext   - this_is_a_very_long_function_name_indeed()
                 11/11     file.ext   - this_is_a_very_long_function_name_indeed()
                 11/11     file.ext   - this_is_a_very_long_function_name_indeed()
                 11/11     file.ext   - this_is_a_very_long_function_name_indeed()
                 15/15     file.ext   - this_is_a_very_long_function_name_indeed()
                 4/4       file.ext   - this_is_a_very_long_function_name_indeed()
                 13/13     file.ext   - this_is_a_very_long_function_name_indeed()
                 14/14     file.ext   - this_is_a_very_long_function_name_indeed()
                 4/4       file.ext   - this_is_a_very_long_function_name_indeed()
                 15/15     file.ext   - this_is_a_very_long_function_name_indeed()
                 19/19     file.ext   - this_is_a_very_long_function_name_indeed()
                 12/12     file.ext   - this_is_a_very_long_function_name_indeed()
                 4/4       file.ext   - this_is_a_very_long_function_name_indeed()
                 14/14     file.ext   - this_is_a_very_long_function_name_indeed()
                 2/2       file.ext   - this_is_a_very_long_function_name_indeed()
                 8/8       file.ext   - this_is_a_very_long_function_name_indeed()
                 13/13     file.ext   - this_is_a_very_long_function_name_indeed()
                 4/4       file.ext   - this_is_a_very_long_function_name_indeed()
                 16/16     file.ext   - this_is_a_very_long_function_name_indeed()
            ***  19/21     file.ext   - this_is_a_very_long_function_name_indeed()
                 2/2       file.ext   - this_is_a_very_long_function_name_indeed()
                 2/2       file.ext   - this_is_a_very_long_function_name_indeed()
                 2/2       file.ext   - this_is_a_very_long_function_name_indeed()
                 2/2       file.ext   - this_is_a_very_long_function_name_indeed()
                 2/2       file.ext   - this_is_a_very_long_function_name_indeed()
                 2/2       file.ext   - this_is_a_very_long_function_name_indeed()
                 16/16     file.ext   - this_is_a_very_long_function_name_indeed()
            ***  23/25     file.ext   - this_is_a_very_long_function_name_indeed()
                 1/1       file.ext   - this_is_a_very_long_function_name_indeed()
                 1/1       file.ext   - this_is_a_very_long_function_name_indeed()
                 7/7       file.ext   - this_is_a_very_long_function_name_indeed()
                 3/3       file.ext   - this_is_a_very_long_function_name_indeed()
            ***  81/82     file_1.ext - this_is_a_very_long_function_name_indeed()
            ***  0/87      file_1.ext - this_is_a_very_long_function_name_indeed()
            ```
            """.trimIndent(),
        ) {
            assertTrue(it.startsWith("<pre><code class=\"language-nohighlight\">"))
            assertTrue(it.endsWith("</code></pre>"))
            assertEquals(35, it.lines().size)
        }
    }
}

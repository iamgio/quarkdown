package com.quarkdown.test

import com.quarkdown.core.filesystem.VirtualFileSystem
import com.quarkdown.test.util.execute
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests for explicit context propagation via `.provide` and `.context`.
 */
class ContextPropagationTest {
    @Test
    fun `provided value propagates to directly called helper functions`() {
        execute(
            """
            .function {item}
                name:
                .text {.name} size:{.context {textsize}}

            .function {board}
                textsize:
                .provide {textsize} {.textsize}
                - .item {A}
                - .item {B}

            .board {large}
            """.trimIndent(),
        ) {
            assertEquals(
                "<ul><li><p><span style=\"font-size: var(--qd-size-large, 1em);\">A</span></p></li>" +
                    "<li><p><span style=\"font-size: var(--qd-size-large, 1em);\">B</span></p></li></ul>",
                it,
            )
        }
    }

    @Test
    fun `provided value propagates through nested control flow and multiple call levels`() {
        execute(
            """
            .function {leaf}
                label:
                .label=.context {tag}

            .function {middle}
                .foreach {1..2}
                    i:
                    - .leaf {.i}

            .function {root}
                value:
                .provide {tag} {.value}
                .middle

            .root {ok}
            """.trimIndent(),
        ) {
            assertEquals("<ul><li>1=ok</li></ul><ul><li>2=ok</li></ul>", it)
        }
    }

    @Test
    fun `nested provide shadows outer value and restores on exit`() {
        execute(
            """
            .function {show}
                .context {tone}

            .function {inner}
                .provide {tone} {dark}
                .show

            .function {outer}
                .provide {tone} {light}
                .show

                .inner

                .show

            .outer
            """.trimIndent(),
        ) {
            assertEquals("<p>light</p><p>dark</p><p>light</p>", it)
        }
    }

    @Test
    fun `missing context key returns none and does not leak outside provider scope`() {
        execute(
            """
            .function {show}
                .context {accent}::otherwise {default}

            .function {wrapper}
                .provide {accent} {teal}
                .show

            .show

            .wrapper

            .show
            """.trimIndent(),
        ) {
            assertEquals("<p>default</p><p>teal</p><p>default</p>", it)
        }
    }

    @Test
    fun `providing none shadows an outer provided value`() {
        execute(
            """
            .function {show}
                .context {accent}::otherwise {fallback}

            .function {clear}
                .provide {accent} {.none}
                .show

            .function {outer}
                .provide {accent} {teal}
                .clear

            .outer
            """.trimIndent(),
        ) {
            assertEquals("<p>fallback</p>", it)
        }
    }

    @Test
    fun `provide accepts block values and does not shadow stdlib function names`() {
        execute(
            """
            .function {show}
                .context {size} (.size {1..2})

            .function {wrapper}
                .provide {size}
                    **big**
                .show

            .wrapper
            """.trimIndent(),
        ) {
            assertEquals("<p><strong>big</strong> (2)</p>", it)
        }
    }

    @Test
    fun `shared include shares provided values with the including file`() {
        val fs =
            VirtualFileSystem("/project").apply {
                write("helper.qd", ".context {tone}\n\n.provide {fromInclude} {yes}")
            }

        execute(
            """
            .provide {tone} {light}
            .include {helper.qd}
            .context {fromInclude}
            """.trimIndent(),
            fileSystem = fs,
        ) {
            assertEquals("<p>light</p><p>yes</p>", it)
        }
    }
}

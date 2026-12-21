package com.quarkdown.lsp

import com.quarkdown.lsp.interop.toLsp4j
import com.quarkdown.lsp.model.Completion
import com.quarkdown.lsp.model.CompletionKind
import org.eclipse.lsp4j.InitializeParams
import org.eclipse.lsp4j.InsertTextFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * Tests for LSP protocol-level completion capabilities and item conversion.
 */
class LspCompletionProtocolTest {
    @Test
    fun `server advertises space alongside punctuation completion triggers`() {
        val server = QuarkdownLanguageServer(File("src/jvmTest/resources"))
        val triggers =
            server
                .initialize(InitializeParams())!!
                .get()!!
                .capabilities
                .completionProvider
                .triggerCharacters
        assertContains(triggers, ".")
        assertContains(triggers, ":")
        assertContains(triggers, "{")
        assertContains(triggers, " ")
    }

    @Test
    fun `toLsp4j uses Snippet format only when insertionSnippet is present`() {
        val withSnippet = Completion("align", CompletionKind.FUNCTION, insertionSnippet = $$"align {${1:x}}").toLsp4j()
        assertEquals(InsertTextFormat.Snippet, withSnippet.insertTextFormat)

        val plainValue = Completion("center", CompletionKind.VALUE, insertionSnippet = null).toLsp4j()
        assertEquals(InsertTextFormat.PlainText, plainValue.insertTextFormat)
    }
}

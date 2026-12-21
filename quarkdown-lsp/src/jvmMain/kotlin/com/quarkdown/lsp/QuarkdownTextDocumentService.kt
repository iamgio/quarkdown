package com.quarkdown.lsp

import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.source.Source
import com.quarkdown.core.util.normalizeLineSeparators
import com.quarkdown.lsp.analysis.AnalysisScheduler
import com.quarkdown.lsp.completion.CompletionSupplier
import com.quarkdown.lsp.definition.DefinitionSupplier
import com.quarkdown.lsp.diagnostics.DiagnosticsSupplier
import com.quarkdown.lsp.highlight.SemanticTokensSupplier
import com.quarkdown.lsp.hover.HoverSupplier
import com.quarkdown.lsp.interop.toCursorPosition
import com.quarkdown.lsp.interop.toLsp4j
import com.quarkdown.lsp.ontype.OnTypeFormattingEditSupplier
import com.quarkdown.lsp.subservices.CompletionSubservice
import com.quarkdown.lsp.subservices.DefinitionSubservice
import com.quarkdown.lsp.subservices.DiagnosticsSubservice
import com.quarkdown.lsp.subservices.HoverSubservice
import com.quarkdown.lsp.subservices.OnTypeFormattingSubservice
import com.quarkdown.lsp.subservices.SemanticTokensSubservice
import org.eclipse.lsp4j.CompletionItem
import org.eclipse.lsp4j.CompletionList
import org.eclipse.lsp4j.CompletionParams
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DidChangeTextDocumentParams
import org.eclipse.lsp4j.DidCloseTextDocumentParams
import org.eclipse.lsp4j.DidOpenTextDocumentParams
import org.eclipse.lsp4j.DidSaveTextDocumentParams
import org.eclipse.lsp4j.DocumentOnTypeFormattingParams
import org.eclipse.lsp4j.Hover
import org.eclipse.lsp4j.HoverParams
import org.eclipse.lsp4j.Location
import org.eclipse.lsp4j.LocationLink
import org.eclipse.lsp4j.SemanticTokens
import org.eclipse.lsp4j.SemanticTokensParams
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.eclipse.lsp4j.TextEdit
import org.eclipse.lsp4j.jsonrpc.messages.Either
import org.eclipse.lsp4j.services.TextDocumentService
import java.io.File
import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor

private typealias CompletionResult = CompletableFuture<Either<List<CompletionItem>, CompletionList>>
private typealias DefinitionResult = CompletableFuture<Either<List<Location>, List<LocationLink>>>

/**
 * Service handling text document lifecycle and LSP queries (completion, hover, definition, diagnostics, semantic tokens, formatting).
 */
class QuarkdownTextDocumentService(
    private val server: QuarkdownLanguageServer,
    private val executor: Executor,
    completionSuppliers: List<CompletionSupplier>,
    tokensSuppliers: List<SemanticTokensSupplier>,
    hoverSuppliers: List<HoverSupplier>,
    definitionSuppliers: List<DefinitionSupplier>,
    diagnosticsSuppliers: List<DiagnosticsSupplier>,
    formattingSuppliers: List<OnTypeFormattingEditSupplier>,
    private val analysisScheduler: AnalysisScheduler = AnalysisScheduler.NoOp,
) : TextDocumentService {
    /**
     * Tracks monotonic submission/application revisions for a single open-document session
     * so callbacks from closed sessions or out-of-order analyses are ignored.
     */
    private class DocumentSession {
        private var submittedRevision = 0L
        private var appliedRevision = 0L

        @Synchronized
        fun nextRevision(): Long = ++submittedRevision

        @Synchronized
        fun accept(revision: Long): Boolean {
            if (revision <= appliedRevision) return false
            appliedRevision = revision
            return true
        }
    }

    private val completionService = CompletionSubservice(completionSuppliers)
    private val semanticTokensService = SemanticTokensSubservice(tokensSuppliers)
    private val hoverService = HoverSubservice(hoverSuppliers)
    private val definitionService = DefinitionSubservice(definitionSuppliers)
    private val diagnosticsService = DiagnosticsSubservice(diagnosticsSuppliers)
    private val onTypeFormattingService = OnTypeFormattingSubservice(formattingSuppliers)

    private val documents = ConcurrentHashMap<String, TextDocument>()
    private val sessions = ConcurrentHashMap<String, DocumentSession>()

    // Per-URI lock ensuring diagnostics are published strictly for the latest document snapshot.
    private val publishLocks = ConcurrentHashMap<String, Any>()

    private fun putDocument(
        uri: String,
        text: CharSequence,
        session: DocumentSession,
    ) {
        val normalized = text.normalizeLineSeparators().toString()
        val revision = session.nextRevision()
        val snapshot = documents.compute(uri) { _, current -> current?.withText(normalized) ?: TextDocument(normalized) }!!
        executor.execute { processDiagnostics(uri, snapshot) }

        val source = sourceOf(uri, normalized)
        analysisScheduler.submit(uri, source) { analysis -> onAnalyzed(uri, session, revision, analysis) }
    }

    private fun onAnalyzed(
        uri: String,
        session: DocumentSession,
        revision: Long,
        analysis: DocumentAnalysis,
    ) {
        val updated =
            documents.computeIfPresent(uri) { _, current ->
                if (sessions[uri] !== session || !session.accept(revision)) return@computeIfPresent current
                current.withAnalysis(analysis)
            } ?: return
        if (updated.analysis === analysis) {
            executor.execute { processDiagnostics(uri, updated) }
        }
    }

    private fun sourceOf(
        uri: String,
        text: String,
    ): Source =
        runCatching { File(URI(uri)) }
            .getOrNull()
            ?.let { Source.File(it.path, text) }
            ?: Source.Generated(text)

    private fun processDiagnostics(
        uri: String,
        document: TextDocument,
    ) {
        if (documents[uri] !== document) return
        val diagnostics: List<Diagnostic> =
            diagnosticsService
                .process(params = Unit, document)
                .map { it.toLsp4j(document.text) }
        synchronized(publishLocks.computeIfAbsent(uri) { Any() }) {
            if (documents[uri] === document) server.publishDiagnostics(uri, diagnostics)
        }
    }

    private fun getDocument(document: TextDocumentIdentifier): TextDocument =
        documents[document.uri]
            ?: throw IllegalArgumentException("No document found for URI: ${document.uri}")

    override fun didOpen(didOpenTextDocumentParams: DidOpenTextDocumentParams) {
        val uri = didOpenTextDocumentParams.textDocument.uri
        server.log(
            "Operation 'text/didOpen'" +
                "' {fileUri: '" + uri + "'} opened",
        )
        val session = DocumentSession()
        sessions[uri] = session
        documents.remove(uri)
        putDocument(uri, didOpenTextDocumentParams.textDocument.text, session)
    }

    override fun didChange(didChangeTextDocumentParams: DidChangeTextDocumentParams) {
        server.log("Operation 'text/didChange'")

        val uri = didChangeTextDocumentParams.textDocument.uri
        val session = sessions.computeIfAbsent(uri) { DocumentSession() }
        putDocument(
            uri,
            didChangeTextDocumentParams.contentChanges
                .firstOrNull()
                ?.text
                ?: "",
            session,
        )
    }

    override fun didClose(didCloseTextDocumentParams: DidCloseTextDocumentParams) {
        server.log("Operation 'text/didClose'")

        val uri = didCloseTextDocumentParams.textDocument.uri
        sessions.remove(uri)
        documents.remove(uri)
        publishLocks.remove(uri)
        analysisScheduler.cancel(uri)
    }

    override fun didSave(didSaveTextDocumentParams: DidSaveTextDocumentParams) {
        server.log("Operation 'text/didSave'")
    }

    override fun completion(params: CompletionParams): CompletionResult {
        val document = getDocument(params.textDocument)

        return CompletableFuture.supplyAsync({
            server.log("Operation 'text/completion'")
            Either.forLeft(completionService.process(params.position.toCursorPosition(), document).map { it.toLsp4j() })
        }, executor)
    }

    override fun resolveCompletionItem(unresolved: CompletionItem): CompletableFuture<CompletionItem> =
        CompletableFuture.completedFuture(unresolved)

    override fun semanticTokensFull(params: SemanticTokensParams): CompletableFuture<SemanticTokens> {
        server.log("Operation 'text/semanticTokens/full'")

        val document = getDocument(params.textDocument)
        return CompletableFuture.completedFuture(SemanticTokens(semanticTokensService.process(params = Unit, document)))
    }

    override fun hover(params: HoverParams): CompletableFuture<Hover?>? {
        server.log("Operation 'text/hover'")

        val document = getDocument(params.textDocument)
        return CompletableFuture.completedFuture(
            hoverService.process(params.position.toCursorPosition(), document)?.toLsp4j(),
        )
    }

    override fun definition(params: DefinitionParams): DefinitionResult {
        server.log("Operation 'text/definition'")

        val document = getDocument(params.textDocument)
        val locations =
            definitionService
                .process(params.position.toCursorPosition(), document)
                .map { it.toLsp4j(fallbackUri = params.textDocument.uri) }
        return CompletableFuture.completedFuture(Either.forLeft(locations))
    }

    override fun onTypeFormatting(params: DocumentOnTypeFormattingParams): CompletableFuture<List<TextEdit?>?>? {
        server.log("Operation 'text/onTypeFormatting'")

        val document = getDocument(params.textDocument)
        return CompletableFuture.completedFuture(
            onTypeFormattingService.process(params.position.toCursorPosition(), document).map { it.toLsp4j() },
        )
    }
}

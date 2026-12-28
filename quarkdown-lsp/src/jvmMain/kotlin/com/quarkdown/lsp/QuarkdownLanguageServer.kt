package com.quarkdown.lsp

import com.quarkdown.core.filesystem.toFsEntry
import com.quarkdown.lsp.analysis.AnalysisConfig
import com.quarkdown.lsp.analysis.AnalysisScheduler
import com.quarkdown.lsp.analysis.CoroutineAnalysisScheduler
import com.quarkdown.lsp.analysis.WorkspaceDocumentAnalyzer
import com.quarkdown.lsp.cache.CacheableFunctionCatalogue
import com.quarkdown.lsp.catalogue.AnalysisFunctionCatalogue
import com.quarkdown.lsp.catalogue.DocsFunctionCatalogue
import com.quarkdown.lsp.catalogue.FunctionCatalogue
import com.quarkdown.lsp.catalogue.plus
import com.quarkdown.lsp.completion.CompletionSuppliersFactory
import com.quarkdown.lsp.definition.DefinitionSuppliersFactory
import com.quarkdown.lsp.diagnostics.DiagnosticsSuppliersFactory
import com.quarkdown.lsp.documentation.DirectoryDocsIndexSource
import com.quarkdown.lsp.documentation.DocsIndexSource
import com.quarkdown.lsp.highlight.SemanticTokensSuppliersFactory
import com.quarkdown.lsp.highlight.TokenType
import com.quarkdown.lsp.hover.HoverSuppliersFactory
import com.quarkdown.lsp.ontype.OnTypeFormattingSuppliersFactory
import com.quarkdown.lsp.pattern.QuarkdownPatterns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.eclipse.lsp4j.CompletionOptions
import org.eclipse.lsp4j.Diagnostic
import org.eclipse.lsp4j.DocumentOnTypeFormattingOptions
import org.eclipse.lsp4j.InitializeParams
import org.eclipse.lsp4j.InitializeResult
import org.eclipse.lsp4j.MessageParams
import org.eclipse.lsp4j.MessageType
import org.eclipse.lsp4j.PublishDiagnosticsParams
import org.eclipse.lsp4j.SemanticTokensLegend
import org.eclipse.lsp4j.SemanticTokensWithRegistrationOptions
import org.eclipse.lsp4j.ServerCapabilities
import org.eclipse.lsp4j.TextDocumentSyncKind
import org.eclipse.lsp4j.jsonrpc.messages.Either
import org.eclipse.lsp4j.services.LanguageClient
import org.eclipse.lsp4j.services.LanguageClientAware
import org.eclipse.lsp4j.services.LanguageServer
import org.eclipse.lsp4j.services.TextDocumentService
import org.eclipse.lsp4j.services.WorkspaceService
import java.io.File
import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.concurrent.ForkJoinPool
import kotlin.system.exitProcess

/**
 * Quarkdown Language Server implementation.
 *
 * @param quarkdownDirectory directory containing the Quarkdown distribution, if available
 * @param executor executor used to dispatch background work (catalogue warm-up, diagnostics, completion)
 * @param onExit hook invoked on the LSP `exit` notification (defaults to terminating the JVM)
 * @param analysisConfig enables background dynamic analysis when non-null
 */
class QuarkdownLanguageServer(
    private val quarkdownDirectory: File?,
    private val executor: Executor = ForkJoinPool.commonPool(),
    private val onExit: () -> Unit = { exitProcess(0) },
    analysisConfig: AnalysisConfig? = null,
) : LanguageServer,
    LanguageClientAware {
    private val docsDirectory: File?
        get() = quarkdownDirectory?.resolve("docs")?.takeIf { it.isDirectory }

    /**
     * Source of the documentation index backed by [docsDirectory], if available.
     */
    val docsIndexSource: DocsIndexSource?
        get() = docsDirectory?.toFsEntry()?.let(::DirectoryDocsIndexSource)

    /**
     * @throws IllegalArgumentException if the documentation directory is unavailable
     */
    fun docsIndexSourceOrThrow(): DocsIndexSource = requireNotNull(docsIndexSource) { "Documentation directory is not available" }

    private val docsCatalogue: FunctionCatalogue = DocsFunctionCatalogue(docsIndexSourceOrThrow())

    private val interactiveCatalogue: FunctionCatalogue =
        AnalysisFunctionCatalogue(allowStale = true) + docsCatalogue

    private val diagnosticsCatalogue: FunctionCatalogue =
        AnalysisFunctionCatalogue(allowStale = false) + docsCatalogue

    private val workspaceAnalyzer: WorkspaceDocumentAnalyzer? =
        analysisConfig?.let(::WorkspaceDocumentAnalyzer)

    // Serializes background analyses across all open documents onto a single worker thread.
    private val analysisScope: CoroutineScope? =
        analysisConfig?.let { CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1)) }

    private val analysisScheduler: AnalysisScheduler =
        if (analysisConfig != null && workspaceAnalyzer != null && analysisScope != null) {
            CoroutineAnalysisScheduler(
                scope = analysisScope,
                debounce = analysisConfig.debounce,
                budget = analysisConfig.budget,
                analyze = workspaceAnalyzer::analyze,
            )
        } else {
            AnalysisScheduler.NoOp
        }

    private val textDocumentService: TextDocumentService =
        QuarkdownTextDocumentService(
            this,
            executor,
            CompletionSuppliersFactory.default(interactiveCatalogue),
            SemanticTokensSuppliersFactory.default(),
            HoverSuppliersFactory.default(interactiveCatalogue),
            DefinitionSuppliersFactory.default(),
            DiagnosticsSuppliersFactory.default(diagnosticsCatalogue),
            OnTypeFormattingSuppliersFactory.default(),
            analysisScheduler,
        )

    private val completionTriggers =
        with(QuarkdownPatterns.FunctionCall) {
            listOf(
                BEGIN,
                CHAIN_SEPARATOR.last().toString(),
                ARGUMENT_BEGIN,
                " ",
            )
        }

    private val onTypeFormattingOptions = DocumentOnTypeFormattingOptions("\n")

    private val workspaceService: WorkspaceService = QuarkdownWorkspaceService(this)

    private lateinit var client: LanguageClient

    override fun initialize(params: InitializeParams?): CompletableFuture<InitializeResult?>? {
        workspaceAnalyzer?.workspaceRoots = params?.workspaceRoots().orEmpty()

        val legend =
            SemanticTokensLegend(
                TokenType.legend,
                emptyList(),
            )

        val serverCaps =
            ServerCapabilities().apply {
                textDocumentSync = Either.forLeft(TextDocumentSyncKind.Full)
                completionProvider = CompletionOptions(true, completionTriggers)
                hoverProvider = Either.forLeft(true)
                definitionProvider = Either.forLeft(true)
                semanticTokensProvider = SemanticTokensWithRegistrationOptions(legend, true, null)
                documentOnTypeFormattingProvider = onTypeFormattingOptions
            }
        val response = InitializeResult(serverCaps)

        // Warm up the static documentation catalogue asynchronously.
        docsIndexSource?.let { docs ->
            executor.execute { CacheableFunctionCatalogue.storeCatalogue(docs) }
        }

        return CompletableFuture.completedFuture(response)
    }

    override fun shutdown(): CompletableFuture<in Any>? {
        analysisScheduler.close()
        analysisScope?.cancel()
        return CompletableFuture.completedFuture(null)
    }

    override fun exit() = onExit()

    override fun getTextDocumentService() = textDocumentService

    override fun getWorkspaceService() = workspaceService

    override fun connect(client: LanguageClient?) {
        this.client = client ?: throw IllegalStateException("Language client cannot be null")
    }

    /**
     * Publishes diagnostics to the client.
     */
    fun publishDiagnostics(
        uri: String,
        diagnostics: List<Diagnostic>,
    ) {
        client.publishDiagnostics(PublishDiagnosticsParams(uri, diagnostics))
    }

    /**
     * Logs a message to the client.
     */
    fun log(message: String) {
        client.logMessage(MessageParams(MessageType.Log, message))
    }
}

@Suppress("DEPRECATION")
private fun InitializeParams.workspaceRoots(): List<File> {
    val uris = workspaceFolders?.map { it.uri } ?: listOfNotNull(rootUri)
    return uris.mapNotNull { uri -> runCatching { File(URI(uri)).canonicalFile }.getOrNull() }
}

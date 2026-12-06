package com.quarkdown.lsp

import com.quarkdown.lsp.analysis.AnalysisConfig
import org.eclipse.lsp4j.jsonrpc.Launcher
import org.eclipse.lsp4j.services.LanguageClient
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.system.exitProcess

/**
 * Launches the [QuarkdownLanguageServer] over the given JSON-RPC streams.
 *
 * @param quarkdownDirectory directory containing the Quarkdown distribution, if available
 * @param input input stream for JSON-RPC messages (defaults to stdin)
 * @param output output stream for JSON-RPC messages (defaults to stdout)
 * @param executor executor used by LSP4J and background server tasks
 * @param onExit hook invoked on the LSP `exit` notification (defaults to terminating the JVM)
 * @param analysisConfig enables background dynamic analysis when non-null
 */
class QuarkdownLanguageServerLauncher(
    quarkdownDirectory: File?,
    private val input: InputStream = System.`in`,
    private val output: OutputStream = System.out,
    private val executor: ExecutorService = Executors.newCachedThreadPool(),
    onExit: () -> Unit = { exitProcess(0) },
    analysisConfig: AnalysisConfig? = null,
) {
    private val languageServer = QuarkdownLanguageServer(quarkdownDirectory, executor, onExit, analysisConfig)

    private val launcher by lazy {
        Launcher
            .Builder<LanguageClient>()
            .setLocalService(languageServer)
            .setRemoteInterface(LanguageClient::class.java)
            .setInput(input)
            .setOutput(output)
            .setExecutorService(executor)
            .create()
    }

    /**
     * Starts listening for JSON-RPC messages on [input] and returns the listener future
     * without blocking the calling thread.
     */
    fun startListeningAsync(): Future<Void> {
        languageServer.connect(launcher.remoteProxy)
        return launcher.startListening()
    }

    /**
     * Starts listening for JSON-RPC messages and blocks until the connection closes.
     */
    fun startListening() {
        startListeningAsync().get()
    }
}

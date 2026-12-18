package com.quarkdown.lsp.definition

import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.filesystem.toFsEntry
import com.quarkdown.core.function.library.LibraryExporter
import com.quarkdown.core.packages.PackageResolver
import com.quarkdown.core.packages.ResolvedPackage
import com.quarkdown.core.source.Source
import com.quarkdown.lsp.QuarkdownLanguageServer
import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.analysis.AnalysisConfig
import com.quarkdown.lsp.analysis.WorkspaceDocumentAnalyzer
import com.quarkdown.lsp.interop.toLsp4j
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.model.DefinitionLocation
import com.quarkdown.lsp.subservices.DefinitionSubservice
import com.quarkdown.lsp.util.offsetToPosition
import com.quarkdown.stdlib.Stdlib
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.DidOpenTextDocumentParams
import org.eclipse.lsp4j.InitializeParams
import org.eclipse.lsp4j.MessageActionItem
import org.eclipse.lsp4j.MessageParams
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.PublishDiagnosticsParams
import org.eclipse.lsp4j.ShowMessageRequestParams
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.eclipse.lsp4j.TextDocumentItem
import org.eclipse.lsp4j.WorkspaceFolder
import org.eclipse.lsp4j.services.LanguageClient
import java.io.File
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class DefinitionSuppliersTest {
    private val directory = createTempDirectory().toFile().canonicalFile
    private val subservice = DefinitionSubservice(DefinitionSuppliersFactory.default())

    @AfterTest
    fun cleanup() {
        directory.deleteRecursively()
    }

    private fun analyzeFile(
        text: String,
        relativePath: String = "main.qd",
        packageResolver: PackageResolver = PackageResolver.Unsupported,
    ): TextDocument {
        val file = File(directory, relativePath).apply { parentFile.mkdirs() }
        val analyzer =
            WorkspaceDocumentAnalyzer(
                config = AnalysisConfig(libraries = { LibraryExporter.exportAll(Stdlib) }, packageResolver = packageResolver),
                workspaceRoots = listOf(directory),
            )
        val analysis = analyzer.analyze(Source.File(file.absolutePath, text))
        return TextDocument(text, analysis)
    }

    private fun analyzeGenerated(text: String): TextDocument {
        val analyzer = WorkspaceDocumentAnalyzer(AnalysisConfig(libraries = { LibraryExporter.exportAll(Stdlib) }))
        return TextDocument(text, analyzer.analyze(Source.Generated(text)))
    }

    private fun definitionsAt(
        document: TextDocument,
        offset: Int,
    ): List<DefinitionLocation> = subservice.process(offsetToPosition(document.text, offset), document)

    @Test
    fun `jumps to same-file function definition across entire identifier span`() {
        val text = ".function {greet}\n    name:\n    Hi .name\n\n.greet {world}\n"
        val doc = analyzeFile(text)
        val mainPath = File(directory, "main.qd").canonicalPath
        val callStart = text.lastIndexOf("greet")

        for (offset in listOf(callStart, callStart + 2, callStart + "greet".length)) {
            val location = definitionsAt(doc, offset).single()
            assertEquals(mainPath, location.path)
            assertEquals(CursorPosition(0, 0), location.start)
        }
    }

    @Test
    fun `jumps to initial variable declaration even after reassignment`() {
        val text = ".var {counter} {1}\n\n.counter {2}\n\n.counter\n"
        val doc = analyzeFile(text)

        val fromRead = definitionsAt(doc, text.lastIndexOf("counter")).single()
        val fromWrite = definitionsAt(doc, text.indexOf(".counter {2}") + 1).single()

        assertEquals(CursorPosition(0, 0), fromRead.start)
        assertEquals(CursorPosition(0, 0), fromWrite.start)
    }

    @Test
    fun `jumps to each segment of a chained function call`() {
        val text =
            """
            .var {msg} {hello}

            .function {shout}
                x:
                .x

            .function {wrap}
                y:
                [.y]

            .msg::shout::wrap
            """.trimIndent()
        val doc = analyzeFile(text)

        val callLine = text.lastIndexOf(".msg::shout::wrap")
        assertEquals(CursorPosition(0, 0), definitionsAt(doc, callLine + 1).single().start)
        assertEquals(CursorPosition(2, 0), definitionsAt(doc, text.lastIndexOf("shout")).single().start)
        assertEquals(CursorPosition(6, 0), definitionsAt(doc, text.lastIndexOf("wrap")).single().start)
    }

    @Test
    fun `jumps to nested function call inside argument`() {
        val text = ".function {outer}\n    x:\n    .x\n\n.function {inner}\n    hi\n\n.outer {.inner}\n"
        val doc = analyzeFile(text)

        val outerCall = definitionsAt(doc, text.lastIndexOf("outer")).single()
        val innerCall = definitionsAt(doc, text.lastIndexOf("inner")).single()

        assertEquals(CursorPosition(0, 0), outerCall.start)
        assertEquals(CursorPosition(4, 0), innerCall.start)
    }

    @Test
    fun `jumps to lambda parameters in function, foreach, and let bodies`() {
        val text =
            """
            .function {greet}
                from to?:
                Hello .to from .from

            .foreach {1..2}
                item:
                .item

            .let {42}
                val:
                .val
            """.trimIndent()
        val doc = analyzeFile(text)

        // Unexecuted function body: jumps to exact parameter identifier spans.
        val toLoc = definitionsAt(doc, text.indexOf(".to") + 1).single()
        assertEquals(CursorPosition(1, 9), toLoc.start)
        assertEquals(CursorPosition(1, 11), toLoc.end)

        val fromLoc = definitionsAt(doc, text.indexOf(".from") + 1).single()
        assertEquals(CursorPosition(1, 4), fromLoc.start)
        assertEquals(CursorPosition(1, 8), fromLoc.end)

        // Executed loop and let bodies.
        val itemLoc = definitionsAt(doc, text.indexOf(".item") + 1).single()
        assertEquals(CursorPosition(5, 4), itemLoc.start)
        assertEquals(CursorPosition(5, 8), itemLoc.end)

        val valLoc = definitionsAt(doc, text.indexOf(".val") + 1).single()
        assertEquals(CursorPosition(9, 4), valLoc.start)
        assertEquals(CursorPosition(9, 7), valLoc.end)
    }

    @Test
    fun `shadowed parameter jumps to inner parameter rather than outer function`() {
        val text =
            """
            .function {item}
                outer

            .foreach {1..2}
                item:
                .item
            """.trimIndent()
        val doc = analyzeFile(text)

        val loc = definitionsAt(doc, text.lastIndexOf(".item") + 1).single()
        assertEquals(CursorPosition(4, 4), loc.start)
        assertEquals(CursorPosition(4, 8), loc.end)
    }

    @Test
    fun `jumps to target function from extend argument and super call`() {
        val text =
            """
            .function {greet}
                name:
                Hello, .name

            .extend {greet}
                name:
                .super name:{.name}

            .extend {heading}
                .super
            """.trimIndent()
        val doc = analyzeFile(text)

        // Target argument in `.extend {greet}`.
        val fromExtendArg = definitionsAt(doc, text.indexOf("{greet}", startIndex = 20) + 1).single()
        assertEquals(CursorPosition(0, 0), fromExtendArg.start)

        // `.super` inside `.extend {greet}` jumps to `.function {greet}`.
        val fromCustomSuper = definitionsAt(doc, text.indexOf(".super") + 1).single()
        assertEquals(CursorPosition(0, 0), fromCustomSuper.start)

        // Parameter inside `.extend {greet}` jumps to `.extend`'s parameter header.
        val fromExtendParam = definitionsAt(doc, text.lastIndexOf(".name") + 1).single()
        assertEquals(CursorPosition(5, 4), fromExtendParam.start)
        assertEquals(CursorPosition(5, 8), fromExtendParam.end)

        // `.super` inside `.extend {heading}` (stdlib) returns empty cleanly.
        assertTrue(definitionsAt(doc, text.lastIndexOf(".super") + 1).isEmpty())
    }

    @Test
    fun `jumps to cross-file declarations from include, nested _setup, and installed packages`() {
        val defs = File(directory, "defs.qd").apply { writeText("\n.function {fromdefs}\n    ok\n") }
        val rootSetup = File(directory, "_setup.qd").apply { writeText(".function {fromsetup}\n    ok\n") }
        val pkgDir = File(directory, "pkgs/demo").apply { mkdirs() }
        val pkgMain = File(pkgDir, "main.qd").apply { writeText(".function {frompkg}\n    ok\n") }

        val resolver =
            object : PackageResolver {
                override fun locate(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage? =
                    if (reference == "@atoms/demo:1.0.0") {
                        ResolvedPackage(pkgDir.toFsEntry(), pkgMain.toFsEntry())
                    } else {
                        null
                    }

                override fun install(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage = error("Should never install")
            }

        val text =
            """
            .include {../defs.qd}
            .include {@atoms/demo:1.0.0}

            .fromdefs
            .fromsetup
            .frompkg
            """.trimIndent()
        val doc = analyzeFile(text, relativePath = "guides/page.qd", packageResolver = resolver)

        val defsLoc = definitionsAt(doc, text.indexOf(".fromdefs") + 1).single()
        assertEquals(defs.canonicalPath, defsLoc.path)
        assertEquals(CursorPosition(1, 0), defsLoc.start)

        val setupLoc = definitionsAt(doc, text.indexOf(".fromsetup") + 1).single()
        assertEquals(rootSetup.canonicalPath, setupLoc.path)
        assertEquals(CursorPosition(0, 0), setupLoc.start)

        val pkgLoc = definitionsAt(doc, text.indexOf(".frompkg") + 1).single()
        assertEquals(pkgMain.canonicalPath, pkgLoc.path)
        assertEquals(CursorPosition(0, 0), pkgLoc.start)
    }

    @Test
    fun `jumps to file and package targets in include, includeall, subdocument, read, and csv`() {
        val defs = File(directory, "defs.qd").apply { writeText("hi") }
        val intro =
            File(directory, "chapters/intro.qd").apply {
                parentFile.mkdirs()
                writeText("# Intro")
            }
        val notes = File(directory, "notes.txt").apply { writeText("note") }
        val table = File(directory, "data.csv").apply { writeText("a,b\n1,2") }
        val pkgDir = File(directory, "pkgs/demo").apply { mkdirs() }
        val pkgMain = File(pkgDir, "main.qd").apply { writeText("") }

        val resolver =
            object : PackageResolver {
                override fun locate(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage? =
                    if (reference == "@atoms/demo:1.0.0") {
                        ResolvedPackage(pkgDir.toFsEntry(), pkgMain.toFsEntry())
                    } else {
                        null
                    }

                override fun install(
                    reference: String,
                    projectRoot: FsEntry,
                ): ResolvedPackage = error("Should never install")
            }

        val text =
            """
            .include {defs.qd}
            .include path:{@atoms/demo:1.0.0}
            .subdocument {chapters/intro.qd} label:{Intro}
            .read {notes.txt}
            .csv {data.csv}
            .includeall
                - defs.qd
                - @atoms/demo:1.0.0
            """.trimIndent()
        val doc = analyzeFile(text, packageResolver = resolver)

        assertEquals(DefinitionLocation.fileStart(defs.canonicalPath), definitionsAt(doc, text.indexOf("defs.qd")).single())
        assertEquals(DefinitionLocation.fileStart(pkgMain.canonicalPath), definitionsAt(doc, text.indexOf("@atoms/demo")).single())
        assertEquals(DefinitionLocation.fileStart(intro.canonicalPath), definitionsAt(doc, text.indexOf("chapters/intro.qd")).single())
        // Label argument of `.subdocument` must not jump to a file.
        assertTrue(definitionsAt(doc, text.indexOf("Intro")).isEmpty())
        assertEquals(DefinitionLocation.fileStart(notes.canonicalPath), definitionsAt(doc, text.indexOf("notes.txt")).single())
        assertEquals(DefinitionLocation.fileStart(table.canonicalPath), definitionsAt(doc, text.indexOf("data.csv")).single())

        // `.includeall` body list items.
        assertEquals(DefinitionLocation.fileStart(defs.canonicalPath), definitionsAt(doc, text.lastIndexOf("defs.qd")).single())
        assertEquals(DefinitionLocation.fileStart(pkgMain.canonicalPath), definitionsAt(doc, text.lastIndexOf("@atoms/demo")).single())
    }

    @Test
    fun `file reference resolution blocks paths outside the workspace and missing files`() {
        val outside = createTempDirectory().toFile().canonicalFile
        try {
            val secret = File(outside, "secret.qd").apply { writeText("secret") }
            val text = ".include {${secret.absolutePath}}\n.include {missing.qd}\n"
            val doc = analyzeFile(text)

            assertTrue(definitionsAt(doc, text.indexOf("secret.qd")).isEmpty())
            assertTrue(definitionsAt(doc, text.indexOf("missing.qd")).isEmpty())
        } finally {
            outside.deleteRecursively()
        }
    }

    @Test
    fun `jumps to local files in markdown links and ignores external urls and anchors`() {
        val intro =
            File(directory, "chapters/intro.qd").apply {
                parentFile.mkdirs()
                writeText("# Intro")
            }
        val text =
            """
            .function {label}
                Hi

            See [Introduction](chapters/intro.qd#sec) and [.label](chapters/intro.qd).
            External [site](https://example.com) and [anchor](#top).
            """.trimIndent()
        val doc = analyzeFile(text)

        assertEquals(
            DefinitionLocation.fileStart(intro.canonicalPath),
            definitionsAt(doc, text.indexOf("chapters/intro.qd")).single(),
        )
        // Function call inside link label prioritizes jumping to the function definition.
        val labelLoc = definitionsAt(doc, text.indexOf(".label") + 1).single()
        assertEquals(CursorPosition(0, 0), labelLoc.start)

        // External URL and same-page anchor do not resolve to files.
        assertTrue(definitionsAt(doc, text.indexOf("https://example.com")).isEmpty())
        assertTrue(definitionsAt(doc, text.indexOf("#top")).isEmpty())
    }

    @Test
    fun `native functions, plain text, and unanalyzed documents return empty`() {
        val text = ".sum {1} {2}\nPlain text\n"
        val analyzed = analyzeFile(text)
        assertTrue(definitionsAt(analyzed, text.indexOf("sum")).isEmpty())
        assertTrue(definitionsAt(analyzed, text.indexOf("Plain")).isEmpty())

        val unanalyzed = TextDocument(".function {f}\n    x\n\n.f\n")
        assertTrue(definitionsAt(unanalyzed, unanalyzed.text.lastIndexOf("f")).isEmpty())
    }

    @Test
    fun `generated unsaved buffer returns null path and falls back to document uri in lsp4j interop`() {
        val text = ".function {greet}\n    hi\n\n.greet\n"
        val doc = analyzeGenerated(text)

        val loc = definitionsAt(doc, text.lastIndexOf("greet")).single()
        assertNull(loc.path)
        assertEquals(CursorPosition(0, 0), loc.start)

        val lspLocation = loc.toLsp4j(fallbackUri = "untitled:Untitled-1")
        assertEquals("untitled:Untitled-1", lspLocation.uri)
        assertEquals(Position(0, 0), lspLocation.range.start)
    }

    @Test
    fun `language server advertises definition capability and serves definition requests`() {
        val defs = File(directory, "defs.qd").apply { writeText(".function {helper}\n    ok\n") }
        val main = File(directory, "main.qd")
        val text = ".include {defs.qd}\n\n.helper\n"

        val diagnosticsLatch = CountDownLatch(2)
        val server =
            QuarkdownLanguageServer(
                quarkdownDirectory = File("src/jvmTest/resources"),
                executor = Executor(Runnable::run),
                onExit = {},
                analysisConfig =
                    AnalysisConfig(
                        libraries = { LibraryExporter.exportAll(Stdlib) },
                        debounce = 1.milliseconds,
                    ),
            )
        server.connect(
            object : LanguageClient {
                override fun telemetryEvent(obj: Any?) = Unit

                override fun publishDiagnostics(diagnostics: PublishDiagnosticsParams?) {
                    diagnosticsLatch.countDown()
                }

                override fun showMessage(messageParams: MessageParams?) = Unit

                override fun showMessageRequest(requestParams: ShowMessageRequestParams?): CompletableFuture<MessageActionItem> =
                    CompletableFuture.completedFuture(null)

                override fun logMessage(message: MessageParams?) = Unit
            },
        )

        try {
            val initParams =
                InitializeParams().apply {
                    workspaceFolders = listOf(WorkspaceFolder(directory.toURI().toString(), "ws"))
                }
            val initResult = server.initialize(initParams)!!.get(5, TimeUnit.SECONDS)!!
            assertEquals(true, initResult.capabilities.definitionProvider?.left)

            val mainUri = main.toURI().toString()
            server.textDocumentService.didOpen(
                DidOpenTextDocumentParams(TextDocumentItem(mainUri, "quarkdown", 1, text)),
            )
            // Wait for background analysis to complete (second diagnostics publication).
            assertTrue(diagnosticsLatch.await(10, TimeUnit.SECONDS))

            val result =
                server.textDocumentService
                    .definition(DefinitionParams(TextDocumentIdentifier(mainUri), Position(2, 3)))
                    .get(5, TimeUnit.SECONDS)
            val locations = result.left
            assertEquals(1, locations.size)
            assertEquals(defs.canonicalFile.toURI().toString(), locations.single().uri)
            assertEquals(Position(0, 0), locations.single().range.start)
        } finally {
            server.shutdown()
        }
    }
}

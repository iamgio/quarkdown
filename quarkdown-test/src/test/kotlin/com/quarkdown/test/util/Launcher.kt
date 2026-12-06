package com.quarkdown.test.util

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.options.MutableContextOptions
import com.quarkdown.core.context.subdocument.subdocumentGraph
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.document.sub.SubdocumentOutputNaming
import com.quarkdown.core.filesystem.DiskFileSystem
import com.quarkdown.core.filesystem.FileSystem
import com.quarkdown.core.flavor.RendererFactory
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.graph.VisitableOnceGraph
import com.quarkdown.core.packages.PackageResolver
import com.quarkdown.core.permissions.Permission
import com.quarkdown.core.pipeline.Pipeline
import com.quarkdown.core.pipeline.PipelineHooks
import com.quarkdown.core.pipeline.PipelineOptions
import com.quarkdown.core.pipeline.error.PipelineErrorHandler
import com.quarkdown.core.pipeline.error.StrictPipelineErrorHandler
import com.quarkdown.core.pipeline.output.OutputResource
import com.quarkdown.core.rendering.RenderingComponents
import com.quarkdown.core.source.Source
import com.quarkdown.rendering.html.extension.html
import com.quarkdown.stdlib.Stdlib
import java.io.File

// Folder to retrieve test data from.
const val DATA_FOLDER = "src/test/resources/data"

// Folder to retrieve 'dummy' libraries from, relative to the data folder.
private const val LOCAL_LIBRARY_DIRECTORY = "libraries"

// Folder to retrieve actual libraries from.
private const val GLOBAL_LIBRARY_DIRECTORY = "../quarkdown-libs/src/main/resources"

// Default execution options.
val DEFAULT_OPTIONS =
    MutableContextOptions(
        enableAutomaticIdentifiers = false,
        enableLocationAwareness = false,
    )

/**
 * Executes a Quarkdown source.
 * @param source Quarkdown source to execute
 * @param options execution options
 * @param renderer function that provides the rendering components to use (defaults to HTML)
 * @param workingDirectory working directory to use for the execution, used for resolving relative paths and as the root for the file system
 * @param fileSystem file system to run the pipeline on; defaults to a disk file system rooted at [workingDirectory]
 * @param subdocumentGraph modifier of the subdocument graph before rendering
 * @param loadableLibraries file names to export as libraries from the `data/libraries` folder, and loadable by the user via `.include`
 * @param useDummyLibraryDirectory whether to use the dummy library directory for loading libraries instead of the one from the `libs` module
 * @param errorHandler error handler to use
 * @param enableMediaStorage whether the media storage system should be enabled.
 * If enabled, nodes that reference media (e.g. images) will instead reference the path to the media on the local storage
 * @param permissions the set of permissions granted to the pipeline
 * @param forbidFunctionOverwriting whether defining a function with an existing name should raise an error
 * @param subdocumentNaming the strategy used to determine subdocument output file names
 * @param previewMode whether to simulate preview mode, which suppresses certain resources from being generated
 * @param packageResolver host strategy that resolves package references
 * @param sourcePath path of the file [source] is the content of, if it is to be compiled as a file
 * @param outputResourceHook action run after the pipeline execution, with the output resource as a parameter
 * @param afterPostRenderingHook action run after post-rendering. Parameters are the pipeline context and the post-rendered result
 * @param afterTreeRewriteHook action run after the tree rewrite. Parameters are the pipeline context and the rewritten tree
 * @param afterRenderingHook action run after rendering. Parameters are the pipeline context and the rendered result
 */
fun execute(
    source: String,
    options: MutableContextOptions = DEFAULT_OPTIONS.copy(),
    renderer: (RendererFactory, Context) -> RenderingComponents = { rendererFactory, ctx -> rendererFactory.html(ctx) },
    workingDirectory: File = File(DATA_FOLDER),
    fileSystem: FileSystem? = null,
    subdocumentGraph: (VisitableOnceGraph<Subdocument>) -> VisitableOnceGraph<Subdocument> = { it },
    loadableLibraries: Set<String> = emptySet(),
    useDummyLibraryDirectory: Boolean = false,
    errorHandler: PipelineErrorHandler = StrictPipelineErrorHandler(),
    enableMediaStorage: Boolean = false,
    permissions: Set<Permission> = Permission.DEFAULT_SET,
    forbidFunctionOverwriting: Boolean = false,
    subdocumentNaming: SubdocumentOutputNaming = SubdocumentOutputNaming.FILE_NAME,
    previewMode: Boolean = false,
    packageResolver: PackageResolver = PackageResolver.Unsupported,
    sourcePath: String? = null,
    outputResourceHook: Context.(OutputResource?) -> Unit = {},
    afterPostRenderingHook: Context.(CharSequence) -> Unit = {},
    afterTreeRewriteHook: Context.(AstRoot) -> Unit = {},
    afterRenderingHook: Context.(CharSequence) -> Unit,
) {
    val context =
        MutableContext(
            QuarkdownFlavor,
            options = options,
            loadableLibraries =
                LibraryUtils.export(
                    loadableLibraries,
                    if (useDummyLibraryDirectory) {
                        File(DATA_FOLDER, LOCAL_LIBRARY_DIRECTORY)
                    } else {
                        File(GLOBAL_LIBRARY_DIRECTORY)
                    },
                ),
        )

    val hooks =
        PipelineHooks(
            afterTreeRewrite = {
                afterTreeRewriteHook(readOnlyContext, it)
            },
            afterTreeTraversal = {
                context.subdocumentGraph = subdocumentGraph(context.subdocumentGraph)
            },
            afterRendering = {
                afterRenderingHook(readOnlyContext, it)
            },
            afterPostRendering = {
                afterPostRenderingHook(readOnlyContext, it)
            },
        )

    val pipeline =
        Pipeline(
            context,
            PipelineOptions(
                errorHandler = errorHandler,
                fileSystem = fileSystem ?: DiskFileSystem(workingDirectory),
                enableMediaStorage = enableMediaStorage,
                permissions = permissions,
                subdocumentNaming = subdocumentNaming,
                forbidFunctionOverwriting = forbidFunctionOverwriting,
                isPreview = previewMode,
                packageResolver = packageResolver,
            ),
            libraries = setOf(Stdlib.library),
            renderer = renderer,
            hooks,
        )

    val resource = pipeline.execute(sourcePath?.let { Source.File(it, source) } ?: Source.Generated(source))
    outputResourceHook(context, resource)
}

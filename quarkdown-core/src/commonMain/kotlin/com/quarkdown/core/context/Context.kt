package com.quarkdown.core.context

import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.attributes.AstAttributes
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.options.ContextOptions
import com.quarkdown.core.context.subdocument.SubdocumentsData
import com.quarkdown.core.document.DocumentInfo
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.FileSystem
import com.quarkdown.core.flavor.MarkdownFlavor
import com.quarkdown.core.function.Function
import com.quarkdown.core.function.call.FunctionCall
import com.quarkdown.core.function.call.UncheckedFunctionCall
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.graph.Graph
import com.quarkdown.core.localization.Locale
import com.quarkdown.core.localization.LocaleNotSetException
import com.quarkdown.core.localization.LocalizationTables
import com.quarkdown.core.media.storage.ReadOnlyMediaStorage
import com.quarkdown.core.packages.PackageResolver
import com.quarkdown.core.permissions.PermissionHolder
import com.quarkdown.core.pipeline.Pipeline
import com.quarkdown.core.pipeline.error.PipelineErrorHandler
import com.quarkdown.core.source.SourceLocation
import com.quarkdown.core.source.SourceLocations

/**
 * Container of information about the current state of the pipeline, shared across the whole pipeline itself.
 */
interface Context : PermissionHolder {
    /**
     * The Markdown flavor in use.
     */
    val flavor: MarkdownFlavor

    /**
     * The pipeline this context is attached to, if it exists.
     * A context can have up to one attached pipeline.
     */
    val attachedPipeline: Pipeline?

    /**
     * Mutable information about the final document that is being created.
     */
    val documentInfo: DocumentInfo

    /**
     * Global properties that affect several behaviors
     * and that can be altered through function calls.
     */
    val options: ContextOptions

    /**
     * Information about the node tree that is being processed by the [attachedPipeline].
     */
    val attributes: AstAttributes

    /**
     * The functions this context can call: the libraries loaded in it, on top of those it inherits.
     * @see getFunctionByName
     */
    val functionScope: FunctionScope

    /**
     * Dynamically scoped key-value bindings explicitly propagated down the call tree via `.provide` / `.context`.
     */
    val providedValues: ProvidedValues

    /**
     * Libraries loaded in this context's [functionScope], without those it inherits.
     */
    val libraries: List<Library>
        get() = functionScope.libraries

    /**
     * External libraries that can be loaded by the user into [functionScope].
     * These libraries are, for instance, fetched from the library directory (`--libs` option)
     * and can be loaded via the `.include {name}` function.
     */
    val loadableLibraries: Set<Library>

    /**
     * Tables that store key-value localization pairs for each supported locale.
     * Each table is identified by a unique name.
     * @see localize
     */
    val localizationTables: LocalizationTables

    /**
     * Media storage that contains all the media files that are referenced within the document.
     * For example, if an image node references a local image file "image.png",
     * the local file needs to be exported to the output directory in order for a browser to look it up.
     * This storage is used to keep track of all the media files that may need to be exported.
     * @see com.quarkdown.core.context.hooks.MediaStorerHook
     */
    val mediaStorage: ReadOnlyMediaStorage

    /**
     * The subdocument that is being processed by this context.
     * A subdocument can be the root one or another referenced by a link.
     */
    val subdocument: Subdocument

    /**
     * Data about all the subdocuments that are part of the document complex.
     * This data is shared across all contexts involved in the document complex,
     * regardless of the sandboxing level.
     * @see SubdocumentsData for more information
     */
    val sharedSubdocumentsData: SubdocumentsData<out Graph<Subdocument>>

    /**
     * The file system relative to this context
     * which can be used to access files starting from a certain working directory.
     */
    val fileSystem: FileSystem

    /**
     * Looks up a function by name.
     * @param name name of the function to look up, case-sensitive
     * @return the corresponding function, if it exists
     */
    fun getFunctionByName(name: String): Function<*>?

    /**
     * Whether a function with [name] has been wrapped via an `.extend` call visible from this context.
     * Used for optimization of [com.quarkdown.core.ast.attributes.primitive.PrimitiveFunctionBackedNode].
     */
    fun isFunctionExtended(name: String): Boolean

    /**
     * Whether any function has been wrapped via an `.extend` call visible from this context.
     * Used for optimization of [com.quarkdown.core.ast.attributes.primitive.PrimitiveFunctionBackedNode].
     */
    fun hasFunctionsExtended(): Boolean

    /**
     * @param call function call node to get a function call from
     * @return a new function call that [call] references to, with [call]'s arguments,
     * or `null` if [call] references to an unknown function
     */
    fun resolve(call: FunctionCallNode): FunctionCall<*>?

    /**
     * @param call function call node to get a function call from
     * @return an [UncheckedFunctionCall] that wraps the referenced function call if it has been resolved.
     * Calling `execute()` on an [UncheckedFunctionCall] whose function isn't resolved throws an exception
     * @see UncheckedFunctionCall
     * @see resolve
     */
    fun resolveUnchecked(call: FunctionCallNode): UncheckedFunctionCall<*>

    /**
     * Generates a new UUID via [ContextOptions.uuidSupplier].
     * @return a new UUID as a string
     */
    fun newUuid(): String = options.uuidSupplier()

    /**
     * Localizes a string to this context's language (the locale set in [documentInfo]) by looking up a key in a localization table.
     * @param tableName name of the localization table, which must exist within [localizationTables]
     * @param key localization key to look up within the table
     * @param locale the locale to use for localization, defaulting to the one set in [documentInfo], if any
     * @return the localized string corresponding to the key in the table, if there is any
     * @throws com.quarkdown.core.localization.LocaleNotSetException if [locale] is not explicitly set and a locale is not set within [documentInfo]
     * @throws com.quarkdown.core.localization.LocalizationTableNotFoundException if the table does not exist
     * @throws com.quarkdown.core.localization.LocalizationKeyNotFoundException if the locale does not exist in the table
     * @throws com.quarkdown.core.localization.LocalizationKeyNotFoundException if the key does not exist in the table entry for the locale
     * @see localizationTables
     */
    fun localize(
        tableName: String,
        key: String,
        locale: Locale = documentInfo.locale ?: throw LocaleNotSetException(),
    ): String

    /**
     * @param fileSystem file system to use in the forked scope, defaulting to this context's [fileSystem]
     * @param functionScope function scope of the forked context
     * @return a new scope context, forked from this context, that shares several base properties
     */
    fun fork(
        fileSystem: FileSystem = this.fileSystem,
        functionScope: FunctionScope = FunctionScope(this.functionScope),
    ): ScopeContext
}

/**
 * The error handler of the attached pipeline, if it exists.
 */
val Context.errorHandler: PipelineErrorHandler?
    get() = attachedPipeline?.options?.errorHandler

/**
 * @param node node to locate
 * @return where [node] was written and which function calls led to it being parsed, or `null` if it has no location
 * @see SourceLocations
 */
fun Context.locationOf(node: Node): SourceLocation? = attributes.sourceLocations[node]

/**
 * The package resolver of the attached pipeline, or [PackageResolver.Unsupported] if no pipeline is attached.
 */
val Context.packageResolver: PackageResolver
    get() = attachedPipeline?.options?.packageResolver ?: PackageResolver.Unsupported

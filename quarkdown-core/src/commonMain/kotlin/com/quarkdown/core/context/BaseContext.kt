package com.quarkdown.core.context

import com.quarkdown.core.ast.attributes.AstAttributes
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.options.ContextOptions
import com.quarkdown.core.context.options.MutableContextOptions
import com.quarkdown.core.context.subdocument.SubdocumentsData
import com.quarkdown.core.document.DocumentInfo
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.FileSystem
import com.quarkdown.core.filesystem.RootGranularity
import com.quarkdown.core.filesystem.defaultFileSystem
import com.quarkdown.core.filesystem.getRootFileSystem
import com.quarkdown.core.flavor.MarkdownFlavor
import com.quarkdown.core.function.Function
import com.quarkdown.core.function.call.FunctionCall
import com.quarkdown.core.function.call.UncheckedFunctionCall
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.graph.DirectedGraph
import com.quarkdown.core.graph.VisitableOnceGraph
import com.quarkdown.core.graph.visitableOnce
import com.quarkdown.core.localization.Locale
import com.quarkdown.core.localization.LocalizationKeyNotFoundException
import com.quarkdown.core.localization.LocalizationLocaleNotFoundException
import com.quarkdown.core.localization.LocalizationTable
import com.quarkdown.core.localization.LocalizationTableNotFoundException
import com.quarkdown.core.media.storage.MutableMediaStorage
import com.quarkdown.core.media.storage.ReadOnlyMediaStorage
import com.quarkdown.core.permissions.Permission
import com.quarkdown.core.pipeline.Pipeline

/**
 * An immutable [Context] implementation.
 * This might be used in tests as a toy context, but in a concrete execution, its mutable subclass [MutableContext] is used.
 * @param attributes attributes of the node tree, produced by the parsing stage
 * @param flavor Markdown flavor used for this pipeline. It specifies how to produce the needed components
 * @param libraries libraries to load in [functionScope]
 * @param subdocument the subdocument this context is processing
 * @param functionScope the functions this context can call
 */
open class BaseContext(
    override val attributes: AstAttributes,
    override val flavor: MarkdownFlavor,
    libraries: List<Library> = emptyList(),
    override val subdocument: Subdocument = Subdocument.Root,
    override val functionScope: FunctionScope = FunctionScope(),
    override val providedValues: ProvidedValues = ProvidedValues(),
) : Context {
    init {
        libraries.forEach(functionScope::add)
    }

    override val attachedPipeline: Pipeline? = null

    override val documentInfo = DocumentInfo()

    override val options: ContextOptions = MutableContextOptions()

    override val loadableLibraries = emptySet<Library>()

    override val localizationTables = emptyMap<String, LocalizationTable>()

    override val mediaStorage: ReadOnlyMediaStorage by lazy {
        MutableMediaStorage(options, permissionHolder = this)
    }

    override val sharedSubdocumentsData: SubdocumentsData<VisitableOnceGraph<Subdocument>> =
        SubdocumentsData(
            graph = DirectedGraph<Subdocument>().visitableOnce,
            withContexts = mapOf(subdocument to this),
        )

    override val fileSystem: FileSystem by lazy {
        val base = attachedPipeline?.options?.fileSystem ?: defaultFileSystem()
        val workingDirectory =
            (subdocument as? Subdocument.Resource)?.workingDirectory
                ?: base.workingDirectory
        base.reroot(workingDirectory)
    }

    override val permissions: Set<Permission> by lazy {
        attachedPipeline?.options?.permissions.orEmpty()
    }

    override val rootFileSystem: FileSystem? by lazy {
        this.getRootFileSystem(granularity = RootGranularity.PROJECT)
    }

    override fun getFunctionByName(name: String): Function<*>? = functionScope.find(name)

    override fun isFunctionExtended(name: String): Boolean = false

    override fun hasFunctionsExtended(): Boolean = false

    override fun resolve(call: FunctionCallNode): FunctionCall<*>? {
        val function = getFunctionByName(call.name)

        return function?.let {
            FunctionCall(
                it,
                call.arguments,
                context = this,
                sourceNode = call,
            )
        }
    }

    override fun resolveUnchecked(call: FunctionCallNode): UncheckedFunctionCall<*> = UncheckedFunctionCall(call.name) { resolve(call) }

    override fun localize(
        tableName: String,
        key: String,
        locale: Locale,
    ): String {
        val table = localizationTables[tableName] ?: throw LocalizationTableNotFoundException(tableName)
        val entries = table[locale] ?: throw LocalizationLocaleNotFoundException(tableName, locale)
        return entries[key.lowercase()] ?: entries[key]
            ?: throw LocalizationKeyNotFoundException(tableName, locale, key)
    }

    override fun fork(
        fileSystem: FileSystem,
        functionScope: FunctionScope,
    ): ScopeContext = throw UnsupportedOperationException("Forking is not supported in BaseContext")
}

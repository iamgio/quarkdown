package com.quarkdown.core.context

import com.quarkdown.core.ast.attributes.MutableAstAttributes
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.options.MutableContextOptions
import com.quarkdown.core.document.DocumentInfo
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.FileSystem
import com.quarkdown.core.flavor.MarkdownFlavor
import com.quarkdown.core.flavor.quarkdown.QuarkdownFlavor
import com.quarkdown.core.function.call.FunctionCall
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.function.library.LibraryRegistrant
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.localization.MutableLocalizationTables
import com.quarkdown.core.media.storage.MutableMediaStorage
import com.quarkdown.core.pipeline.Pipeline

/**
 * A mutable [Context] implementation, which allows registering new data to be looked up later.
 * @param flavor Markdown flavor used for this pipeline. It specifies how to produce the needed components
 * @param libraries libraries to load in [functionScope]
 * @param attributes attributes of the node tree, which can be manipulated on demand
 * @param subdocument the subdocument this context is processing
 */
open class MutableContext(
    flavor: MarkdownFlavor = QuarkdownFlavor,
    libraries: List<Library> = emptyList(),
    loadableLibraries: Set<Library> = emptySet(),
    subdocument: Subdocument = Subdocument.Root,
    override val attributes: MutableAstAttributes = MutableAstAttributes(),
    override val options: MutableContextOptions = MutableContextOptions(),
    functionScope: FunctionScope = FunctionScope(),
    providedValues: ProvidedValues = ProvidedValues(),
) : BaseContext(attributes, flavor, libraries, subdocument, functionScope, providedValues),
    AutoCloseable {
    override var documentInfo: DocumentInfo = super.documentInfo

    override val loadableLibraries: MutableSet<Library> = (super.loadableLibraries + loadableLibraries).toMutableSet()

    override val localizationTables: MutableLocalizationTables = super.localizationTables.toMutableMap()

    override val mediaStorage: MutableMediaStorage
        get() = super.mediaStorage as MutableMediaStorage

    override var sharedSubdocumentsData = super.sharedSubdocumentsData

    /**
     * The pipeline this context is opened for, if any.
     * @throws IllegalStateException on set, if a different pipeline is already attached
     * @see open
     * @see close
     */
    override var attachedPipeline: Pipeline? = null
        protected set(value) {
            check(value == null || field == null || field === value) { "Context already has an attached pipeline." }
            field = value
        }

    // Prevents function calls from being enqueued.
    private var lockFunctionCallEnqueuing = false

    private val extendedFunctionNames: MutableSet<String> = mutableSetOf()

    override fun isFunctionExtended(name: String): Boolean = name in extendedFunctionNames

    override fun hasFunctionsExtended(): Boolean = extendedFunctionNames.isNotEmpty()

    /**
     * Marks [name] as extended in this context.
     * Used for optimization of [com.quarkdown.core.ast.attributes.primitive.PrimitiveFunctionBackedNode], so it can know whether to short-circuit or not.
     */
    open fun markFunctionAsExtended(name: String) {
        extendedFunctionNames += name
    }

    /**
     * Enqueues a new [FunctionCallNode], which is executed in the next stage of the pipeline.
     * Nothing happens if enqueuing is locked via [lockFunctionCallEnqueuing].
     * @param functionCall function call to register
     */
    open fun register(functionCall: FunctionCallNode) {
        if (!lockFunctionCallEnqueuing) {
            attributes.functionCalls += functionCall
        }
    }

    // This override makes sure the same function call is dequeued from the execution queue
    // after its execution is completed, so that it won't be accidentally executed again.
    // A double execution may happen if it's in the execution queue AND another function evaluates it.
    override fun resolve(call: FunctionCallNode): FunctionCall<*>? =
        super.resolve(call)?.also {
            it.onComplete = { attributes.functionCalls.remove(call) }
        }

    override fun fork(
        fileSystem: FileSystem,
        functionScope: FunctionScope,
    ): ScopeContext = ScopeContext(parent = this, fileSystem = fileSystem, functionScope = functionScope)

    /**
     * Registers a library in the context, regardless of whether it appears in [loadableLibraries].
     * The library is added to [functionScope] and its [Library.onLoad] action, if any, is executed.
     * @param library library to register
     * @return the value returned by the library's [Library.onLoad] action if it exists
     */
    fun loadLibrary(library: Library): OutputValue<*>? = LibraryRegistrant(this).register(library)

    /**
     * Loads a loadable library by name and registers it in the context.
     * After a successful load, the library is added to [functionScope], with its [Library.onLoad] action executed.
     * @param name name of the library to load, case-sensitive
     * @return the loaded library, if it exists, paired with the value returned by its [Library.onLoad] action if it exists
     */
    fun loadLibrary(name: String): Pair<Library, OutputValue<*>?>? =
        loadableLibraries.find { it.name == name }?.let { library ->
            library to loadLibrary(library)
        }

    /**
     * Returns a copy of the queue containing registered function calls and clears the original one.
     * @return all the registered function call nodes until now
     */
    fun dequeueAllFunctionCalls(): List<FunctionCallNode> =
        attributes.functionCalls.toList().also {
            attributes.functionCalls.clear()
        }

    /**
     * Temporarily drains the function call execution queue, runs [block] on a clean queue,
     * and restores the previously queued calls afterward.
     * @param block action to execute with an isolated function call queue
     * @return the result of [block]
     */
    inline fun <T> withIsolatedFunctionCallQueue(block: () -> T): T {
        val pendingCalls = dequeueAllFunctionCalls()
        return try {
            block()
        } finally {
            pendingCalls.forEach(::register)
        }
    }

    /**
     * Performs an action locking the enqueuing of function calls.
     * This causes [register] to do nothing until the action is completed.
     * Any function call enqueued during the action is discarded and won't be expanded by the pipeline.
     * @param block action to perform
     * @return the result of the action
     */
    fun <T> lockFunctionCallEnqueuing(block: MutableContext.() -> T): T {
        lockFunctionCallEnqueuing = true
        return block().also { lockFunctionCallEnqueuing = false }
    }

    /**
     * Opens this context for [pipeline], which becomes its [attachedPipeline].
     * Opening again for the same pipeline is a no-op.
     * @param pipeline pipeline to run on this context
     * @throws IllegalStateException if a different pipeline is already attached
     */
    fun open(pipeline: Pipeline) {
        attachedPipeline = pipeline
    }

    /**
     * Detaches the pipeline of this context and of every subdocument context that shares its data.
     * A context can be opened again afterward.
     */
    override fun close() {
        sharedSubdocumentsData.withContexts.values
            .filterIsInstance<MutableContext>()
            .forEach { it.attachedPipeline = null }
        attachedPipeline = null
    }
}

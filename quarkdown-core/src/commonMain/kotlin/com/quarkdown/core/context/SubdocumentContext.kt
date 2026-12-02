package com.quarkdown.core.context

import com.quarkdown.core.ast.attributes.MutableAstAttributes
import com.quarkdown.core.document.DocumentInfo
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.FileSystem
import com.quarkdown.core.function.Function
import com.quarkdown.core.pipeline.Pipeline

/**
 * A context that is the result of a fork from an original parent [Context].
 * All properties are inherited from it, but not all, such as libraries, are shared mutably.
 *
 * This is mainly designed to be forked for subdocuments, where a new context is needed to process them.
 * Each subdocument context shares most properties with its parent context, but maintains its own state for certain aspects like document info.
 * Source locations are shared, so that nodes parsed by a subdocument can be located from the parent, too.
 *
 * [ScopeContext] inherits from this class, and shares the parent's document info instead.
 *
 * @param parent context this scope was forked from
 * @param subdocument the subdocument this context is processing
 * @param _fileSystem file system to use in this context. Overrides the attached pipeline's file system if provided
 */
open class SubdocumentContext(
    override val parent: MutableContext,
    subdocument: Subdocument,
    private val _fileSystem: FileSystem? = null,
) : MutableContext(
        flavor = parent.flavor,
        libraries = emptyList(),
        subdocument = subdocument,
        attributes = MutableAstAttributes(sourceLocations = parent.attributes.sourceLocations),
    ),
    ChildContext<MutableContext> {
    override var attachedPipeline: Pipeline?
        get() = super.attachedPipeline ?: parent.attachedPipeline
        protected set(value) {
            super.attachedPipeline = value
        }

    // A subdocument inherits the parent's document info, but changes to it are local to this subdocument.
    override var documentInfo: DocumentInfo = parent.documentInfo

    override val options by parent::options
    override val loadableLibraries by parent::loadableLibraries
    override val localizationTables by parent::localizationTables
    override var sharedSubdocumentsData by parent::sharedSubdocumentsData

    /**
     * If a file system is provided during construction, it is used.
     * Otherwise, [BaseContext]'s implementation is used, which retrieves it from [attachedPipeline].
     */
    override val fileSystem: FileSystem
        get() = _fileSystem ?: super.fileSystem

    /**
     * If no matching function is found among this [SubdocumentContext]'s own [libraries],
     * [parent]'s libraries are scanned.
     * @see Context.getFunctionByName
     */
    override fun getFunctionByName(name: String): Function<*>? = super.getFunctionByName(name) ?: parent.getFunctionByName(name)

    /**
     * A subdocument inherits the parent's `.extend` registrations, but new ones declared inside it
     * stay local and don't propagate back to the main document's context.
     */
    override fun isFunctionExtended(name: String): Boolean = super.isFunctionExtended(name) || parent.isFunctionExtended(name)

    override fun hasFunctionsExtended(): Boolean = super.hasFunctionsExtended() || parent.hasFunctionsExtended()

    /**
     * Detaches only this context's own pipeline.
     */
    override fun close() {
        attachedPipeline = null
    }
}

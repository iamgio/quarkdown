package com.quarkdown.core.context

import com.quarkdown.core.filesystem.FileSystem

/**
 * A context that is the result of a fork from an original parent [Context].
 * All properties are inherited from it, but not all, such as libraries, are shared mutably.
 * @param parent parent context this scope was forked from
 * @param fileSystem file system to use in this context. Overrides the attached pipeline's file system if provided
 * @param functionScope function scope of this context
 * @see SubdocumentContext to see what's inherited from the parent context
 */
open class ScopeContext(
    parent: MutableContext,
    fileSystem: FileSystem = parent.fileSystem,
    functionScope: FunctionScope = FunctionScope(parent.functionScope),
) : SubdocumentContext(
        parent = parent,
        subdocument = parent.subdocument,
        _fileSystem = fileSystem,
        functionScope = functionScope,
    ) {
    // A scope context shares the parent's document info.
    override var documentInfo by parent::documentInfo
    override val attributes by parent::attributes

    // Media registered in a scope is pushed to the parent's media storage.
    override val mediaStorage by parent::mediaStorage
}

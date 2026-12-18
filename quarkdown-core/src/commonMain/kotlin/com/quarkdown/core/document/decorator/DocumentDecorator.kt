package com.quarkdown.core.document.decorator

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context

/**
 * Transforms a document's [AstRoot] during [com.quarkdown.core.pipeline.stages.DocumentDecorationStage].
 *
 * Decorators may synthesize [FunctionCallNode]s and expand them through the supplied `expand` callback so they
 * go through the standard pipeline expander (error handling, permissions, and execution guards).
 */
fun interface DocumentDecorator {
    /**
     * @param root root AST of the document or subdocument
     * @param context context of the document or subdocument being processed
     * @param expand callback to expand any synthesized [FunctionCallNode]
     * @return the decorated root AST
     */
    fun decorate(
        root: AstRoot,
        context: Context,
        expand: (FunctionCallNode) -> Unit,
    ): AstRoot
}

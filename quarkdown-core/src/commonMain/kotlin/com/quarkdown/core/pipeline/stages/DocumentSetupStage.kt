package com.quarkdown.core.pipeline.stages

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.ancestors
import com.quarkdown.core.document.sub.Subdocument
import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.function.call.FunctionCallNodeExpander
import com.quarkdown.core.function.call.includeCall
import com.quarkdown.core.pipeline.stage.PipelineStage
import com.quarkdown.core.pipeline.stage.SharedPipelineData

private const val SANDBOX_SHARE = "share"
private const val SANDBOX_SUBDOCUMENT = "subdocument"

/**
 * Pipeline stage that automatically includes every `_setup.qd` file along the path from the project root
 * down to the current document's directory (outermost first), before the document's own function calls expand.
 *
 * - Each `_setup.qd` that has not already run in an ancestor document is included with the `share` sandbox
 *   so its declarations (functions, variables, metadata, extensions) are visible to the document and its children.
 * - Any `_setup.qd` that already ran in an ancestor document is included with the `subdocument` sandbox so its
 *   visual/layout output (e.g. page margins, CSS, HTML) is emitted without re-registering declarations or
 *   stacking `.extend` wrappers.
 */
object DocumentSetupStage : PipelineStage<AstRoot, AstRoot> {
    /**
     * File name of the optional setup file automatically included along the path from the project root.
     */
    const val SETUP_FILE_NAME = "_setup.qd"

    override val hook = null

    override fun process(
        input: AstRoot,
        data: SharedPipelineData,
    ): AstRoot {
        val context = data.context
        val setupFiles = resolveSetupFiles(context)
        if (setupFiles.isEmpty()) return input

        val includeCalls =
            setupFiles.map { setupFile ->
                includeCall(context, setupFile, sandbox = resolveSandboxMode(setupFile, context)) ?: return input
            }

        context.withIsolatedFunctionCallQueue {
            val expander = FunctionCallNodeExpander(context, data.pipeline.options.errorHandler)
            includeCalls.forEach(expander::expand)
        }
        return AstRoot(includeCalls + input.children)
    }

    /**
     * Resolves all `_setup.qd` files from the project root down to the current document's directory,
     * ordered outermost to innermost, excluding the current document itself (e.g. when analyzing an
     * unsaved `_setup.qd` buffer in the language server).
     */
    private fun resolveSetupFiles(context: MutableContext): List<FsEntry> {
        val rootFs = context.rootFileSystem ?: return emptyList()
        val root = rootFs.workingDirectory ?: return emptyList()
        val leaf = context.fileSystem.workingDirectory?.takeIf { it.isSubPathOf(root) } ?: root
        val currentFile = (context.subdocument as? Subdocument.Resource)?.path?.let(rootFs::resolve)?.canonical

        return generateSequence(leaf) { current ->
            current.parent?.takeIf { it.isSubPathOf(root) }
        }.map { it.resolve(SETUP_FILE_NAME) }
            .filter { it.isFile && it.canonical != currentFile }
            .toList()
            .asReversed()
    }

    private fun resolveSandboxMode(
        setupFile: FsEntry,
        context: MutableContext,
    ): String {
        val setupDir = setupFile.parent ?: return SANDBOX_SHARE
        val alreadyAppliedInAncestor =
            context.ancestors().any { ancestor ->
                ancestor.fileSystem.workingDirectory?.isSubPathOf(setupDir) == true
            }
        return if (alreadyAppliedInAncestor) SANDBOX_SUBDOCUMENT else SANDBOX_SHARE
    }
}

package com.quarkdown.core.function.call

import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context
import com.quarkdown.core.filesystem.FsEntry
import com.quarkdown.core.function.dsl.functionCallArguments

private const val INCLUDE_FUNCTION_NAME = "include"

/**
 * Creates a synthetic block [FunctionCallNode] invoking the stdlib `include` function for [file],
 * or `null` if `include` is not registered in [context] (e.g. minimal core-only pipelines).
 *
 * @param context context in which the call will be resolved
 * @param file file to include
 * @param sandbox optional sandbox mode argument (`share`, `scope`, `subdocument`)
 */
internal fun includeCall(
    context: Context,
    file: FsEntry,
    sandbox: String? = null,
): FunctionCallNode? {
    if (context.getFunctionByName(INCLUDE_FUNCTION_NAME) == null) return null
    return FunctionCallNode(
        context = context,
        name = INCLUDE_FUNCTION_NAME,
        arguments =
            functionCallArguments {
                arg("path", string(file.fullPath))
                if (sandbox != null) {
                    arg("sandbox", string(sandbox))
                }
            },
        isBlock = true,
    )
}

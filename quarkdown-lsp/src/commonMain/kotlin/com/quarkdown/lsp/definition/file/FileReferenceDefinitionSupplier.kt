package com.quarkdown.lsp.definition.file

import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.functionCalls
import com.quarkdown.lsp.definition.DefinitionSupplier
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.model.DefinitionLocation
import com.quarkdown.lsp.tokenizer.FunctionCall
import com.quarkdown.lsp.tokenizer.getAtSourceIndex
import com.quarkdown.lsp.util.ChainedFunctionCall
import com.quarkdown.lsp.util.getArgumentAtSourceIndex
import com.quarkdown.lsp.util.getChainedCallAtSourceIndex
import com.quarkdown.lsp.util.getLine
import com.quarkdown.lsp.util.isArgumentFor
import com.quarkdown.lsp.util.toOffset

private const val INCLUDE_FUNCTION = "include"
private const val INCLUDE_ALL_FUNCTION = "includeall"
private const val PATH_PARAMETER = "path"

private val FILE_PATH_FUNCTIONS = setOf(INCLUDE_FUNCTION, "subdocument", "read", "csv")
private val LIST_ITEM_PATTERN = Regex("^\\s*[-*+]\\s+(.+?)\\s*$")

/**
 * Resolves go-to-definition targets for file and package references in function call arguments,
 * including `.include`, `.includeall`, `.subdocument`, `.read`, and `.csv`.
 */
class FileReferenceDefinitionSupplier : DefinitionSupplier {
    override fun getDefinitions(
        position: CursorPosition,
        document: TextDocument,
    ): List<DefinitionLocation> {
        val analysis = document.analysis ?: return emptyList()
        val index = position.toOffset(document.text)
        if (index < 0) return emptyList()

        val call = document.functionCalls.getAtSourceIndex(index) ?: return emptyList()
        val chained = call.getChainedCallAtSourceIndex(index)

        val (reference, allowPackages) =
            extractReference(chained, call, index, position, document.text)
                ?: return emptyList()

        val location =
            FileReferenceResolver.resolve(reference, analysis.context, allowPackages)
                ?: return emptyList()

        return listOf(location)
    }

    private fun extractReference(
        chained: ChainedFunctionCall,
        call: FunctionCall,
        index: Int,
        position: CursorPosition,
        text: String,
    ): Pair<String, Boolean>? {
        val name = chained.call.name

        if (name in FILE_PATH_FUNCTIONS) {
            val argument = call.getArgumentAtSourceIndex(index) ?: return null
            if (!chained.isArgumentFor(argument, parameterName = PATH_PARAMETER, position = 0)) return null
            return argument.value.text to (name == INCLUDE_FUNCTION)
        }

        if (name == INCLUDE_ALL_FUNCTION) {
            val body = chained.call.bodyArgument ?: return null
            if (index !in body.range) return null
            val line = text.getLine(position.line) ?: return null
            val item = LIST_ITEM_PATTERN.matchEntire(line)?.groupValues?.get(1) ?: return null
            return item to true
        }

        return null
    }
}

package com.quarkdown.lsp.definition.function

import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.lsp.TextDocument
import com.quarkdown.lsp.cache.functionCalls
import com.quarkdown.lsp.definition.DefinitionSupplier
import com.quarkdown.lsp.model.CursorPosition
import com.quarkdown.lsp.model.DefinitionLocation
import com.quarkdown.lsp.tokenizer.FunctionCall
import com.quarkdown.lsp.tokenizer.FunctionCallToken
import com.quarkdown.lsp.tokenizer.getAtSourceIndex
import com.quarkdown.lsp.tokenizer.getTokenAtSourceIndex
import com.quarkdown.lsp.util.getArgumentAtSourceIndex
import com.quarkdown.lsp.util.getChainedCallAtSourceIndex
import com.quarkdown.lsp.util.isArgumentFor
import com.quarkdown.lsp.util.toOffset

private const val EXTEND_FUNCTION_NAME = "extend"
private const val EXTEND_TARGET_PARAMETER_NAME = "name"

/**
 * Resolves go-to-definition targets for user-defined functions, variables, lambda parameters,
 * `.super` bindings inside `.extend`, and the target function named in `.extend {target}`.
 */
class FunctionDefinitionSupplier : DefinitionSupplier {
    override fun getDefinitions(
        position: CursorPosition,
        document: TextDocument,
    ): List<DefinitionLocation> {
        val analysis = document.analysis ?: return emptyList()
        val index = position.toOffset(document.text)
        if (index < 0) return emptyList()

        val call = document.functionCalls.getAtSourceIndex(index) ?: return emptyList()

        val location =
            resolveFunctionNameToken(call, index, analysis)
                ?: resolveExtendTarget(call, index, analysis)
                ?: return emptyList()

        return listOf(location)
    }

    private fun resolveFunctionNameToken(
        call: FunctionCall,
        index: Int,
        analysis: DocumentAnalysis,
    ): DefinitionLocation? {
        val nameToken = call.getTokenAtSourceIndex(index, FunctionCallToken.Type.FUNCTION_NAME) ?: return null
        return resolveDeclaration(nameToken.lexeme, lookupOffset = nameToken.range.first, analysis)
    }

    private fun resolveExtendTarget(
        call: FunctionCall,
        index: Int,
        analysis: DocumentAnalysis,
    ): DefinitionLocation? {
        val chained = call.getChainedCallAtSourceIndex(index)
        if (chained.call.name != EXTEND_FUNCTION_NAME) return null

        val argument = call.getArgumentAtSourceIndex(index) ?: return null
        if (!chained.isArgumentFor(argument, parameterName = EXTEND_TARGET_PARAMETER_NAME, position = 0)) return null

        val targetName =
            argument.value.text
                .trim()
                .takeIf { it.isNotEmpty() }
                ?: return null
        // Look up at the start of `.extend` so the wrapper itself is excluded in favor of the earlier declaration.
        return resolveDeclaration(targetName, lookupOffset = call.range.first, analysis)
    }

    private fun resolveDeclaration(
        name: String,
        lookupOffset: Int,
        analysis: DocumentAnalysis,
    ): DefinitionLocation? {
        val declared =
            analysis
                .documentFunctionsAt(lookupOffset)
                .firstOrNull { it.function.name == name }
                ?: return null
        val declaredAt = declared.declaredAt ?: return null
        return DefinitionLocation.fromSourceLocation(declaredAt, analysis)
    }
}

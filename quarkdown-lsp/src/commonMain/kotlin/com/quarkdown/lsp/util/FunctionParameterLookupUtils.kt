package com.quarkdown.lsp.util

import com.quarkdown.core.parser.walker.funcall.WalkedFunctionArgument
import com.quarkdown.core.parser.walker.funcall.WalkedFunctionCall
import com.quarkdown.lsp.tokenizer.FunctionCall
import com.quarkdown.lsp.tokenizer.FunctionCallToken
import com.quarkdown.quarkdoc.reader.DocsFunction
import com.quarkdown.quarkdoc.reader.DocsParameter

/**
 * A single call within a chain of function calls,
 * for example `func2` in `.func1 {a}::func2 {b}`.
 * A call that is not chained is a chain of one call.
 * @param call the walked call, holding only its own arguments
 * @param index the position of the call within its chain, `0` for the first one
 */
data class ChainedFunctionCall(
    val call: WalkedFunctionCall,
    val index: Int,
) {
    /**
     * The number of leading parameters that are filled by the chain rather than by explicit arguments:
     * every call after the first one implicitly receives the output of the previous call as its first argument.
     */
    val implicitParameterCount: Int
        get() = if (index > 0) 1 else 0
}

/**
 * Checks whether [argument] binds to the parameter named [parameterName] at 0-based [position]
 * in this chained call, either explicitly by name or positionally (accounting for chained implicit arguments).
 */
fun ChainedFunctionCall.isArgumentFor(
    argument: WalkedFunctionArgument,
    parameterName: String,
    position: Int,
): Boolean {
    if (argument.name != null) return argument.name == parameterName
    val expectedIndex = position - implicitParameterCount
    if (expectedIndex < 0) return false
    val preceding = call.arguments.take(expectedIndex)
    return preceding.none { it.name != null } && call.arguments.getOrNull(expectedIndex) === argument
}

/**
 * Finds the call of the chain that the given source index belongs to,
 * which is the one whose name is the last one appearing at or before the index.
 * If the call is not chained, the call itself is returned.
 * @param index the source index to look up
 * @return the call of the chain at the given index
 */
fun FunctionCall.getChainedCallAtSourceIndex(index: Int): ChainedFunctionCall {
    val position =
        tokens
            .count { it.type == FunctionCallToken.Type.FUNCTION_NAME && it.range.first <= index }
            .minus(1)
            .coerceAtLeast(0)

    return generateSequence(parserResult.value) { it.next }
        .take(position + 1)
        .withIndex()
        .last()
        .let { (chainIndex, call) -> ChainedFunctionCall(call, chainIndex) }
}

/**
 * Finds the argument at the given source index in this function call,
 * within the call of the chain the index belongs to.
 * Note that, by design, the range is between the argument's delimiters, excluding the parameter name if any.
 * @param index the source index where the argument appears
 * @return the argument at the given index, if any
 */
fun FunctionCall.getArgumentAtSourceIndex(index: Int): WalkedFunctionArgument? =
    getChainedCallAtSourceIndex(index)
        .call.arguments
        .find { index in it.range }

/**
 * Finds the parameter corresponding to the argument at the given source index in this function call.
 * The argument can be either named or positional, and the lookup happens against the provided function documentation.
 * In chained calls, positional arguments skip the parameters filled by the chain.
 * @param function the documented function whose parameters are to be searched
 * @param index the source index where the argument appears
 * @return the parameter corresponding to the argument, if any
 */
fun FunctionCall.getParameterAtSourceIndex(
    function: DocsFunction,
    index: Int,
): DocsParameter? {
    val parameters = function.parameters.takeIf { it.isNotEmpty() } ?: return null
    val argument: WalkedFunctionArgument = this.getArgumentAtSourceIndex(index) ?: return null

    // The parameter whose value being completed, either named or positional.
    return getParameterByName(argument.name, parameters)
        ?: getParameterByPosition(getChainedCallAtSourceIndex(index), argument, parameters)
}

/**
 * Finds a parameter by its name.
 * @param name the name of the parameter to find
 * @param parameters the list of parameters to search in
 * @return the parameter with the given name, if any
 */
private fun getParameterByName(
    name: String?,
    parameters: List<DocsParameter>,
): DocsParameter? =
    name?.let { paramName ->
        parameters.find { it.name == paramName }
    }

/**
 * Returns the parameter reserved for this call's indented body argument, if a body argument is present.
 * Mirrors `RegularArgumentsBinder.match`: an explicit `@Body` parameter is reserved first,
 * falling back to the last available parameter.
 */
private fun ChainedFunctionCall.reservedBodyParameter(available: List<DocsParameter>): DocsParameter? =
    if (call.bodyArgument != null) {
        available.firstOrNull { it.isLikelyBody } ?: available.lastOrNull()
    } else {
        null
    }

/**
 * Parameters available for binding inline arguments of this call, excluding parameters
 * already filled by the chain and the parameter reserved for an indented body argument (if present).
 */
fun ChainedFunctionCall.bindableParameters(parameters: List<DocsParameter>): List<DocsParameter> {
    val available = parameters.drop(implicitParameterCount)
    val bodyParam = reservedBodyParameter(available) ?: return available
    return available.filter { it !== bodyParam }
}

/**
 * Parameters already bound by this call's explicit arguments (named, positional, and indented body).
 */
fun ChainedFunctionCall.boundParameters(parameters: List<DocsParameter>): Set<DocsParameter> {
    val available = parameters.drop(implicitParameterCount)
    val bodyParam = reservedBodyParameter(available)
    val bindable = if (bodyParam != null) available.filter { it !== bodyParam } else available
    val byName = available.associateBy { it.name }

    val bound = mutableSetOf<DocsParameter>()
    bodyParam?.let(bound::add)

    var seenNamed = false
    for ((index, arg) in call.arguments.withIndex()) {
        if (arg.name != null) {
            seenNamed = true
            byName[arg.name]?.let(bound::add)
        } else if (!seenNamed) {
            bindable.getOrNull(index)?.let(bound::add)
        }
    }

    return bound
}

/**
 * Finds a parameter by the position of its corresponding argument in the function call.
 * Note that all arguments before the target argument must be positional as well.
 * If a named argument appears before the target argument, `null` is returned.
 * @param chained the call of the chain containing the argument
 * @param argument the argument whose parameter to find
 * @param parameters the list of parameters to search in
 * @return the parameter corresponding to the argument's position, if any
 */
private fun getParameterByPosition(
    chained: ChainedFunctionCall,
    argument: WalkedFunctionArgument,
    parameters: List<DocsParameter>,
): DocsParameter? {
    val bindable = chained.bindableParameters(parameters)
    for ((index, arg) in chained.call.arguments.withIndex()) {
        // A positional argument must appear before any named one.
        if (arg.name != null) return null
        // Match by position.
        if (arg == argument) return bindable.getOrNull(index)
    }
    return null
}

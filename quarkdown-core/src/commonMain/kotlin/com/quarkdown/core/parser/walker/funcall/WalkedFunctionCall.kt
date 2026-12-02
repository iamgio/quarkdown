package com.quarkdown.core.parser.walker.funcall

import com.quarkdown.core.function.call.FunctionCall
import com.quarkdown.core.parser.BlockTokenParser
import com.quarkdown.core.source.SourceInput

/**
 * Structured data produced by [FunctionCallWalkerParser] which represents a function call.
 * This syntax-only information will later be converted to a [FunctionCall] by [BlockTokenParser]
 * by injecting further context-aware information.
 * @param name the name of the function
 * @param arguments the function's arguments
 * @param bodyArgument the function's body argument, if any
 * @param next the next function call in the chain, if any
 */
data class WalkedFunctionCall(
    val name: String,
    val arguments: List<WalkedFunctionArgument>,
    val bodyArgument: WalkedFunctionArgument?,
    var next: WalkedFunctionCall? = null,
)

/**
 * Structured data produced by [FunctionCallWalkerParser] which represents a function call argument.
 * @param name the name of the argument, if the argument is named
 * @param value the value of the argument, read in place from the walked input
 * @param range the position of the argument (including delimiters) in the walked input
 */
data class WalkedFunctionArgument(
    val name: String?,
    val value: SourceInput,
    val range: IntRange,
)

/**
 * @return the last function call in the chain of this [WalkedFunctionCall].
 * If this call is not chained, it returns itself.
 */
val WalkedFunctionCall.lastChainedCall: WalkedFunctionCall
    get() = generateSequence(this) { it.next }.last()

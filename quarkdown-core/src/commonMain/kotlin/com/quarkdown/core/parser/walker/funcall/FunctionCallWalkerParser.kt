package com.quarkdown.core.parser.walker.funcall

import com.quarkdown.core.parser.walker.PlainWalkerPositions
import com.quarkdown.core.parser.walker.WalkerParser
import com.quarkdown.core.parser.walker.WalkerPositions

/**
 * Parser that walks through a function call and produces a [WalkedFunctionCall].
 * @param allowsBody whether the function call allows an indented body argument
 * @see FunctionCallGrammar
 * @see WalkedFunctionCall
 * @see WalkerParser
 */
class FunctionCallWalkerParser internal constructor(
    source: CharSequence,
    allowsBody: Boolean,
    positions: WalkerPositions,
) : WalkerParser<WalkedFunctionCall>(
        source,
        FunctionCallGrammar(allowsBody, positions),
    ) {
    /**
     * Walks plain text, which is not part of any source: argument values are inputs of their own.
     * @param source the text to walk
     * @param allowsBody whether a body argument may be walked
     */
    constructor(source: CharSequence, allowsBody: Boolean) : this(source, allowsBody, PlainWalkerPositions(source))
}

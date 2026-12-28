package com.quarkdown.core.parser.walker.lambda

import com.github.h0tk3y.betterParse.grammar.parseToEnd
import com.github.h0tk3y.betterParse.parser.ParseException
import com.quarkdown.core.parser.walker.WalkerInputAdapter
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.SourceLocation
import com.quarkdown.core.source.slice
import com.quarkdown.core.source.trimStart

/**
 * Parses a raw lambda string into a [ParsedLambda].
 *
 * If the input matches the lambda grammar (`param1 param2?: body`),
 * the parameters and body are extracted accordingly.
 * Otherwise, the entire input is treated as the body with no parameters.
 *
 * @see LambdaGrammar
 */
object LambdaParser {
    /**
     * @param raw lambda to parse, read in place
     * @param expandedFrom enclosing function call location that produced [raw], if any
     * @return parsed lambda with parameters, body, and per-parameter locations read in place from [raw]
     */
    fun parse(
        raw: SourceInput,
        expandedFrom: SourceLocation? = null,
    ): ParsedLambda {
        val adapter = WalkerInputAdapter(raw, raw.start)
        val header =
            try {
                LambdaGrammar().parseToEnd(adapter.text.toString())
            } catch (_: ParseException) {
                // No valid header: the entire input is the body, with no parameters.
                return ParsedLambda(parameters = emptyList(), body = raw)
            }
        val body = header.body?.let(adapter::toInput)?.trimStart() ?: raw.slice(raw.end, raw.end)
        val parameterLocations =
            header.parameters.associate { (parameter, nameRange) ->
                val input = adapter.toInput(nameRange)
                parameter.name to SourceLocation(input, input.start, input.end, expandedFrom)
            }
        return ParsedLambda(
            parameters = header.parameters.map { it.parameter },
            body = body,
            parameterLocations = parameterLocations,
        )
    }

    /**
     * @param raw lambda to parse, which is not part of any source
     * @return parsed lambda with parameters and body
     */
    fun parse(raw: String): ParsedLambda = parse(SourceInput.of(raw))
}

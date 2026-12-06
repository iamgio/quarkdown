package com.quarkdown.core.pipeline.analysis

import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context
import com.quarkdown.core.function.FunctionParameter
import com.quarkdown.core.function.ParameterType
import com.quarkdown.core.function.call.FunctionCall
import com.quarkdown.core.function.call.FunctionCallArgument
import com.quarkdown.core.function.call.binding.RegularArgumentsBinder
import com.quarkdown.core.function.call.sourceInput
import com.quarkdown.core.function.error.InvalidFunctionCallException
import com.quarkdown.core.function.filterBindable
import com.quarkdown.core.function.value.factory.ValueFactory
import com.quarkdown.core.parser.parseLocatedCalls
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput

/**
 * Resolves the lexical [Context] active at a given offset of an analyzed [Source].
 *
 * Resolution combines two layers:
 * 1. **Recorded scopes** ([com.quarkdown.core.source.SourceScopes]): scopes captured directly during expansion
 *    when lambdas ran or declared implicit bindings (e.g. `.function` parameters, `.extend`'s `.super`).
 * 2. **Static descent**: when [offset] falls inside unexecuted code (a declared-only scope, or an untaken branch
 *    such as `.if {no}`), the body is parsed in isolation without side effects and lambdas are forked statically.
 */
internal class LexicalScopeResolver(
    private val source: Source,
    private val documentContext: Context,
) {
    private val executedCalls = LocatedCalls.ranIn(source, documentContext)
    private val recordedScopes = documentContext.attributes.sourceScopes

    /**
     * @return the compiler [Context] active at [offset] in [source]
     */
    fun contextAt(offset: Int): Context {
        val scope = recordedScopes.innermostAt(source, offset)
        if (scope != null && !scope.isExecuted) {
            return descendStatic(scope.body, scope.context, offset)
        }

        val baseContext = scope?.context ?: documentContext
        val callsInScope = if (scope != null) executedCalls.within(scope.region) else executedCalls
        val call = callsInScope.innermostAt(offset) ?: return baseContext
        val argument = call.argumentAt(offset) ?: return call.node.context

        val code = argument.sourceInput ?: return call.node.context
        val (nextContext, nextBody) = enterArgument(call.node, argument, code, call.node.context)
        return descendStatic(nextBody, nextContext, offset)
    }

    private tailrec fun descendStatic(
        code: SourceInput,
        context: Context,
        offset: Int,
    ): Context {
        val inner = LocatedCalls.of(context.parseLocatedCalls(code)).innermostAt(offset) ?: return context
        val argument = inner.argumentAt(offset) ?: return inner.node.context
        val argCode = argument.sourceInput ?: return inner.node.context
        val (nextContext, nextBody) = enterArgument(inner.node, argument, argCode, inner.node.context)
        return descendStatic(nextBody, nextContext, offset)
    }

    private fun enterArgument(
        call: FunctionCallNode,
        argument: FunctionCallArgument,
        code: SourceInput,
        context: Context,
    ): Pair<Context, SourceInput> {
        val parameter = context.resolve(call)?.parameterOf(argument)
        if (parameter?.type != ParameterType.LambdaBlock) return context to code

        val lambda = ValueFactory.lambda(code, context).unwrappedValue
        val forked = lambda.fork()
        return forked to (lambda.source?.body ?: code)
    }

    private fun FunctionCall<*>.parameterOf(argument: FunctionCallArgument): FunctionParameter? =
        try {
            RegularArgumentsBinder(this)
                .match(function.parameters.filterBindable())
                .firstOrNull { it.second === argument }
                ?.first
        } catch (_: InvalidFunctionCallException) {
            null
        }
}

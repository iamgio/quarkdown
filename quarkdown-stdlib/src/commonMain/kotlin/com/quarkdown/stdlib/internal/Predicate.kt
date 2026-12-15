package com.quarkdown.stdlib.internal

import com.quarkdown.core.context.Context
import com.quarkdown.core.function.value.BooleanValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.factory.ValueFactory

/**
 * Invokes a lambda as a predicate.
 * @param arguments arguments of the lambda action
 * @param callingContext optional calling context propagated to [Lambda.invoke]
 * @return whether the lambda evaluates to `true` for the given arguments
 * @throws IllegalArgumentException if the lambda does not produce a boolean
 */
internal fun Lambda.test(
    arguments: List<Value<*>>,
    callingContext: Context? = null,
): Boolean = invoke<Boolean, BooleanValue>(arguments, callingContext) { ValueFactory.boolean(it) }.unwrappedValue

/**
 * @see test
 */
internal fun Lambda.test(vararg arguments: Value<*>): Boolean = test(arguments.toList())

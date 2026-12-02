@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.function.reflect.annotation.LikelyChained
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.BooleanValue
import com.quarkdown.core.function.value.DynamicValue
import com.quarkdown.core.function.value.None
import com.quarkdown.core.function.value.NoneValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.test

/**
 * Represents the absence of a value.
 *
 * Several functions return `none` when there is no result,
 * such as [collectionFirst] on an empty collection.
 * It can be detected via [isNone], or replaced with a fallback via [otherwise].
 *
 * ```
 * .var {name} {.none}
 *
 * Hi, .name::otherwise {stranger}! <!-- Hi, stranger! -->
 * ```
 *
 * @return the `none` value
 * @wiki none
 */
@QFunction
fun none() = NoneValue

/**
 * @param value value to check
 * @return whether [value] represents a `None` value
 * @see [none]
 */
internal fun isNone(value: Any?) = value == null || value is None || value is NoneValue

/**
 * Checks whether a value is [none].
 *
 * ```
 * .none::isnone <!-- True -->
 * ```
 *
 * @param value value to check
 * @return whether [value] represents a [none] value
 * @see [none]
 * @wiki none
 */
@QFunction
@Name("isnone")
@LikelyChained
fun isNone(value: DynamicValue): BooleanValue = isNone(value.unwrappedValue).wrappedAsValue()

/**
 * Provides a fallback in case a value is [none].
 *
 * ```
 * Hi! I'm .name::otherwise {unnamed}
 * ```
 *
 * @param value value to check
 * @param fallback value to use if [value] is [none]
 * @return [value] if it is not [none], [fallback] otherwise
 * @see isNone
 * @wiki none
 */
@QFunction
@LikelyChained
fun otherwise(
    value: DynamicValue,
    @LikelyNamed fallback: DynamicValue,
): DynamicValue = if (isNone(value.unwrappedValue)) fallback else value

/**
 * Transforms a value, unless it is [none]. This function is usually chained:
 *
 * ```
 * .name::ifpresent {x: .x::uppercase}::otherwise {unnamed}
 * ```
 *
 * A constant result is also valid:
 *
 * ```
 * .name::ifpresent {I have a name}::otherwise {I'm unnamed}
 * ```
 *
 * @param value value to check
 * @param mapping lambda that accepts [value] and returns its transformed value. It is not executed if [value] is [none]
 * @return the result of [mapping], or [none] if [value] is [none]
 * @see isNone
 * @wiki none
 */
@QFunction
@LikelyChained
@Name("ifpresent")
fun ifPresent(
    value: DynamicValue,
    mapping: Lambda,
): OutputValue<*> = if (!isNone(value.unwrappedValue)) mapping.invokeDynamic(value) else NoneValue

/**
 * Keeps a value only if it satisfies a condition, and turns it into [none] otherwise.
 *
 * ```
 * .takeif {5} {x: .x::iseven} <!-- None -->
 * ```
 *
 * It is particularly useful when chained with [otherwise]:
 *
 * ```
 * .sum {2} {3}::takeif {x: .iseven {.x}}::otherwise {0} <!-- 0 -->
 * ```
 *
 * @param value value to check
 * @param condition lambda that accepts [value] and returns whether to keep it
 * @return [value] if the result of [condition] is true, [none] otherwise
 * @wiki none
 */
@QFunction
@LikelyChained
@Name("takeif")
fun takeIf(
    value: DynamicValue,
    condition: Lambda,
): OutputValue<*> = if (condition.test(value)) value else NoneValue

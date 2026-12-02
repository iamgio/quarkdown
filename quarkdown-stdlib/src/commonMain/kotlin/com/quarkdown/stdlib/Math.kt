@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.function.reflect.annotation.LikelyChained
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.BooleanValue
import com.quarkdown.core.function.value.NumberValue
import com.quarkdown.core.function.value.ObjectValue
import com.quarkdown.core.function.value.data.Range
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import kotlin.math.PI
import kotlin.math.pow

// Basic operations

/**
 * Adds two numbers.
 *
 * ```
 * .sum {2} {3} <!-- 5 -->
 * ```
 *
 * @param a first number
 * @param b second number
 * @return `a + b`
 */
@QFunction
@LikelyChained
fun sum(
    a: Number,
    b: Number,
) = NumberValue(a.toFloat() + b.toFloat())

/**
 * Subtracts a number from another.
 *
 * ```
 * .subtract {5} {3} <!-- 2 -->
 * ```
 *
 * @param a number to subtract from
 * @param b number to subtract
 * @return `a - b`
 */
@QFunction
@LikelyChained
fun subtract(
    a: Number,
    b: Number,
) = NumberValue(a.toFloat() - b.toFloat())

/**
 * Multiplies two numbers.
 *
 * ```
 * .multiply {4} by:{3} <!-- 12 -->
 * ```
 *
 * @param a first number
 * @param b second number
 * @return `a × b`
 */
@QFunction
@LikelyChained
fun multiply(
    a: Number,
    @Name("by") b: Number,
) = NumberValue(a.toFloat() * b.toFloat())

/**
 * Divides a number by another. The result keeps its decimal places: `.divide {7} by:{2}` is `3.5`.
 * Calculations use single-precision floating-point numbers, so results are accurate to about 7 significant digits.
 *
 * Dividing by zero does not raise an error, but produces a meaningless result:
 * `2147483647` or `-2147483648` depending on the sign of [a], or `NaN` if [a] is also zero.
 *
 * @param a dividend
 * @param b divisor
 * @return `a / b`
 */
@QFunction
@LikelyChained
fun divide(
    a: Number,
    @Name("by") b: Number,
) = NumberValue(a.toFloat() / b.toFloat())

/**
 * Calculates the remainder of the division of a number by another.
 * The result has the same sign as [a]: `.rem {-7} {3}` is `-1`.
 *
 * ```
 * .rem {7} {3} <!-- 1 -->
 * ```
 *
 * @param a dividend
 * @param b divisor
 * @return the remainder of `a / b`
 */
@QFunction
@LikelyChained
fun rem(
    a: Number,
    b: Number,
) = NumberValue(a.toFloat() % b.toFloat())

/**
 * Raises a number to a power.
 *
 * ```
 * .pow {2} to:{10} <!-- 1024 -->
 * ```
 *
 * @param base number to raise
 * @param exponent integer exponent, which can be negative. Decimal places are discarded: `2.9` becomes `2`
 * @return [base] raised to the power of [exponent]
 */
@QFunction
@LikelyChained
fun pow(
    base: Number,
    @Name("to") exponent: Number,
) = NumberValue(base.toFloat().pow(exponent.toInt()))

/**
 * Calculates the absolute value of a number, that is, the number without its sign.
 * @param x number to get the absolute value of
 * @return [x] if it is positive or zero, `-x` otherwise
 */
@QFunction
@LikelyChained
fun abs(x: Number) =
    when (x) {
        is Int -> kotlin.math.abs(x)
        else -> kotlin.math.abs(x.toFloat())
    }.let(::NumberValue)

/**
 * Flips the sign of a number.
 * @param x number to negate
 * @return `-x`
 */
@QFunction
@LikelyChained
fun negate(x: Number) =
    when (x) {
        is Int -> -x
        else -> -x.toFloat()
    }.let(::NumberValue)

/**
 * Calculates the square root of a number.
 * @param x number to get the square root of
 * @return the square root of [x], or `NaN` if [x] is negative
 */
@QFunction
@LikelyChained
fun sqrt(x: Number) = kotlin.math.sqrt(x.toFloat()).let(::NumberValue)

/**
 * Calculates the natural (base *e*) logarithm of a number.
 * @param x number to get the logarithm of
 * @return the natural logarithm of [x]. If [x] is 0, the result is meaningless (`-2147483648`). `NaN` if [x] is negative
 */
@QFunction
@LikelyChained
fun logn(x: Number) = kotlin.math.ln(x.toFloat()).let(::NumberValue)

// Trigonometry

/**
 * The constant π, the ratio of a circle's circumference to its diameter.
 * @return π, approximately 3.14159
 */
@QFunction
fun pi() = NumberValue(PI)

/**
 * Calculates the sine of an angle.
 *
 * ```
 * .sin {.divide {.pi} by:{2}} <!-- 1 -->
 * ```
 *
 * @param x angle in radians. To convert from degrees, multiply by π/180
 * @return the sine of [x], from -1 to 1
 */
@QFunction
fun sin(x: Number) = NumberValue(kotlin.math.sin(x.toFloat()))

/**
 * Calculates the cosine of an angle.
 * @param x angle in radians. To convert from degrees, multiply by π/180
 * @return the cosine of [x], from -1 to 1
 */
@QFunction
fun cos(x: Number) = NumberValue(kotlin.math.cos(x.toFloat()))

/**
 * Calculates the tangent of an angle.
 * @param x angle in radians. To convert from degrees, multiply by π/180
 * @return the tangent of [x]
 */
@QFunction
fun tan(x: Number) = NumberValue(kotlin.math.tan(x.toFloat()))

// Decimals

/**
 * Cuts off the decimal places of a number beyond a given count, without rounding.
 *
 * ```
 * .truncate {3.14159} decimals:{2} <!-- 3.14 -->
 * .truncate {-2.7} decimals:{0} <!-- -2 -->
 * ```
 *
 * To round to the nearest integer instead, see [round].
 *
 * @param x number to truncate
 * @param decimals maximum number of decimal places to keep. `0` keeps the integer part only
 * @return [x] with at most [decimals] decimal places
 * @throws IllegalArgumentException if [decimals] is negative
 */
@QFunction
@LikelyChained
fun truncate(
    x: Number,
    @LikelyNamed decimals: Int,
): NumberValue =
    when {
        decimals < 0 -> throw IllegalArgumentException("Decimals must be a non-negative number")
        decimals == 0 -> x.toInt()
        x is Int -> x
        else -> {
            val multiplier = 10.0.pow(decimals)
            (x.toFloat() * multiplier).toInt() / multiplier.toFloat()
        }
    }.let(::NumberValue)

/**
 * Rounds a number to the nearest integer.
 *
 * Numbers exactly halfway between two integers are rounded to the even one:
 * `2.5` becomes `2`, while `3.5` becomes `4`.
 *
 * ```
 * .round {2.7} <!-- 3 -->
 * ```
 *
 * To cut off decimal places without rounding, see [truncate].
 *
 * @param x number to round
 * @return [x] rounded to the nearest integer
 */
@QFunction
@LikelyChained
fun round(x: Number): NumberValue =
    when (x) {
        is Int -> x
        else -> kotlin.math.round(x.toFloat()).toInt()
    }.let(::NumberValue)

// Misc

/**
 * Checks whether a number is even.
 *
 * ```
 * .iseven {4} <!-- true -->
 * ```
 *
 * @param x number to check. Decimal places are discarded: `4.9` is considered `4`
 * @return whether [x] is even
 */
@QFunction
@Name("iseven")
@LikelyChained
fun isEven(x: Number) = BooleanValue(x.toInt() % 2 == 0)

/**
 * Creates a range of integers, which can be iterated, for example via [forEach].
 *
 * ```
 * .foreach {.range from:{1} to:{.n}}
 *     Step .1
 * ```
 *
 * The `..` syntax, such as `1..5`, is a shorthand that only accepts literal numbers.
 * This function also accepts function calls as its ends.
 *
 * A range without an end is open on that side. Its meaning depends on the function it is passed to:
 * for instance, [forEach] starts from 1 when [start] is unset.
 *
 * @param start first number of the range, included. Decimal places are discarded. If unset, the range has no start
 * @param end last number of the range, included. Decimal places are discarded. If unset, the range has no end
 * @return the new range
 */
@QFunction
fun range(
    @Name("from") start: Number? = null,
    @Name("to") end: Number? = null,
): ObjectValue<Range> =
    ObjectValue(
        Range(start?.toInt(), end?.toInt()),
    )

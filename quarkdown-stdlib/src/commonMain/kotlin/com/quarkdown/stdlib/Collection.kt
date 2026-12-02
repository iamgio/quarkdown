@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.function.reflect.annotation.LikelyChained
import com.quarkdown.core.function.value.DictionaryValue
import com.quarkdown.core.function.value.DynamicValue
import com.quarkdown.core.function.value.GeneralCollectionValue
import com.quarkdown.core.function.value.IterableValue
import com.quarkdown.core.function.value.NumberValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.PairValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.dictionaryOf
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.asDouble
import com.quarkdown.stdlib.internal.test

/**
 * Index of the first element in a collection.
 */
internal const val INDEX_STARTS_AT = 1

/**
 * @param index index of an element in a collection, starting at 0
 * @return the index of the element in Quarkdown (starting at 1)
 */
private fun quarkdownIndexToKotlin(index: Int) = index - INDEX_STARTS_AT

/**
 * @param index index of the element to get (starting at 0)
 * @param collection collection to get the element from
 * @param fallback value to return if the index is out of bounds. If unset, [none] is returned.
 * @return element at the given index, or [fallback] if the index is out of bounds
 */
private fun nativeCollectionGet(
    index: Int,
    collection: Iterable<OutputValue<*>>,
    fallback: OutputValue<*> = NOT_FOUND,
): OutputValue<*> = collection.toList().getOrNull(index) ?: fallback

/**
 * Gets the element at a position of a collection.
 *
 * ```
 * .var {letters}
 *     - A
 *     - B
 *     - C
 *
 * .letters::getat {2} <!-- B -->
 * .letters::getat {5} orelse:{?} <!-- ? -->
 * ```
 *
 * @param collection collection to get the element from
 * @param index position of the element, **starting at 1**
 * @param fallback value to return if [index] is out of bounds
 * @return the element at [index], or [fallback] if out of bounds. If [fallback] is unset, [none] is returned
 */
@QFunction
@Name("getat")
@LikelyChained
fun collectionGet(
    @Name("from") collection: Iterable<OutputValue<*>>,
    index: Int,
    @Name("orelse") fallback: DynamicValue = DynamicValue(NOT_FOUND),
) = nativeCollectionGet(quarkdownIndexToKotlin(index), collection, fallback)

/**
 * Gets the first element of a collection.
 * @param collection collection to get the first element from
 * @return the first element, or [none] if the collection is empty
 */
@QFunction
@Name("first")
@LikelyChained
fun collectionFirst(
    @Name("from") collection: Iterable<OutputValue<*>>,
) = nativeCollectionGet(0, collection)

/**
 * Gets the second element of a collection.
 * @param collection collection to get the second element from
 * @return the second element, or [none] if the collection has fewer than 2 elements
 */
@QFunction
@Name("second")
@LikelyChained
fun collectionSecond(
    @Name("from") collection: Iterable<OutputValue<*>>,
) = nativeCollectionGet(1, collection)

/**
 * Gets the third element of a collection.
 * @param collection collection to get the third element from
 * @return the third element, or [none] if the collection has fewer than 3 elements
 */
@QFunction
@Name("third")
@LikelyChained
fun collectionThird(
    @Name("from") collection: Iterable<OutputValue<*>>,
) = nativeCollectionGet(2, collection)

/**
 * Gets the last element of a collection.
 * @param collection collection to get the last element from
 * @return the last element, or [none] if the collection is empty
 */
@QFunction
@Name("last")
@LikelyChained
fun collectionLast(
    @Name("from") collection: Iterable<OutputValue<*>>,
): OutputValue<*> = collection.toList().lastOrNull() ?: NOT_FOUND

/**
 * Counts the elements of a collection.
 * @param collection collection to count the elements of
 * @return the number of elements, or 0 if the collection is empty
 */
@QFunction
@Name("size")
@LikelyChained
fun collectionSize(
    @Name("of") collection: Iterable<OutputValue<*>>,
): NumberValue = collection.count().wrappedAsValue()

/**
 * Sums the elements of a numeric collection.
 *
 * ```
 * .var {prices}
 *     - 10
 *     - 2.5
 *
 * .prices::sumall <!-- 12.5 -->
 * ```
 *
 * @param collection collection of numbers to sum. Non-numeric elements count as 0
 * @return the sum of all elements, or 0 if the collection is empty
 */
@QFunction
@Name("sumall")
@LikelyChained
fun collectionSumAll(
    @Name("from") collection: Iterable<OutputValue<*>>,
): NumberValue =
    collection
        .sumOf { it.asDouble() }
        .wrappedAsValue()

/**
 * Calculates the arithmetic mean of a numeric collection.
 * @param collection collection of numbers to average. Non-numeric elements count as 0
 * @return the average of all elements, or `NaN` if the collection is empty
 */
@QFunction
@Name("average")
@LikelyChained
fun collectionAverage(
    @Name("from") collection: Iterable<OutputValue<*>>,
): NumberValue =
    collection
        .map { it.asDouble() }
        .average()
        .wrappedAsValue()

/**
 * Removes duplicate elements from a collection, keeping the first occurrence of each.
 * The original collection is not modified.
 * @param collection collection to remove duplicates from
 * @return a new collection without duplicates, in their original order
 */
@QFunction
@Name("distinct")
@LikelyChained
fun collectionDistinct(
    @Name("from") collection: Iterable<OutputValue<*>>,
): IterableValue<OutputValue<*>> = collection.distinct().wrappedAsValue()

/**
 * Sorts a collection in ascending order. The original collection is not modified.
 *
 * ```
 * .var {words}
 *     - banana
 *     - kiwi
 *     - apple
 *
 * .words::sorted <!-- apple, banana, kiwi -->
 * ```
 *
 * To sort in descending order, chain [collectionReverse].
 *
 * @param collection collection to sort
 * @param sorting lambda that accepts an element and returns the value to sort it by.
 *                If unset, elements are compared directly
 * @return a new collection with the same elements, sorted.
 *         Elements with equal sorting values keep their original order
 * @throws IllegalArgumentException if the elements, or the values returned by [sorting], cannot be compared
 */
@QFunction
@Suppress("UNCHECKED_CAST")
@Name("sorted")
@LikelyChained
fun collectionSorted(
    @Name("from") collection: Iterable<OutputValue<*>>,
    @Name("by") sorting: Lambda? = null,
): IterableValue<OutputValue<*>> {
    fun toComparable(value: Value<*>): Comparable<Comparable<*>> =
        value.unwrappedValue.let {
            requireNotNull(it) as? Comparable<Comparable<*>>
                ?: throw IllegalArgumentException("Cannot sort collection of unsortable type ${it::class}")
        }

    return when {
        sorting != null -> {
            collection.sortedBy {
                val selector = sorting.invokeDynamic(it)
                toComparable(selector)
            }
        }

        else -> {
            collection.sortedBy { toComparable(it) }
        }
    }.wrappedAsValue()
}

/**
 * Reverses the order of a collection. The original collection is not modified.
 * @param collection collection to reverse
 * @return a new collection with the same elements, in reverse order
 */
@QFunction
@Name("reversed")
@LikelyChained
fun collectionReverse(
    @Name("from") collection: Iterable<OutputValue<*>>,
): IterableValue<OutputValue<*>> = collection.reversed().wrappedAsValue()

/**
 * Groups equal elements of a collection together.
 *
 * ```
 * .var {fruits}
 *     - apple
 *     - kiwi
 *     - apple
 *
 * .fruits::groupvalues <!-- (apple, apple), (kiwi) -->
 * ```
 *
 * @param collection collection to group
 * @return a collection of groups, in order of first appearance. Each group is a collection of equal elements
 */
@QFunction
@Name("groupvalues")
@LikelyChained
fun collectionGroup(
    @Name("from") collection: Iterable<OutputValue<*>>,
): IterableValue<IterableValue<OutputValue<*>>> =
    collection
        .groupBy { it }
        .mapValues { it.value.toList() }
        .mapValues { it.value.wrappedAsValue() }
        .values
        .let(::GeneralCollectionValue)

/**
 * Adds an element at the beginning of a collection. The original collection is not modified.
 *
 * ```
 * .var {letters}
 *     - B
 *     - C
 *
 * .letters::prepended {A} <!-- A, B, C -->
 * ```
 *
 * @param collection collection to add the element to
 * @param value element to add at the beginning of the collection
 * @return a new collection containing [value] followed by the elements of the original collection
 */
@QFunction
@Name("prepended")
@LikelyChained
fun collectionPrepend(
    @Name("to") collection: Iterable<OutputValue<*>>,
    @Name("value") value: DynamicValue,
): IterableValue<OutputValue<*>> = GeneralCollectionValue(listOf(value) + collection)

/**
 * Adds an element at the end of a collection. The original collection is not modified.
 *
 * ```
 * .var {letters}
 *     - A
 *     - B
 *
 * .letters::appended {C} <!-- A, B, C -->
 * ```
 *
 * @param collection collection to add the element to
 * @param value element to add at the end of the collection
 * @return a new collection containing the elements of the original collection followed by [value]
 */
@QFunction
@Name("appended")
@LikelyChained
fun collectionAppend(
    @Name("to") collection: Iterable<OutputValue<*>>,
    @Name("value") value: DynamicValue,
): IterableValue<OutputValue<*>> = GeneralCollectionValue(collection + value)

/**
 * Finds the first element of a collection that satisfies a condition.
 *
 * ```
 * .var {numbers}
 *     - 3
 *     - 8
 *     - 12
 *
 * .numbers::findfirst {n: .n::isgreater than:{5}} <!-- 8 -->
 * ```
 *
 * @param collection collection to search in
 * @param condition lambda that accepts an element and returns whether it matches
 * @return the first element that satisfies [condition], or [none] if no element does
 */
@QFunction
@Name("findfirst")
@LikelyChained
fun collectionFindFirst(
    @Name("from") collection: Iterable<OutputValue<*>>,
    condition: Lambda,
): OutputValue<*> = collection.firstOrNull { condition.test(it) } ?: NOT_FOUND

/**
 * Finds all the elements of a collection that satisfy a condition.
 *
 * ```
 * .var {numbers}
 *     - 3
 *     - 8
 *     - 12
 *
 * .numbers::findall {n: .n::isgreater than:{5}} <!-- 8, 12 -->
 * ```
 *
 * @param collection collection to search in
 * @param condition lambda that accepts an element and returns whether it matches
 * @return a new collection containing the elements that satisfy [condition], in their original order.
 *         If no element does, the collection is empty
 */
@QFunction
@Name("findall")
@LikelyChained
fun collectionFindAll(
    @Name("from") collection: Iterable<OutputValue<*>>,
    condition: Lambda,
): IterableValue<OutputValue<*>> = collection.filter { condition.test(it) }.wrappedAsValue()

/**
 * Associates each element of a collection with its index, **starting at 1**.
 *
 * ```
 * .var {letters}
 *     - A
 *     - B
 *
 * .letters::withindices::foreach
 *     .1::first .1::second
 *
 * <!-- 1 A -->
 * <!-- 2 B -->
 * ```
 *
 * @param collection collection to index
 * @return a dictionary whose keys are the indices of the elements, starting at 1, and whose values are the elements themselves
 */
@QFunction
@Name("withindices")
@LikelyChained
fun collectionWithIndices(
    @Name("from") collection: Iterable<OutputValue<*>>,
): DictionaryValue<OutputValue<*>> =
    collection
        .mapIndexed { index, value -> (index + INDEX_STARTS_AT).toString() to value }
        .let { dictionaryOf(it) }

/**
 * Creates a new empty collection.
 *
 * ```
 * .var {items} {.emptycollection}
 *
 * .items::size <!-- 0 -->
 * ```
 *
 * @return a new collection with no elements
 */
@QFunction
@Name("emptycollection")
fun emptyCollection(): IterableValue<OutputValue<*>> = emptyList<OutputValue<*>>().wrappedAsValue()

/**
 * Creates a pair of two values.
 * Its elements can be accessed via [collectionFirst] and [collectionSecond].
 *
 * ```
 * .var {point} {.pair {3} {4}}
 *
 * .point::first, .point::second <!-- 3, 4 -->
 * ```
 *
 * @param first first value
 * @param second second value
 * @return a pair of the two values
 */
@QFunction
fun pair(
    first: DynamicValue,
    second: DynamicValue,
): PairValue<*, *> = PairValue(first to second)

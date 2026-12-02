@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.function.reflect.annotation.LikelyBody
import com.quarkdown.core.function.reflect.annotation.LikelyChained
import com.quarkdown.core.function.value.DictionaryValue
import com.quarkdown.core.function.value.DynamicValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * Creates a dictionary from a Markdown list of `key: value` items.
 * Values can be nested lists, which become nested dictionaries.
 *
 * Wrapping the list in `.dictionary` makes it explicitly a dictionary,
 * since a plain list could also be read as a collection.
 *
 * ```
 * .var {dict}
 *   .dictionary
 *     - a:
 *       - aa: 1
 *       - ab: 2
 *     - b:
 *       - ba: 3
 *       - bb: 4
 *
 * .foreach {.dict}
 *   It would not iterate key-value pairs properly without the explicit `.dictionary` call.
 * ```
 *
 * @param dictionary list of `key: value` items
 * @return the dictionary
 * @wiki dictionary
 */
@QFunction
fun dictionary(
    @LikelyBody dictionary: Map<String, OutputValue<*>>,
): DictionaryValue<*> = DictionaryValue(dictionary.toMutableMap())

/**
 * Creates a new empty dictionary.
 *
 * ```
 * .var {dict} {.emptydictionary}
 *
 * .dict::size <!-- 0 -->
 * ```
 *
 * @return a new dictionary with no entries
 */
@QFunction
@Name("emptydictionary")
fun emptyDictionary(): DictionaryValue<OutputValue<*>> = DictionaryValue(mutableMapOf())

/**
 * Gets the value associated with a key of a dictionary.
 *
 * ```
 * .var {dict}
 *   .dictionary
 *     - a: 1
 *     - b: 2
 *
 * .dict::get {a} <!-- 1 -->
 * .dict::get {c} orelse:{0} <!-- 0 -->
 * ```
 *
 * @param dictionary dictionary to get the value from
 * @param key key to look up. Keys are case-sensitive
 * @param fallback value to return if [key] is not present
 * @return the value associated with [key], or [fallback] if not present. If [fallback] is unset, [none] is returned
 */
@QFunction
@Name("get")
@LikelyChained
fun dictionaryGet(
    dictionary: Map<String, OutputValue<*>>,
    key: String,
    @Name("orelse") fallback: DynamicValue = DynamicValue(NOT_FOUND),
): OutputValue<*> = dictionary[key] ?: fallback

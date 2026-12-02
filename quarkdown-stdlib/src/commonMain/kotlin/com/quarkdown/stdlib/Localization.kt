@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.value.DictionaryValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.VoidValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.core.localization.Locale
import com.quarkdown.core.localization.LocaleLoader
import com.quarkdown.core.localization.LocalizationEntries
import com.quarkdown.core.localization.LocalizationTable
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * Builds a localization table from the given dictionary of locales and their key-value entries.
 */
private fun buildLocalizationTable(contents: Map<String, DictionaryValue<OutputValue<String>>>): LocalizationTable =
    contents
        .asSequence()
        .associate { (key, value) ->
            // The locale name is the first element of each list item:
            // English <-- this is the locale name
            //   - key1: value1
            //   - key2: value2
            val locale: Locale =
                LocaleLoader.SYSTEM.find(key)
                    ?: throw IllegalArgumentException("Could not find locale \"${key}\".")

            val entries: LocalizationEntries =
                value.unwrappedValue.mapValues { (_, value) -> value.unwrappedValue }

            locale to entries
        }

/**
 * Merges two localization tables, giving priority to the new one.
 */
private fun mergeLocalizationTables(
    existingTable: LocalizationTable,
    newTable: LocalizationTable,
): LocalizationTable =
    existingTable.toMutableMap().apply {
        newTable.forEach { (locale, entries) ->
            this[locale] = this[locale]?.plus(entries) ?: entries
        }
    }

/**
 * Defines a localization table, which holds translations of the same texts in multiple languages.
 * Each language is a list item, containing `key: text` items.
 *
 * ```
 * .localization {mytable}
 *     - English
 *         - morning: Good morning
 *         - evening: Good evening
 *     - Italian
 *         - morning: Buongiorno
 *         - evening: Buonasera
 * ```
 *
 * Texts are then retrieved via [localize], in the document language set via [docLanguage]:
 *
 * ```
 * .doclang {English}
 *
 * .localize {mytable:morning} <!-- Good morning -->
 * ```
 *
 * With [merge], an existing table can be extended or overridden,
 * including the built-in `std` table, which holds the labels of Quarkdown's own elements:
 *
 * ```
 * .doclang {fr-CA}
 *
 * .localization {std} merge:{true}
 *    - fr-CA
 *        - warning: Avertissement
 *
 * .box type:{warning}
 *     Box content
 * ```
 *
 * In this example, the warning box is titled *Avertissement*, since [box] reads its title from the `std:warning` key.
 *
 * @param tableName name of the table, used to reference it via [localize]
 * @param merge whether to merge the entries into an existing table with the same name, overriding duplicate keys.
 *              If `false`, a table with the same name must not exist
 * @param contents Markdown list of languages, each containing a list of `key: text` items.
 *                 Languages are identified by English name, such as `English`, or by tag, such as `en`
 * @throws IllegalArgumentException if a language is not recognized,
 *                                  or if the table already exists and [merge] is `false`
 * @wiki localization
 */
@QFunction
fun localization(
    @Injected context: MutableContext,
    @Name("name") tableName: String,
    @LikelyNamed merge: Boolean = false,
    @Body contents: Map<String, DictionaryValue<OutputValue<String>>>,
): VoidValue {
    val tableExists = tableName in context.localizationTables

    // Duplicate table names are not allowed.
    if (!merge && tableExists) {
        throw IllegalArgumentException(
            "Localization table \"$tableName\" is already defined. " +
                "To merge an existing table, use the merge parameter.",
        )
    }

    var table = buildLocalizationTable(contents)

    if (merge && tableExists) {
        val existingTable = context.localizationTables[tableName]!!
        table = mergeLocalizationTables(existingTable, table)
    }

    // The table is registered in the context.
    context.localizationTables[tableName] = table

    return VoidValue
}

/**
 * Retrieves a text from a localization table, in the document language set via [docLanguage].
 *
 * ```
 * .localize {mytable:morning}
 * ```
 *
 * @param key table name and key, separated by [separator], such as `mytable:morning`
 * @param separator text that separates the table name from the key
 * @return the text in the document language
 * @throws com.quarkdown.core.localization.LocalizationException if the document language is not set,
 *         or if the table, the language, or the key does not exist
 * @see localization
 * @wiki localization
 */
@QFunction
fun localize(
    @Injected context: Context,
    key: String,
    @LikelyNamed separator: String = ":",
): StringValue {
    val (tableName, keyName) = key.split(separator, limit = 2)
    return context.localize(tableName, keyName).wrappedAsValue()
}

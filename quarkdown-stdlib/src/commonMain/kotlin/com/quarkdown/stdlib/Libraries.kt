@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.context.Context
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.value.BooleanValue
import com.quarkdown.core.function.value.UnorderedCollectionValue
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * @param context context to search in
 * @param name name of the library, case-insensitive
 * @return library with the given name, if it exists
 */
private fun findLibrary(
    context: Context,
    name: String,
): Library? = context.libraries.find { it.name.equals(name, ignoreCase = true) }

/**
 * Checks whether a library is loaded, for example via [include].
 *
 * @param name name of the library, case-insensitive
 * @return whether the library is loaded
 */
@QFunction
@Name("libexists")
fun libraryExists(
    @Injected context: Context,
    name: String,
) = BooleanValue(findLibrary(context, name) != null)

/**
 * Checks whether a function can be called, either from a library or defined via [function].
 *
 * ```
 * .if {.functionexists {mytheme}}
 *     .mytheme
 * ```
 *
 * @param name name of the function, without the leading `.`
 * @return whether the function exists
 */
@QFunction
@Name("functionexists")
fun functionExists(
    @Injected context: Context,
    name: String,
) = BooleanValue(context.getFunctionByName(name) != null)

/**
 * Lists the names of the libraries loaded in the current file.
 * Within a file included with the `scope` sandbox, libraries loaded by the including file are not listed, although their functions can be called.
 *
 * @return the names of the loaded libraries, in no particular order
 */
@QFunction
fun libraries(
    @Injected context: Context,
) = UnorderedCollectionValue(
    context.libraries
        .asSequence()
        .map { it.name.wrappedAsValue() }
        .toSet(),
)

/**
 * Lists the names of the functions provided by a library.
 *
 * @param libraryName name of the library, case-insensitive
 * @return the names of the library's functions, in no particular order. Empty if the library is not loaded
 */
@QFunction
@Name("libfunctions")
fun libraryFunctions(
    @Injected context: Context,
    libraryName: String,
) = UnorderedCollectionValue(
    findLibrary(context, libraryName)
        ?.functions
        ?.asSequence()
        ?.map { it.name.wrappedAsValue() }
        ?.toSet()
        ?: emptySet(),
)

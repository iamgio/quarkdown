package com.quarkdown.core.context

import com.quarkdown.core.function.Function
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.source.SourceLocation

/**
 * Lexical function scope of a [Context]: libraries loaded directly into this scope (each paired with
 * its declaration location), layered on top of an optional [parent] scope.
 */
class FunctionScope(
    private val parent: FunctionScope? = null,
) {
    private class Entry(
        val library: Library,
        val declaredAt: SourceLocation?,
        val memberLocations: Map<String, SourceLocation> = emptyMap(),
        val parameterNames: Set<String> = emptySet(),
    )

    /**
     * A callable function paired with the location where it was declared,
     * or `null` if visible throughout the entire scope (e.g. native libraries or implicit lambda parameters).
     * @param function the callable function
     * @param declaredAt source location where [function] was declared, if known
     * @param isParameter whether [function] represents a lambda parameter rather than a standalone declaration
     */
    data class Declared(
        val function: Function<*>,
        val declaredAt: SourceLocation?,
        val isParameter: Boolean = false,
    )

    private val entries = mutableListOf<Entry>()

    // Preserves the earliest declaration site of a removed library (such as a reassigned `.var`)
    // so its replacement stays visible from the initial declaration onward, while plain function
    // overwrites keep their own declaration location.
    private val removedDeclarations = mutableMapOf<String, SourceLocation>()

    /**
     * Libraries loaded directly in this scope, in registration order, excluding [parent].
     */
    val libraries: List<Library>
        get() = entries.map { it.library }

    /**
     * Loads [library] into this scope at [declaredAt].
     * If a library with the same name was previously removed from this scope (e.g. variable reassignment),
     * its earliest declaration location is preserved.
     * @param library library to load
     * @param declaredAt default declaration location for all functions in [library]
     * @param memberLocations per-function declaration locations overriding [declaredAt], keyed by function name
     * @param parameterNames names of functions in [library] that represent lambda parameters
     */
    fun add(
        library: Library,
        declaredAt: SourceLocation? = null,
        memberLocations: Map<String, SourceLocation> = emptyMap(),
        parameterNames: Set<String> = emptySet(),
    ) {
        val declaration =
            if (declaredAt != null) {
                removedDeclarations.remove(library.name) ?: declaredAt
            } else {
                removedDeclarations.remove(library.name)
                null
            }
        entries += Entry(library, declaration, memberLocations, parameterNames)
    }

    /**
     * Copies the libraries loaded directly in [other] (not its parent chain) into this scope.
     */
    fun include(other: FunctionScope) {
        other.entries.forEach { add(it.library, it.declaredAt, it.memberLocations, it.parameterNames) }
    }

    /**
     * Removes libraries directly loaded in this scope matching [predicate].
     */
    fun remove(predicate: (Library) -> Boolean) {
        entries.removeAll { entry ->
            val matches = predicate(entry.library)
            if (matches && entry.declaredAt != null && entry.library.name !in removedDeclarations) {
                removedDeclarations[entry.library.name] = entry.declaredAt
            }
            matches
        }
    }

    /**
     * @return the highest-priority function named [name] visible from this scope, or `null`
     */
    fun find(name: String): Function<*>? = librariesByPriority().firstNotNullOfOrNull { it.library.findFunction(name) }

    /**
     * All functions visible from this scope, highest priority first (including parent scopes and shadowed definitions).
     */
    val functions: Sequence<Declared>
        get() =
            librariesByPriority().flatMap { entry ->
                entry.library.functions
                    .asSequence()
                    .map { function ->
                        Declared(
                            function = function,
                            declaredAt = entry.memberLocations[function.name] ?: entry.declaredAt,
                            isParameter = function.name in entry.parameterNames,
                        )
                    }
            }

    private fun librariesByPriority(): Sequence<Entry> =
        generateSequence(this) { it.parent }
            .flatMap { it.entries.asReversed().asSequence() }
}

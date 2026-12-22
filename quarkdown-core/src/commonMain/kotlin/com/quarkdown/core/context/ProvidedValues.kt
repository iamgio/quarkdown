package com.quarkdown.core.context

import com.quarkdown.core.function.value.OutputValue

/**
 * Dynamically scoped key-value store carried by a [Context], layered on top of an optional [parent].
 *
 * Values registered in a child scope shadow same-keyed values from [parent] until the child scope exits,
 * enabling explicit context propagation down the call tree without polluting [FunctionScope].
 */
class ProvidedValues(
    private val parent: ProvidedValues? = null,
) {
    private val values = mutableMapOf<String, OutputValue<*>>()

    /**
     * Associates [key] with [value] in this scope, shadowing any outer binding for [key].
     */
    fun set(
        key: String,
        value: OutputValue<*>,
    ) {
        values[key] = value
    }

    /**
     * Looks up [key] in this scope and its ancestor chain, returning the nearest value or `null` if absent.
     */
    fun get(key: String): OutputValue<*>? = values[key] ?: parent?.get(key)
}

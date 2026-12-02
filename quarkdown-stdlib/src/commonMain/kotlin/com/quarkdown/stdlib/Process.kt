@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.context.Context
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.value.NoneValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.permissions.Permission
import com.quarkdown.core.permissions.requirePermission
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.environmentVariable

/**
 * Retrieves the value of an environment variable of the system that compiles the document.
 *
 * Example:
 * ```
 * .env {HOME}
 * ```
 *
 * Combined with [otherwise], it can provide a fallback value:
 *
 * ```
 * Built by .env {USER}::otherwise {unknown}
 * ```
 *
 * On platforms without environment variables, such as web browsers, this function raises an error.
 *
 * @param name name of the environment variable, case-sensitive on most systems
 * @return the value of the environment variable, or [none] if it is not set
 * @permission [Permission.ProcessAccess] to access environment variables
 * @wiki environment
 */
@QFunction
fun env(
    @Injected context: Context,
    name: String,
): OutputValue<*> {
    context.requirePermission(
        Permission.ProcessAccess,
        message = "Cannot read environment variable '$name'",
    )
    return environmentVariable(name)
        ?.let(::StringValue)
        ?: NoneValue
}

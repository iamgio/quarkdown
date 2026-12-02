@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.function.value.VoidValue
import com.quarkdown.core.log.Log
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule

/**
 * Prints a message to the console while compiling. Nothing is displayed in the document.
 * This is useful to inspect values while writing a document.
 *
 * ```
 * .log {The document type is .doctype}
 * ```
 *
 * @param message message to print
 */
@QFunction
fun log(message: String) = VoidValue.also { Log.info(message) }

/**
 * Prints a debug message to the console while compiling. Nothing is displayed in the document.
 * Debug messages are only shown when the `--log-level debug` command-line option is set.
 *
 * @param message message to print
 */
@QFunction
fun debug(message: String) = VoidValue.also { Log.debug(message) }

/**
 * Raises an error with a custom message, for example to report invalid input to a custom function.
 *
 * ```
 * .if {.n::islower than:{0}}
 *     .error {n must not be negative}
 * ```
 *
 * By default, the message is printed to the console and displayed in an error box in the document,
 * while compilation continues. With the `--strict` command-line option, compilation stops instead.
 *
 * @param message error message
 */
@QFunction
fun error(message: String) = VoidValue.also { throw Exception(message) }

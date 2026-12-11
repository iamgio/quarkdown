@file:QModule

package com.quarkdown.stdlib

import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.base.block.BlankNode
import com.quarkdown.core.ast.base.inline.Text
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.context.ScopeContext
import com.quarkdown.core.function.library.Library
import com.quarkdown.core.function.reflect.annotation.Body
import com.quarkdown.core.function.reflect.annotation.Injected
import com.quarkdown.core.function.reflect.annotation.LikelyBody
import com.quarkdown.core.function.reflect.annotation.LikelyChained
import com.quarkdown.core.function.reflect.annotation.LikelyNamed
import com.quarkdown.core.function.signatureAsString
import com.quarkdown.core.function.value.DynamicValue
import com.quarkdown.core.function.value.GeneralCollectionValue
import com.quarkdown.core.function.value.IterableValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.NoneValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.VoidValue
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.data.LambdaParameter
import com.quarkdown.core.function.value.data.Range
import com.quarkdown.core.function.value.factory.ValueFactory
import com.quarkdown.core.function.value.output.node.InlineNodeOutputValueVisitor
import com.quarkdown.core.function.value.wrappedAsValue
import com.quarkdown.processor.annotation.Name
import com.quarkdown.processor.annotation.QFunction
import com.quarkdown.processor.annotation.QModule
import com.quarkdown.stdlib.internal.CUSTOM_FUNCTION_LIBRARY_NAME_PREFIX
import com.quarkdown.stdlib.internal.declareFunctionFromLambda
import com.quarkdown.stdlib.internal.extendFunction

/**
 * Displays content only if a condition is met.
 * If the condition is not met, the content is not evaluated at all, so any function call within it has no effect.
 *
 * Conditions can be used both for layout and for logic.
 * To display content when a condition is *not* met, use [ifNot].
 *
 * ```
 * # Shopping list
 *
 * .var {needapples} {yes}
 *
 * .if {.needapples}
 *     I need apples.
 * ```
 *
 * ```
 * .row
 *     A
 *
 *     .if {yes}
 *         B
 *
 *     C
 * ```
 *
 * ```
 * .function {safedivide}
 *     numerator denominator:
 *     .if {.denominator::equals {0}}
 *         0
 *     .ifnot {.denominator::equals {0}}
 *         .numerator::divide by:{.denominator}
 * ```
 *
 * ```
 * .function {greet}
 *     name?:
 *     .if {.name}
 *         Hi, .name!
 * ```
 *
 * @param condition boolean value, such as `yes`, `no`, `true`, `false`, or a function call returning one.
 *                  [none] counts as `false`
 * @param body content to display if [condition] is `true`
 * @return [body] if [condition] is `true`, nothing otherwise
 * @wiki conditional-statements
 */
@QFunction
@Name("if")
@Suppress("ktlint:standard:function-naming")
fun `if`(
    condition: Boolean?,
    @LikelyBody body: Lambda,
): OutputValue<*> =
    when (condition) {
        true -> body.invokeDynamic()
        else -> VoidValue
    }

/**
 * Displays content only if a condition is *not* met. The opposite of [if].
 *
 * ```
 * .ifnot {.isdraft}
 *     This document is final.
 * ```
 *
 * @param condition boolean value. [none] counts as `false`, so the content is displayed
 * @param body content to display if [condition] is `false`
 * @return [body] if [condition] is `false`, nothing otherwise
 * @wiki conditional-statements
 */
@QFunction
@Name("ifnot")
fun ifNot(
    condition: Boolean?,
    @LikelyBody body: Lambda,
): OutputValue<*> = `if`(condition?.not() ?: true, body)

/**
 * Repeats content for each element of a collection.
 * The current element can be accessed by naming it in the first line of the body, followed by a colon,
 * or implicitly via `.1`.
 *
 * ```
 * .var {collection}
 *   - A
 *   - B
 *   - C
 *
 * .foreach {.collection}
 *     element:
 *     The current element is **.element**
 * ```
 *
 * In implicit form:
 *
 * ```
 * .foreach {.collection}
 *     The current element is **.1**
 * ```
 *
 * When iterating over a [dictionary], or a collection of [pair]s,
 * naming two parameters gives access to each key and value separately.
 *
 * ```
 * .var {x}
 *     .dictionary
 *         - a: 1
 *         - b: 2
 *         - c: 3
 *
 * .foreach {.x}
 *     key value:
 *     **.key** has value **.value**
 * ```
 *
 * The result is a collection with the output of each iteration.
 * When used as a value, this function works like `map` in many programming languages.
 *
 * ```
 * .var {collection}
 *   - A
 *   - B
 *   - C
 *
 * .var {mappedcollection}
 *     .foreach {.collection}
 *         item:
 *         .item::lowercase
 *
 * .mappedcollection::first
 * ```
 *
 * > Output: `a`
 *
 * Its content can also be inlined. The previous snippet can be simplified as follows:
 *
 * ```
 * .foreach {.collection} {item: .item::lowercase}::first
 * ```
 *
 * @param iterable collection, dictionary, or range to iterate over, such as `1..5`
 * @param body content to output at each iteration. Accepts 1 parameter: the current element
 * @return a collection with the output of each iteration
 * @wiki loops
 */
@QFunction
@Name("foreach")
fun forEach(
    iterable: Iterable<Value<*>>,
    @LikelyBody body: Lambda,
): IterableValue<OutputValue<*>> {
    val values = iterable.map { value -> body.invokeDynamic(value) }
    return GeneralCollectionValue(values)
}

/**
 * Merges the elements of a collection into a single inline content, placing [separator] between adjacent elements.
 *
 * ```
 * .var {letters}
 *     - A
 *     - B
 *     - C
 *
 * .letters::join <!-- A, B, C -->
 * ```
 *
 * Like [forEach], a body can transform each element before joining:
 *
 * ```
 * .letters::withindices::join
 *     index letter:
 *     .index **.letter**
 * ```
 *
 * > Output: 1 **A**, 2 **B**, 3 **C**
 *
 * The last separator can differ from the others, for natural-language lists:
 *
 * ```
 * .letters::join last:{ and } <!-- A, B and C -->
 * ```
 *
 * @param iterable collection to join
 * @param separator inline content placed between adjacent elements
 * @param body inline content to output for each element. Accepts 1 parameter: the current element.
 *             If unset, each element is output as is
 * @param last inline content placed between the last two elements, in place of [separator].
 *             If unset, [separator] is used
 * @return the joined content, or nothing if the collection is empty
 * @wiki loops
 */
@QFunction
@LikelyChained
fun join(
    @Injected context: Context,
    iterable: Iterable<OutputValue<*>>,
    @LikelyNamed separator: InlineMarkdownContent = InlineMarkdownContent(listOf(Text(", "))),
    @Body @LikelyBody body: Lambda? = null,
    @LikelyNamed last: InlineMarkdownContent? = null,
): NodeValue {
    // Each output is converted to an inline node.
    val visitor = InlineNodeOutputValueVisitor(context)
    val outputs = iterable.map { value -> (body?.invokeDynamic(value) ?: value).accept(visitor) }

    val children =
        outputs.flatMapIndexed { index, output ->
            when (index) {
                0 -> listOf(output)
                outputs.lastIndex -> (last ?: separator).children + output
                else -> separator.children + output
            }
        }

    val content = if (children.isEmpty()) BlankNode else InlineMarkdownContent(children)
    return NodeValue(content)
}

/**
 * Repeats content a given number of times. This is a shorthand for `.foreach {1..N}`.
 *
 * The current iteration number, starting from 1, can be accessed via the body parameter.
 *
 * ```
 * .repeat {5}
 *     index:
 *     Iteration number .index
 * ```
 *
 * In implicit form:
 *
 * ```
 * .repeat {5}
 *     Iteration number .1
 * ```
 *
 * As with [forEach], the result is a collection with the output of each iteration.
 *
 * @param times number of times to repeat the content. If 0 or negative, nothing is displayed
 * @param body content to output at each iteration. Accepts 1 parameter: the iteration number, starting from 1
 * @return a collection with the output of each iteration
 * @wiki loops
 */
@QFunction
fun repeat(
    times: Int,
    @LikelyBody body: Lambda,
): IterableValue<OutputValue<*>> = forEach(Range(1, times), body)

/**
 * Defines a custom function that can be called later in the document.
 *
 * The function is available from its definition onward.
 * Functions defined in a file loaded via [include] are also available to the including file.
 *
 * ```
 * .function {myfunction}
 *     You have called this function!
 * ```
 *
 * The function can be called normally:
 *
 * ```
 * .myfunction
 * ```
 *
 * Parameters are declared by name in the first line of the body, followed by a colon.
 *
 * ```
 * .function {add}
 *     a b:
 *     This function has two parameters, `a` and `b`.
 * ```
 *
 * Arguments can be accessed as in a function call by name:
 *
 * ```
 * .function {greet}
 *     from to:
 *     **Hello .to** from .from
 * ```
 *
 * When calling the function, arguments can be positional, named, or a mix of both:
 *
 * ```
 * .greet {John} {world}
 * ```
 *
 * ```
 * .greet from:{John} to:{world}
 * ```
 *
 * A parameter followed by `?` is optional. If the corresponding argument is not provided, its value is [none]:
 *
 * ```
 * .function {greet}
 *    from to?:
 *    **Hello .to** from .from
 * ```
 *
 * Functions such as [otherwise] help handle [none] values, for instance to provide a default value:
 *
 * ```
 * .function {greet}
 *    from to?:
 *    **Hello .to::otherwise {world}** from .from
 * ```
 *
 * Defining a function with the name of an existing one replaces it,
 * unless overwriting is disabled via the `--forbid-function-overwriting` command-line option.
 *
 * @param name name of the function, used to call it
 * @param body content of the function. Its parameters, if any, must be declared by name in its first line
 * @throws IllegalStateException if a function with the same name already exists and overwriting is disabled
 * @wiki declaring-functions
 */
@QFunction
fun function(
    @Injected context: MutableContext,
    name: String,
    @Body body: Lambda,
): VoidValue {
    if (context.attachedPipeline?.options?.forbidFunctionOverwriting == true) {
        val existingFunction = context.getFunctionByName(name)
        if (existingFunction != null) {
            throw IllegalStateException(
                "Function ${existingFunction.signatureAsString()} already exists and function overwriting is turned off.",
            )
        }
    }

    body.recordDeclaredScope()

    declareFunctionFromLambda(context, name, body.explicitParameters) { call, args, _ ->
        // The final result is evaluated and returned as a dynamic, hence it can be used as any type.
        // The calling context is propagated so that dynamic value references within the lambda body
        // can resolve variables from the calling scope.
        body.invokeDynamic(args, callingContext = call.context)
    }

    return VoidValue
}

/**
 * Defines a custom function that extends an existing one by name, wrapping its output.
 *
 * Within the body, the original function is exposed as `.super`: calling it invokes the original
 * with the arguments the wrapper was called with. The body's explicit parameters, if any, must match
 * the original function's parameters by name and let the wrapper read those same arguments.
 * All wrapper parameters are optional, regardless of whether the original parameters are.
 *
 * ```
 * .function {greet}
 *     name:
 *     Hello, .name
 *
 * .extend {greet}
 *     .super::uppercase
 *
 * .greet {World}
 * ```
 *
 * > Output: `HELLO, WORLD`
 *
 * The wrapper can reference the original parameters by name to alter the behavior conditionally:
 *
 * ```
 * .extend {greet}
 *     name:
 *     .if {.name::equals {World}}
 *         .super::uppercase
 *     .ifnot {.name::equals {World}}
 *         .super
 * ```
 *
 * Because `.super` is the original function itself, it accepts the same arguments. Anything you pass
 * overrides the corresponding argument the wrapper was called with, while anything you leave out
 * falls through unchanged:
 *
 * ```
 * .extend {greet}
 *     name:
 *     .super name:{.name::uppercase}
 *
 * .greet {John}
 * ```
 *
 * > Output: `Hello, JOHN`
 *
 * If [condition] is defined, it is checked against every function call.
 * If the condition is not met, the call falls back to the original function definition.
 * The following snippets have identical behavior:
 *
 * - ```
 *   .extend {greet} where:{name: .name::equals {World}}
 *       name:
 *       .super::uppercase
 *   ```
 *
 * - ```
 *   .extend {greet}
 *       name:
 *       .if {.name::equals {World}}
 *           .super::uppercase
 *       .ifnot {.name::equals {World}}
 *           .super
 *   ```
 *
 * Function extension is the backbone of element styling, when extending primitive functions such as [heading].
 *
 * @param name name of the existing function to extend
 * @param condition optional condition to meet. Takes the same parameters as [body].
 *                  If the condition is not met, the call falls back to the original function definition
 * @param body wrapper content. Its explicit parameters, if any, must match the original function's
 *             parameter names. `.super` is implicitly available within the body
 * @throws IllegalArgumentException if no function named [name] exists, or if any explicit parameter
 *         does not match an original parameter
 * @wiki extending-functions
 */
@QFunction
fun extend(
    @Injected context: MutableContext,
    name: String,
    @Name("where") condition: Lambda? = null,
    @Body body: Lambda,
): VoidValue {
    extendFunction(context, name, condition, body)
    return VoidValue
}

/**
 * Defines a new variable or overwrites an existing one.
 *
 * The value is evaluated once, when the variable is defined: `.var {x} {.sum {1} {2}}` stores `3`.
 *
 * ```
 * .var {myvar} {0}
 * ```
 *
 * Variables can be referenced just like functions:
 *
 * ```
 * The variable has value .myvar
 * ```
 *
 * Variables can be reassigned in two ways:
 *
 * - By calling the variable as a function with one argument, which is the new value to assign:
 *   ```
 *   .myvar {42}
 *   ```
 *
 * - By calling this [variable] function again:
 *   ```
 *   .var {myvar} {42}
 *   ```
 *
 * A variable defined inside a body, such as within [forEach] or [function], is not visible outside of it.
 * Reassigning a variable defined outside, instead, updates it everywhere.
 *
 * @param name name of the variable, used to reference it
 * @param value value to assign. It can be any value, including Markdown content, collections, and dictionaries
 * @wiki variables
 */
@QFunction
@Name("var")
fun variable(
    @Injected context: MutableContext,
    name: String,
    value: DynamicValue,
): VoidValue {
    val libraryName = CUSTOM_FUNCTION_LIBRARY_NAME_PREFIX + name

    fun containsVariable(libraries: Iterable<Library>) = libraries.any { it.name == libraryName }

    fun removeVariable(context: MutableContext) {
        context.functionScope.remove { it.name == libraryName }
    }

    // Attempt to find an existing owner context that already contains the variable,
    // in case `context` is nested and the owner is up the hierarchy.
    // If null, either the variable is new or the owner is the root context (because `context` would not be a ScopeContext).
    // The predicate is non-destructive: it only checks for existence without removing,
    // as removal side effects during scanning would corrupt contexts that propagated
    // libraries from a calling scope (e.g. via Lambda.invokeDynamic's callingContext).
    val potentialOwnerContext: MutableContext? =
        // Scan contexts upwards until the root.
        // The last one to contain a matching variable name is the owner of the variable.
        (context as? ScopeContext)?.lastParentOrNull {
            it is MutableContext && containsVariable(it.libraries)
        } as? MutableContext

    // If an owner has been found, that context is the target context. Otherwise, it is the current one.
    val targetContext: MutableContext = potentialOwnerContext ?: context

    // Remove the old variable from the target context, if present, to avoid duplicates and ensure the new value is used.
    removeVariable(targetContext)

    // Also remove from the current context if it holds a separate copy
    // (e.g. propagated from a calling scope).
    if (targetContext !== context) {
        removeVariable(context)
    }

    // In case the value contains function calls, it is evaluated to a value.
    val evaluated: OutputValue<*> = ValueFactory.eval(value, targetContext)

    // A variable can be seen as two functions:
    // - A parameter-less getter that returns the value
    // - A one-parameter setter that assigns a new value
    // These two functions are merged into a single one that works via an optional argument, acting both as getter and setter.
    return function(
        targetContext,
        name,
        Lambda(context, explicitParameters = listOf(LambdaParameter("value", isOptional = true))) { args, _ ->
            if (args.isEmpty() || args.first() is NoneValue) {
                // Getter
                evaluated
            } else {
                // Setter
                val newValue =
                    args.first().let { it as? DynamicValue ?: DynamicValue(it) } // Wrapping the value if needed.
                variable(targetContext, name, newValue)
            }
        },
    )
}

/**
 * Gives a temporary name to a value, available only inside the body.
 * This is useful to avoid repeating a long expression.
 *
 * ```
 * .let {world}
 *     item:
 *     Hello, .item
 * ```
 *
 * In implicit form:
 *
 * ```
 * .let {world}
 *    Hello, .1
 * ```
 *
 * @param value value to name
 * @param body content to evaluate. Accepts 1 parameter: [value] itself
 * @return the output of [body]
 * @wiki let
 */
@QFunction
fun let(
    value: DynamicValue,
    @Body body: Lambda,
): OutputValue<*> = body.invokeDynamic(value)

/**
 * Outputs an invisible element, which forces the surrounding content to be displayed as Markdown.
 *
 * Use it as a workaround at the beginning of a body, such as in [function], [if] or [forEach],
 * when the output is unexpectedly displayed as a plain value instead of formatted content.
 *
 * @return an invisible element
 */
@QFunction
fun node(): NodeValue = BlankNode.wrappedAsValue()

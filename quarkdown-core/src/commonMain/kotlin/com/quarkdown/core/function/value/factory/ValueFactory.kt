package com.quarkdown.core.function.value.factory

import com.quarkdown.core.RUNTIME_ERROR_EXIT_CODE
import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.ast.InlineMarkdownContent
import com.quarkdown.core.ast.MarkdownContent
import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.base.block.Newline
import com.quarkdown.core.ast.base.block.list.ListBlock
import com.quarkdown.core.ast.base.inline.PlainTextNode
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context
import com.quarkdown.core.context.MutableContext
import com.quarkdown.core.document.size.Size
import com.quarkdown.core.document.size.Sizes
import com.quarkdown.core.function.error.NoSuchElementException
import com.quarkdown.core.function.expression.ComposedExpression
import com.quarkdown.core.function.expression.Expression
import com.quarkdown.core.function.expression.SafeExpression
import com.quarkdown.core.function.expression.eval
import com.quarkdown.core.function.quarkdownName
import com.quarkdown.core.function.reflect.FromDynamicType
import com.quarkdown.core.function.value.BooleanValue
import com.quarkdown.core.function.value.DictionaryValue
import com.quarkdown.core.function.value.DynamicValue
import com.quarkdown.core.function.value.EnumValue
import com.quarkdown.core.function.value.GeneralCollectionValue
import com.quarkdown.core.function.value.InlineMarkdownContentValue
import com.quarkdown.core.function.value.IterableValue
import com.quarkdown.core.function.value.LambdaValue
import com.quarkdown.core.function.value.MarkdownContentValue
import com.quarkdown.core.function.value.NodeValue
import com.quarkdown.core.function.value.NumberValue
import com.quarkdown.core.function.value.ObjectValue
import com.quarkdown.core.function.value.OrderedCollectionValue
import com.quarkdown.core.function.value.OutputValue
import com.quarkdown.core.function.value.StringValue
import com.quarkdown.core.function.value.UnorderedCollectionValue
import com.quarkdown.core.function.value.Value
import com.quarkdown.core.function.value.data.EvaluableString
import com.quarkdown.core.function.value.data.Lambda
import com.quarkdown.core.function.value.data.LambdaSource
import com.quarkdown.core.function.value.data.Range
import com.quarkdown.core.function.value.factory.ValueFactory.eval
import com.quarkdown.core.function.value.factory.ValueFactory.expression
import com.quarkdown.core.function.value.factory.ValueFactory.iterable
import com.quarkdown.core.function.value.factory.ValueFactory.lambda
import com.quarkdown.core.function.value.factory.ValueFactory.range
import com.quarkdown.core.function.value.factory.ValueFactory.safeExpression
import com.quarkdown.core.function.value.factory.ValueFactory.size
import com.quarkdown.core.lexer.Lexer
import com.quarkdown.core.lexer.Token
import com.quarkdown.core.lexer.scan.withoutComments
import com.quarkdown.core.misc.color.Color
import com.quarkdown.core.misc.color.decoder.decode
import com.quarkdown.core.parser.walker.lambda.LambdaParser
import com.quarkdown.core.pipeline.Pipeline
import com.quarkdown.core.pipeline.error.PipelineException
import com.quarkdown.core.pipeline.error.UnattachedPipelineException
import com.quarkdown.core.pipeline.stage.PipelineStage
import com.quarkdown.core.pipeline.stage.SharedPipelineData
import com.quarkdown.core.pipeline.stage.thenOptionally
import com.quarkdown.core.pipeline.stages.FunctionCallExpansionStage
import com.quarkdown.core.pipeline.stages.ParsingStage
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.removePrefix
import com.quarkdown.core.util.iterator
import com.quarkdown.core.util.node.conversion.list.MarkdownListToCollectionValue
import com.quarkdown.core.util.node.conversion.list.MarkdownListToDictionaryValue
import kotlin.collections.map

/**
 * Prefix that forces a generic expression to be parsed as a lambda block.
 * @see ValueFactory.expression
 */
private const val EXPRESSION_FORCE_LAMBDA_PREFIX = "@lambda "

/**
 * Pre-compiled regex for splitting whitespace-separated size values.
 */
private val WHITESPACE_REGEX = "\\s+".toRegex()

/**
 * Factory of [Value] wrappers from raw data.
 * @see com.quarkdown.core.function.reflect.FromDynamicType
 */
object ValueFactory {
    /**
     * @param raw raw value to convert to a string value
     * @return a new string value that wraps [raw]
     */
    @FromDynamicType(String::class)
    fun string(raw: Any) = StringValue(raw.toString())

    /**
     * @param raw raw value to convert to a number value
     * @return a new number value that wraps [raw]'s integer (if possible) or float value
     * @throws IllegalRawValueException if [raw] is not a valid numeric value
     */
    @FromDynamicType(Number::class)
    fun number(raw: Any): NumberValue =
        when (raw) {
            is Number -> {
                NumberValue(raw)
            }

            else -> {
                raw
                    .toString()
                    .let { it.toIntOrNull() ?: it.toFloatOrNull() }
                    ?.let { NumberValue(it) }
                    ?: throw IllegalRawValueException("Not a numeric value", raw)
            }
        }

    /**
     * @param raw raw value to convert to a boolean value.
     *            `true`,`yes` -> `true`,
     *            `false`,`no` -> `false`
     * @return a new boolean value that wraps [raw]'s boolean value, or `null` if [raw] does not represent a boolean
     * @throws IllegalRawValueException if [raw] is not a valid boolean value
     */
    @FromDynamicType(Boolean::class)
    fun boolean(raw: Any): BooleanValue =
        when (raw) {
            is Boolean -> {
                BooleanValue(raw)
            }

            else -> {
                when (raw.toString().lowercase()) {
                    "true", "yes" -> BooleanValue(true)
                    "false", "no" -> BooleanValue(false)
                    else -> throw IllegalRawValueException("Not a valid boolean value", raw)
                }
            }
        }

    /**
     * @param raw raw value to convert to a range value.
     *            The format is `x..y`, where `x` and `y` are integers that specify start and end of the range.
     *            Both start and end can be omitted to represent an open/infinite value on that end.
     * @return a new range value that wraps the parsed content of [raw]
     * @throws IllegalRawValueException if the value is an invalid range
     * @see iterable
     */
    @FromDynamicType(Range::class)
    fun range(raw: Any): ObjectValue<Range> {
        if (raw is Range) return ObjectValue(raw)

        val rawString = raw.toString()

        // Matches 'x..y', where both x and y are optional integers.
        val regex = "(\\d+)?\\.\\.(\\d+)?".toRegex()

        // If the raw value does not represent a range, an error is thrown.
        if (!regex.matches(rawString)) {
            throw IllegalRawValueException("Invalid range", raw)
        }

        val groups =
            regex
                .find(rawString)
                ?.groupValues
                ?.asSequence()
                ?.iterator(consumeAmount = 1)

        // Start of the range. If null (= not present), the range is open on the left end.
        val start = groups?.next()
        // End of the range. If null (= not present), the range is open on the right end.
        val end = groups?.next()

        // Indexes start from 1:
        // 2..5 maps to Range(1, 4)
        val range =
            Range(
                start?.toIntOrNull(),
                end?.toIntOrNull(),
            )

        return ObjectValue(range)
    }

    /**
     * @param raw raw value to convert to a size value.
     *            The format is `Xunit`, where `X` is a number (integer or floating point)
     *            and `unit` is one of the following: `px`, `pt`, `cm`, `mm`, `in`, `em`, `%`.
     *            If not specified, `px` is assumed.
     * @return a new size value that wraps the parsed content of [raw].
     * @throws IllegalRawValueException if the value is an invalid size
     */
    @FromDynamicType(Size::class)
    fun size(raw: Any): ObjectValue<Size> {
        if (raw is Size) return ObjectValue(raw)

        // All possible unit symbols.
        val symbolsRegex = Size.Unit.entries.joinToString("|") { it.symbol }
        // Matches value and unit, e.g. 10px, 12.5cm, -3in.
        val regex = "^(-?\\d+(?:\\.\\d+)?)($symbolsRegex)?$".toRegex()
        val groups =
            regex
                .find(raw.toString())
                ?.groupValues
                ?.asSequence()
                ?.iterator(consumeAmount = 1)

        // The value, which is required.
        val value = groups?.next()?.toDoubleOrNull() ?: throw IllegalRawValueException("Invalid size", raw)

        // The unit, which is optional and defaults to pixels.
        val rawUnit = groups.next()
        val unit = Size.Unit.entries.find { it.symbol.equals(rawUnit, ignoreCase = true) } ?: Size.Unit.PIXELS

        return ObjectValue(Size(value, unit))
    }

    /**
     * @param raw raw value to convert to a collection of sizes.
     * @see size for the treatment of each size
     * @throws IllegalRawValueException if the raw value contains a different amount of sizes than 1, 2 or 4,
     *                                  of if any of those values is an invalid size
     */
    @FromDynamicType(Sizes::class)
    fun sizes(raw: Any): ObjectValue<Sizes> {
        if (raw is Sizes) return ObjectValue(raw)

        val parts = raw.toString().split(WHITESPACE_REGEX)
        val iterator = parts.iterator()

        return ObjectValue(
            when (parts.size) {
                // Single size: all sides are the same.
                1 -> {
                    Sizes(all = size(iterator.next()).unwrappedValue)
                }

                // Two sizes: vertical and horizontal.
                2 -> {
                    Sizes(
                        vertical = size(iterator.next()).unwrappedValue,
                        horizontal = size(iterator.next()).unwrappedValue,
                    )
                }

                // Four sizes: top, right, bottom, left.
                4 -> {
                    Sizes(
                        top = size(iterator.next()).unwrappedValue,
                        right = size(iterator.next()).unwrappedValue,
                        bottom = size(iterator.next()).unwrappedValue,
                        left = size(iterator.next()).unwrappedValue,
                    )
                }

                else -> {
                    throw IllegalRawValueException("Invalid top-right-bottom-left sizes", raw)
                }
            },
        )
    }

    /**
     * @param raw raw value to convert to a color value, case-insensitive.
     *            Can be a hex value starting by `#` (e.g. `#FF0000`) or a color name (e.g. `red`).
     * @return a new color value that wraps the parsed content of [raw]
     * @throws IllegalRawValueException if the value is an invalid color
     */
    @FromDynamicType(Color::class)
    fun color(raw: Any): ObjectValue<Color> {
        if (raw is Color) return ObjectValue(raw)

        return Color.decode(raw.toString())?.let(::ObjectValue)
            ?: throw IllegalRawValueException("Not a valid color", raw)
    }

    /**
     * @param raw raw value to convert to an enum value
     * @param values enum values pool to pick the output value from
     * @return the value whose name matches (ignoring case and with `_`s removed) with [raw]
     * @throws IllegalRawValueException if no value matches [raw]
     */
    fun enum(
        raw: Any,
        values: Array<Enum<*>>,
    ): EnumValue =
        when (raw) {
            is Enum<*> -> {
                EnumValue(raw)
            }

            else -> {
                values
                    .find { it.quarkdownName.equals(raw.toString(), ignoreCase = true) }
                    ?.let { EnumValue(it) }
                    ?: throw NoSuchElementException(raw, values)
            }
        }

    /**
     * Generates an [EvaluableString].
     * Contrary to [String], an [EvaluableString] natively supports function calls and scripting evaluation.
     * @param raw raw value to convert to a string expression
     * @param context context to evaluate the raw value in
     * @return a new string expression value that wraps the evaluated content of [raw]
     * @see eval for the evaluation process
     */
    @FromDynamicType(EvaluableString::class, requiresContext = true)
    fun evaluableString(
        raw: Any,
        context: Context,
    ): ObjectValue<EvaluableString> =
        ObjectValue(
            EvaluableString(
                eval(raw.toString(), context).unwrappedValue.toString(),
            ),
        )

    /**
     * @param lexer lexer to use to tokenize content
     * @param context context to retrieve the pipeline from, which allows parsing and function expansion
     * @param expandFunctionCalls whether enqueued function calls should be expanded instantly
     * @return a new value that wraps the root of the produced AST
     */
    fun markdown(
        lexer: Lexer,
        context: Context,
        expandFunctionCalls: Boolean,
    ): MarkdownContentValue = markdown(context, expandFunctionCalls) { lexer.tokenize() }

    /**
     * @param context context to retrieve the pipeline from, which allows parsing and function expansion
     * @param expandFunctionCalls whether enqueued function calls should be expanded instantly
     * @param tokens supplier of the tokens to parse, given the pipeline linked to [context]
     * @return a new value that wraps the root of the produced AST
     */
    private fun markdown(
        context: Context,
        expandFunctionCalls: Boolean,
        tokens: (Pipeline) -> Sequence<Token>,
    ): MarkdownContentValue {
        // Retrieving the pipeline linked to the context.
        val pipeline = context.attachedPipeline ?: throw UnattachedPipelineException()

        context as MutableContext

        val sharedData = SharedPipelineData(pipeline = pipeline, context = context)

        val parsing: PipelineStage<Sequence<Token>, AstRoot> =
            ParsingStage thenOptionally FunctionCallExpansionStage.takeIf { expandFunctionCalls }

        val root: AstRoot = parsing.execute(tokens(pipeline), sharedData)

        return MarkdownContentValue(MarkdownContent(root.children))
    }

    /**
     * @param raw string input to parse into a sub-AST
     * @param context context to retrieve the pipeline from, which allows tokenization and parsing of the input
     * @return a new value that wraps the root of the produced AST, containing both block and inline content
     */
    @FromDynamicType(MarkdownContent::class, requiresContext = true)
    fun blockMarkdown(
        raw: Any,
        context: Context,
    ): MarkdownContentValue =
        when (val code = raw.unwrapRawCode()) {
            is MarkdownContent -> {
                MarkdownContentValue(code)
            }

            is Node -> {
                MarkdownContentValue(MarkdownContent(listOf(code)))
            }

            else -> {
                markdown(
                    context.flavor.lexerFactory.newBlockLexer(code.asSourceInput()),
                    context,
                    expandFunctionCalls = true,
                )
            }
        }

    /**
     * @param raw string input to parse into a sub-AST
     * @param context context to retrieve the pipeline from, which allows tokenization and parsing of the input
     * @return a new value that wraps the root of the produced AST, containing inline content only
     */
    @FromDynamicType(InlineMarkdownContent::class, requiresContext = true)
    fun inlineMarkdown(
        raw: Any,
        context: Context,
    ): InlineMarkdownContentValue =
        when (val code = raw.unwrapRawCode()) {
            is InlineMarkdownContent -> {
                InlineMarkdownContentValue(code)
            }

            is Node -> {
                InlineMarkdownContentValue(InlineMarkdownContent(listOf(code)))
            }

            else -> {
                markdown(
                    context.flavor.lexerFactory.newInlineLexer(code.asSourceInput()),
                    context,
                    expandFunctionCalls = true,
                ).adapt()
            }
        }

    /**
     * Given a list block as a raw Markdown content, parsed and extracts it.
     * @param raw Markdown input to parse
     * @param context context to retrieve the pipeline from
     * @param lazyErrorMessage function that returns the error message to show if the input is not a valid Markdown list
     * @return the [ListBlock] contained in the Markdown input
     * @throws IllegalRawValueException if [raw] is not a valid Markdown list
     */
    private fun extractList(
        raw: Any,
        context: Context,
        lazyErrorMessage: () -> String,
    ): ListBlock {
        val content = blockMarkdown(raw, context).unwrappedValue
        return content.children.singleOrNull { it !is Newline } as? ListBlock
            ?: throw IllegalRawValueException("${lazyErrorMessage()} (the only element must be a Markdown list)", raw)
    }

    /**
     * @param raw string input to parse the expression from
     * @param context context to retrieve the pipeline from
     * @return a new [IterableValue] from the raw expression. It can also be a [Range].
     * @throws IllegalRawValueException if [raw] cannot be converted to an iterable
     * @see range
     */
    @Suppress("UNCHECKED_CAST")
    @FromDynamicType(Iterable::class, requiresContext = true)
    fun iterable(
        raw: Any,
        context: Context,
    ): IterableValue<*> {
        when (raw) {
            is Range -> return raw.toCollection()
            is List<*> -> return OrderedCollectionValue(raw as List<OutputValue<*>>)
            is Set<*> -> return UnorderedCollectionValue(raw as Set<OutputValue<*>>)
            is Iterable<*> -> return GeneralCollectionValue(raw as Iterable<OutputValue<*>>)
            is Map<*, *> -> return dictionary(raw, context).adapt()
        }

        // A range is a suitable numeric iterable value.
        try {
            val range = range(raw)
            return range.unwrappedValue.toCollection()
        } catch (_: IllegalRawValueException) {
            // The raw value is not a range.
        }

        val rawString = raw.toString()

        // The expression is evaluated into an iterable.
        val value = expression(rawString, context)?.eval() ?: return OrderedCollectionValue(emptyList())

        fun fromMarkdownList() =
            this.extractList(raw, context) { "Not an iterable" }.let {
                MarkdownListToCollectionValue.viaValueFactory(it, context).convert()
            }

        return value as? IterableValue<*>
            ?: (value as? DictionaryValue<*>)?.adapt() // A dictionary is an iterable of key-value pairs.
            ?: fromMarkdownList() // A Markdown list is a valid iterable.
    }

    /**
     * Converts a raw string input to a dictionary value.
     * A dictionary is a collection of key-value pairs,
     * where keys are strings and values can be expressed in two ways:
     * - Inline, in the format `- key: value`.
     * - Nested dictionaries, in the format:
     *   ```
     *   - key
     *     - value
     *   ```
     *
     * Dictionary example, of type `DictionaryValue<DictionaryValue<StringValue>>`:
     * ```
     * - keyA:
     *   - keyAA: valueAA
     * - keyB:
     *   - keyBA: valueBA
     *   - keyBB: valueBB
     * - keyC:
     *   - keyCA: valueCA
     * ```
     * @param raw string input to parse the dictionary from
     * @param context context to retrieve the pipeline from
     * @return a new [DictionaryValue] from the raw input
     * @throws IllegalRawValueException if the raw input cannot be converted to a dictionary
     * @see MarkdownListToDictionaryValue
     */
    @Suppress("UNCHECKED_CAST")
    @FromDynamicType(Map::class, requiresContext = true)
    fun dictionary(
        raw: Any,
        context: Context,
    ): DictionaryValue<*> {
        (raw as? Map<String, OutputValue<*>>)?.let { return DictionaryValue(it.toMutableMap()) }

        val list = this.extractList(raw, context) { "Not a dictionary" }
        return MarkdownListToDictionaryValue.viaValueFactory(list, context).convert()
    }

    /**
     * Converts a raw string input to a lambda value.
     * Lambda example: `param1 param2: Hello, .param1 and .param2!`
     * @param raw string input to parse the lambda from
     * @return a new [LambdaValue] from the raw input
     * @see LambdaParser
     */
    @FromDynamicType(Lambda::class, requiresContext = true)
    fun lambda(
        raw: Any,
        context: Context,
    ): LambdaValue {
        if (raw is Lambda) return LambdaValue(raw)

        // The `@lambda` prefix is no longer required, but is tolerated for backward compatibility.
        val input = raw.asSourceInput()
        val effective = input.removePrefix(EXPRESSION_FORCE_LAMBDA_PREFIX) ?: input
        val (parameters, body, parameterLocations) =
            LambdaParser.parse(effective, expandedFrom = context.attributes.sourceLocations.currentExpansion)

        return LambdaValue(
            Lambda(
                context,
                explicitParameters = parameters,
                source = LambdaSource(effective, body, parameterLocations),
            ) { _, newContext ->
                // The body (as a raw code snippet) is evaluated in the context of the lambda
                // which is a fork of the original one.
                // Parameters-arguments count match is checked later.
                // Here we assume the match is correct.
                // Check Lambda#invokeDynamic for more details.
                eval(body, newContext)
            },
        )
    }

    /**
     * Evaluates a dynamic expression from a raw string input.
     * Special case: if the raw string starts with `@lambda`, the content is parsed as a [lambda] value.
     * This is generally an *unsafe* expression, as evaluating it may throw an [com.quarkdown.core.function.error.internal.InvalidExpressionEvalException].
     * See [safeExpression] for a fallback mechanism.
     * @param raw either an [Expression] or a string input that may contain both static values and function calls (e.g. `"2 + 2 is .sum {2} {2}"`)
     * @param context context to retrieve the pipeline from
     * @return if [raw] is an [Expression], it is returned, otherwise returns the expression from the string input
     * (in the previous example: `ComposedExpression(DynamicValue("2 + 2 is "), FunctionCall(sum, 2, 2))`)
     */
    private fun expression(
        raw: Any,
        context: Context,
    ): Expression? {
        val code = raw.unwrapRawCode()
        if (code is Expression) return code

        val rawCode = code.asSourceInput().withoutComments()

        if (rawCode.isEmpty()) return DynamicValue("")

        // If the raw code starts with `@lambda`, the content is force-parsed as a lambda.
        rawCode.removePrefix(EXPRESSION_FORCE_LAMBDA_PREFIX)?.let { lambdaRaw ->
            return lambda(lambdaRaw, context)
        }

        // The content of the argument is tokenized to distinguish static values (string/number/...)
        // from nested function calls, which are also expressions.
        // Tokens are memoized, as the same expression may be evaluated many times, e.g. in a loop.
        val components =
            markdown(context, expandFunctionCalls = false) { pipeline ->
                pipeline.expressionTokens.getOrLex(rawCode)
            }.unwrappedValue.children

        if (components.isEmpty()) return null

        // Static text alone is the input's text: the value remembers the input, so that it is read in place if parsed.
        (components.singleOrNull() as? PlainTextNode)
            ?.takeIf { it.text == rawCode.text }
            ?.let { return DynamicValue(it.text).also { value -> value.origin = rawCode } }

        /**
         * @param node to convert
         * @return an expression that matches the node type
         */
        fun nodeToExpression(node: Node): Expression =
            when (node) {
                is PlainTextNode -> DynamicValue(node.text)

                // The actual type is determined later.
                is FunctionCallNode -> context.resolveUnchecked(node)

                // Function existence is checked later.

                else -> throw IllegalArgumentException("Unexpected node $node in expression $raw")
            }

        // Nodes are mapped to expressions.
        return ComposedExpression(expressions = components.map(::nodeToExpression))
    }

    /**
     * Evaluates a dynamic expression from a raw string input.
     * This is a safe expression, meaning that if an [com.quarkdown.core.function.error.internal.InvalidExpressionEvalException] is caught while
     * evaluating it, the expression is discarded and a fallback expression is used.
     * @see expression
     * @see SafeExpression
     */
    fun safeExpression(
        raw: Any,
        context: Context,
        fallback: () -> Expression = { blockMarkdown(raw, context) },
    ): Expression {
        val expression = expression(raw, context) ?: return fallback()
        return SafeExpression(expression, fallback)
    }

    /**
     * Evaluates an expression from a raw string input.
     * @param raw string input that may contain both static values and function calls (e.g. `"2 + 2 is .sum {2} {2}"`)
     * @param context context to retrieve the pipeline from
     * @param fallback value to return if the expression is invalid or an error occurs during the evaluation.
     * A common example of an invalid expression evaluation is when a [NodeValue] is present in a [ComposedExpression], hence the expected output is a pure Markdown output node.
     * The fallback function defaults to returning a block-Markdown content node.
     * @return the result of the evaluation of the expression (in the previous example: `ComposedExpression(DynamicValue("2 + 2 is "), FunctionCall(sum, 2, 2))`),
     *         or the result of the fallback function if the expression is invalid
     */
    fun eval(
        raw: Any,
        context: Context,
        fallback: () -> Expression = { blockMarkdown(raw, context).asNodeValue() },
    ): OutputValue<*> {
        val expression =
            safeExpression(raw, context) {
                // All enqueued function calls are invalidated and discarded.
                (context as? MutableContext)?.dequeueAllFunctionCalls()
                fallback()
            }

        return expression.eval().let {
            it as? OutputValue<*>
                ?: throw PipelineException(
                    "The result of the expression is not a suitable OutputValue: $it",
                    RUNTIME_ERROR_EXIT_CODE,
                )
        }
    }

    /**
     * Executes the given block and returns its result, or `null` if the conversion fails.
     * @param block the block to execute, which may throw `IllegalRawValueException`
     * @return the result of the block, or `null` if an exception occurs
     */
    fun <T : Value<*>> tryOrNull(block: ValueFactory.() -> T): T? =
        try {
            block()
        } catch (_: IllegalRawValueException) {
            null
        }

    /**
     * @return the raw code this value stands for, to be parsed: for a [DynamicValue] holding code, the input it was
     *         read from if known, otherwise its plain text or input; for any other value, the value itself
     */
    private fun Any.unwrapRawCode(): Any {
        if (this !is DynamicValue) return this
        return origin ?: content.takeIf { it is String || it is SourceInput } ?: this
    }

    /**
     * @return this value as an input to lex: itself if it is an input read in place from a source,
     *         otherwise its text, which is not part of any source
     */
    private fun Any.asSourceInput(): SourceInput = this as? SourceInput ?: SourceInput.of(toString())
}

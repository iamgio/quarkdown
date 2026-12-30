package com.quarkdown.lsp.completion.function

import com.quarkdown.lsp.pattern.QuarkdownPatterns
import com.quarkdown.quarkdoc.reader.DocsFunction
import com.quarkdown.quarkdoc.reader.DocsParameter

// Constants for the LSP snippet format.
private const val INSERTION_START = "\${"
private const val INSERTION_DELIMITER = ":"
private const val INSERTION_END = "}"
private const val CHOICE_DELIMITER = "|"
private const val CHOICE_SEPARATOR = ","

/**
 * Separator between adjacent inline arguments.
 */
private const val INLINE_ARGUMENT_SEPARATOR = " "

/**
 * Provider of function call snippets for completion, following the LSP snippet grammar.
 */
object FunctionCallInsertionSnippet {
    /**
     * Generates a snippet for a function call in the format accepted by LSP.
     *
     * Adapts to [context]:
     * - Emits only the bare name when [CallInsertionContext.hasFollowingContent] is set or when no parameters are emitted.
     * - In block context, emits inline parameters before the body parameter (with an optional-params tabstop before the newline
     *   if any non-body parameter is optional), omitting the body parameter when [CallInsertionContext.hasFollowingBody] is set.
     * - In inline context, emits all required/body parameters inline in declaration order, naming any parameter
     *   preceded by a skipped optional or named parameter.
     *
     * @param function the function to generate the snippet from
     * @param context surrounding call context controlling snippet shape
     * @return the function call snippet
     */
    fun forFunction(
        function: DocsFunction,
        context: CallInsertionContext = CallInsertionContext(),
    ): String {
        if (context.hasFollowingContent) return function.name

        val baseParams = if (context.chained) function.parameters.drop(1) else function.parameters
        if (baseParams.none { !it.isOptional || it.isLikelyBody }) return function.name

        return if (context.inline) {
            buildInlineFunctionSnippet(function.name, baseParams)
        } else {
            buildBlockFunctionSnippet(function.name, baseParams, omitBody = context.hasFollowingBody)
        }
    }

    private fun buildBlockFunctionSnippet(
        name: String,
        baseParams: List<DocsParameter>,
        omitBody: Boolean,
    ): String {
        val bodyParam = baseParams.firstOrNull { it.isLikelyBody }
        val nonBodyParams = if (bodyParam != null) baseParams.filter { it !== bodyParam } else baseParams

        var insertionIndex = 1
        var hasSkippedOptional = false
        var hasEmittedNamed = false
        val inlineArgs = mutableListOf<String>()

        for (param in nonBodyParams) {
            if (param.isOptional) {
                hasSkippedOptional = true
                continue
            }
            val named = param.isLikelyNamed || hasSkippedOptional || hasEmittedNamed
            if (named) hasEmittedNamed = true
            inlineArgs +=
                forParameter(
                    param,
                    alwaysNamed = named,
                    insertionIndex = insertionIndex++,
                    insertionPlaceholder = param.name,
                )
        }

        return buildString {
            append(name)
            if (inlineArgs.isNotEmpty()) {
                append(INLINE_ARGUMENT_SEPARATOR)
                append(inlineArgs.joinToString(separator = INLINE_ARGUMENT_SEPARATOR))
            }
            if (bodyParam != null && !omitBody) {
                if (nonBodyParams.any { it.isOptional }) {
                    append(INSERTION_START)
                    append(insertionIndex++)
                    append(INSERTION_DELIMITER)
                    append(INSERTION_END)
                }
                append(
                    forParameter(
                        bodyParam,
                        alwaysNamed = false,
                        insertionIndex = insertionIndex,
                        insertionPlaceholder = bodyParam.name,
                        allowBodySyntax = true,
                    ),
                )
            }
        }
    }

    private fun buildInlineFunctionSnippet(
        name: String,
        baseParams: List<DocsParameter>,
    ): String {
        var insertionIndex = 1
        var hasSkippedOptional = false
        var hasEmittedNamed = false
        val inlineArgs = mutableListOf<String>()

        for (param in baseParams) {
            if (param.isOptional && !param.isLikelyBody) {
                hasSkippedOptional = true
                continue
            }
            val named = param.isLikelyNamed || hasSkippedOptional || hasEmittedNamed
            if (named) hasEmittedNamed = true
            inlineArgs +=
                forParameter(
                    param,
                    alwaysNamed = named,
                    insertionIndex = insertionIndex++,
                    insertionPlaceholder = param.name,
                )
        }

        return buildString {
            append(name)
            if (inlineArgs.isNotEmpty()) {
                append(INLINE_ARGUMENT_SEPARATOR)
                append(inlineArgs.joinToString(separator = INLINE_ARGUMENT_SEPARATOR))
            }
        }
    }

    /**
     * Generates a snippet for a function parameter in the format accepted by LSP.
     *
     * Uses LSP choice syntax (`${n|a,b,c|}`) when [DocsParameter.allowedValues] is non-empty,
     * and placeholder syntax (`${n:placeholder}`) otherwise.
     *
     * @param parameter the parameter to generate the snippet from
     * @param alwaysNamed whether the parameter should always be treated as named if inline
     * @param insertionIndex the index of the insertion point in the snippet
     * @param insertionPlaceholder the placeholder text to insert at the insertion point
     * @param allowBodySyntax whether a [DocsParameter.isLikelyBody] parameter may emit indented body syntax
     * @return the function parameter snippet
     */
    fun forParameter(
        parameter: DocsParameter,
        alwaysNamed: Boolean,
        insertionIndex: Int = 1,
        insertionPlaceholder: String = "",
        allowBodySyntax: Boolean = false,
    ): String =
        with(QuarkdownPatterns.FunctionCall) {
            val allowedValues = parameter.allowedValues?.takeIf { it.isNotEmpty() }
            val insertion =
                if (allowedValues != null) {
                    val choices = allowedValues.joinToString(separator = CHOICE_SEPARATOR, transform = ::escapeChoiceValue)
                    "$INSERTION_START$insertionIndex$CHOICE_DELIMITER$choices$CHOICE_DELIMITER$INSERTION_END"
                } else {
                    val escapedPlaceholder = escapePlaceholder(insertionPlaceholder)
                    "$INSERTION_START$insertionIndex$INSERTION_DELIMITER$escapedPlaceholder$INSERTION_END"
                }

            val inlineArgument = ARGUMENT_BEGIN + insertion + ARGUMENT_END

            when {
                allowBodySyntax && parameter.isLikelyBody -> {
                    "\n" + CONVENTIONAL_BODY_INDENT + insertion
                }

                alwaysNamed || parameter.isLikelyNamed -> {
                    parameter.name + NAMED_ARGUMENT_DELIMITER + inlineArgument
                }

                else -> {
                    inlineArgument
                }
            }
        }

    /**
     * Escapes `\`, `|`, and `,` for LSP snippet choice elements (`${n|a,b|}`).
     */
    private fun escapeChoiceValue(value: String): String =
        buildString(value.length) {
            for (ch in value) {
                if (ch == '\\' || ch == '|' || ch == ',') {
                    append('\\')
                }
                append(ch)
            }
        }

    /**
     * Escapes `\`, `}`, and `$` for LSP snippet placeholders (`${n:text}`).
     */
    private fun escapePlaceholder(value: String): String =
        buildString(value.length) {
            for (ch in value) {
                if (ch == '\\' || ch == '}' || ch == '$') {
                    append('\\')
                }
                append(ch)
            }
        }
}

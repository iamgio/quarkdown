package com.quarkdown.core.parser.walker.funcall

import com.github.h0tk3y.betterParse.combinators.and
import com.github.h0tk3y.betterParse.combinators.map
import com.github.h0tk3y.betterParse.combinators.oneOrMore
import com.github.h0tk3y.betterParse.combinators.optional
import com.github.h0tk3y.betterParse.combinators.or
import com.github.h0tk3y.betterParse.combinators.unaryMinus
import com.github.h0tk3y.betterParse.combinators.zeroOrMore
import com.github.h0tk3y.betterParse.grammar.Grammar
import com.github.h0tk3y.betterParse.lexer.literalToken
import com.github.h0tk3y.betterParse.lexer.regexToken
import com.github.h0tk3y.betterParse.lexer.token
import com.quarkdown.core.function.call.FunctionCall
import com.quarkdown.core.lexer.scan.Matchers.unescapedMatch
import com.quarkdown.core.parser.BlockTokenParser
import com.quarkdown.core.parser.walker.WalkerPositions
import com.quarkdown.core.parser.walker.funcall.FunctionCallGrammar.Companion.ARGUMENT_BEGIN
import com.quarkdown.core.parser.walker.funcall.FunctionCallGrammar.Companion.ARGUMENT_END
import com.quarkdown.core.parser.walker.funcall.FunctionCallGrammar.Companion.IDENTIFIER_PATTERN
import com.quarkdown.core.source.trimEnd
import com.quarkdown.core.source.trimIndent

/**
 * Grammar that defines and parses a function call.
 * The output object is [WalkedFunctionCall], which will later be converted to a [FunctionCall] by [BlockTokenParser].
 *
 * The following is an example of a function call:
 * ```
 * .func {arg1} {arg2} name:{arg3}
 *   body argument line 1
 *   body argument line 2
 * ```
 *
 * On its own, the function call grammar is context-aware, as the argument are not subject to syntactic rules,
 * as they may represent Markdown content (argument type checking is performed in the function expansion stage of the pipeline instead, see [com.quarkdown.core.function.call.binding]).
 * In order to achieve context-awareness, this grammar is stateful and mutable, as it needs to know whether it is currently parsing the outer 'rigid' syntax or an argument.
 *
 * @param allowsBody whether the function call allows an indented body argument
 * @param positions converts the offsets of the walked text to positions and argument values to inputs
 */
class FunctionCallGrammar internal constructor(
    private val allowsBody: Boolean,
    private val positions: WalkerPositions,
) : Grammar<WalkedFunctionCall>() {
    /**
     * Whether the parser has begun parsing the actual function call.
     */
    private var began = false

    /**
     * Whether the parser is currently parsing an argument.
     * Set to true when an argument is being parsed and false when the argument ends.
     */
    private var inArg = false

    /**
     * The delimiters of the inline argument currently being parsed, or `null` if not parsing an inline argument.
     * Set when an argument begins and reset when it ends.
     */
    private var argumentDelimiters: ArgumentDelimiters? = null

    companion object {
        /**
         * The character that prefixes a function call.
         */
        const val BEGIN = '.'

        /**
         * The pattern for an identifier (function name or argument name).
         * An identifier may also be a number: see implicit lambda arguments for example.
         */
        const val IDENTIFIER_PATTERN = "[a-zA-Z][a-zA-Z0-9]*|[0-9]+"

        /**
         * The character that begins an inline argument.
         */
        const val ARGUMENT_BEGIN = '{'

        /**
         * The character that ends an inline argument.
         */
        const val ARGUMENT_END = '}'

        /**
         * The character that delimits a named argument.
         */
        const val NAMED_ARGUMENT_DELIMITER = ":"

        /**
         * The character that separates chained function calls.
         */
        const val CHAIN_SEPARATOR = "::"

        /**
         * The character that, at the end of a line, continues parsing arguments on the next line.
         */
        const val LINE_CONTINUATION = '\\'

        /**
         * Matcher of [IDENTIFIER_PATTERN], compiled once and shared by all grammar instances.
         */
        private val identifierMatcher = regexToken(IDENTIFIER_PATTERN)

        /**
         * Matcher of whitespace, compiled once and shared by all grammar instances.
         */
        private val whitespaceMatcher = regexToken("[ \\t]+")
    }

    /**
     * Token that matches the content of an inline (= non-body) argument.
     * This token has the highest priority in the grammar: if [inArg] is `true`,
     * this is the only viable token to match and other syntax rules are ignored.
     */
    private val argContent by token { string, position ->
        if (!inArg) return@token 0
        val delimiters = argumentDelimiters ?: return@token 0

        val length = delimiters.contentLength(string, position)

        if (length > 0) {
            inArg = false
        }

        length
    }

    /**
     * Token that matches the beginning of a function call.
     */
    private val begin by token { string, position ->
        unescapedMatch(string, position, BEGIN) {
            began = true
        }
    }

    /**
     * Token that matches whitespace, ignored between arguments
     */
    private val whitespace by token { string, position -> whitespaceMatcher.match(string, position) }

    /**
     * Token that matches a line continuation: a backslash followed by a newline,
     * optionally followed by leading whitespace on the next line.
     * This allows function call arguments to span multiple lines.
     *
     * For example:
     * ```
     * .container alignment:{center} \
     *            padding:{1px}
     * ```
     */
    private val lineContinuation by token { string, position ->
        if (inArg) return@token 0

        val isLineContinuation =
            string.getOrNull(position) == LINE_CONTINUATION &&
                string.getOrNull(position + 1) == '\n'

        if (!isLineContinuation) return@token 0

        // Consume `\`, `\n`, and optional leading whitespace on the next line.
        var length = 2 // LINE_CONTINUATION + newline
        while (string.getOrNull(position + length)?.let { it == ' ' || it == '\t' } == true) {
            length++
        }
        length
    }

    /**
     * Combinator that matches one or more whitespace or line continuation tokens.
     * Used as a separator between arguments, allowing arguments to span multiple lines.
     */
    private val argumentSeparator = oneOrMore(whitespace or lineContinuation)

    /**
     * Token that matches the beginning of an inline argument, in any of its [ArgumentDelimiters] variants.
     * Sets [inArg] to `true` and [argumentDelimiters] to the matched variant if found.
     * @see ARGUMENT_BEGIN
     */
    private val argumentBegin by token { string, position ->
        if (unescapedMatch(string, position, ARGUMENT_BEGIN) == 0) return@token 0

        if (!began) {
            began = true
            return@token 1
        }

        inArg = true

        ArgumentDelimiters
            .at(string, position)
            .also { argumentDelimiters = it }
            .begin.length
    }

    /**
     * Token that matches the end of an inline argument, in the variant of [argumentDelimiters].
     * Sets [inArg] to `false` and resets [argumentDelimiters] if found.
     * @see ARGUMENT_END
     */
    private val argumentEnd by token { string, position ->
        val end = argumentDelimiters?.end ?: ARGUMENT_END.toString()
        val length = unescapedMatch(string, position, end)

        if (length > 0) {
            inArg = false
            argumentDelimiters = null
        }

        length
    }

    /**
     * Token that matches the separator between chained function calls.
     * e.g. `foo::bar`.
     */
    private val chainSeparator by literalToken(CHAIN_SEPARATOR)

    /**
     * Token that matches the delimiter between an argument name and its value.
     * e.g. `name:{value}`.
     */
    private val argumentNameDelimiter by literalToken(NAMED_ARGUMENT_DELIMITER)

    /**
     * Token that matches an identifier (function name or argument name).
     * @see IDENTIFIER_PATTERN
     */
    private val identifier by token { string, position ->
        if (inArg) return@token 0
        identifierMatcher.match(string, position)
    }

    /**
     * Token that matches the content of a body argument.
     * A body argument is not wrapped in braces and must be consistently indented with at least two spaces or one tab.
     */
    private val bodyArgContent by token { string, position ->
        if (!allowsBody || inArg) return@token 0

        // Length of the body argument.
        var length = 0
        // Whether at least one indented line has been found.
        var found = false

        // Lines are scanned in place: the input may extend to the end of the document,
        // and copying it on each attempt would make lexing quadratic in document length.
        while (position + length <= string.length) {
            val lineStart = position + length
            val lineEnd = string.indexOf('\n', lineStart).takeIf { it >= 0 } ?: string.length
            val line = string.subSequence(lineStart, lineEnd)
            val hasIndent = line.startsWith("  ") || line.startsWith("\t")

            // Blank lines (even if not indented) are included in the body argument.
            // In order to be matched, however, the body argument must contain at least one non-blank indented line.

            if (line.isNotBlank()) {
                when {
                    hasIndent -> found = true
                    else -> break
                }
            }

            length += line.length
            if (string.getOrNull(length + position) != '\n') {
                break
            }
            length++ // Include line break in the character count.
        }

        when {
            found -> length
            else -> 0
        }
    }

    /**
     * Parses an inline argument.
     * An inline argument is wrapped in braces and may contain any kind of content.
     * @see argContent
     */
    private val argumentParser =
        (
            -optional(argumentSeparator) and
                // Optional named argument.
                optional(identifier and -argumentNameDelimiter) and
                argumentBegin and
                // Argument content.
                optional(argContent) and
                argumentEnd
        ) map { (name, begin, value, end) ->
            val delimiters = ArgumentDelimiters.ofBegin(begin.text)
            val contentStart = begin.offset + begin.length
            val content = positions.toInput(contentStart until (value?.let { it.offset + it.length } ?: contentStart))
            WalkedFunctionArgument(
                name = name?.text,
                value = delimiters.valueOf(content),
                range = positions.toPosition(begin.offset) until positions.toEndPosition(end.offset + end.length),
            )
        }

    /**
     * Parses a body argument.
     * @see bodyArgContent
     */
    private val bodyArgumentParser =
        bodyArgContent map { value ->
            value.text.takeUnless { it.isBlank() }?.let {
                val range = value.offset until value.offset + value.length
                WalkedFunctionArgument(
                    name = null,
                    value = positions.toInput(range).trimIndent().trimEnd(),
                    range = positions.toPosition(range.first) until positions.toEndPosition(range.last + 1),
                )
            }
        }

    /**
     * Parses a single function call.
     * A function call consists of a function name, inline arguments and an optional body argument.
     */
    private val callParser =
        (
            // Function name.
            identifier and
                // Inline arguments.
                zeroOrMore(argumentParser) and
                // Body argument.
                optional(-optional(argumentSeparator) and bodyArgumentParser)
        ) map { (id, args, body) ->
            WalkedFunctionCall(
                id.text,
                args,
                body,
            )
        }

    /**
     * Parses a chain of function calls, separated by [chainSeparator].
     * The result is an ordered linked list of [WalkedFunctionCall]s, and the first of them is returned.
     */
    private val chainCallParser =
        callParser and zeroOrMore(-optional(argumentSeparator) and -chainSeparator and callParser) map { (first, rest) ->
            var current = first
            for (next in rest) {
                current.next = next
                current = next
            }
            first
        }

    /**
     * Consumes an optional trailing line continuation (`\` + newline) at the end of a function call,
     * even when no arguments follow on the next line.
     * This extends the call's parsed range so that tools like the LSP can locate
     * the call from positions on the blank continuation line.
     */
    private val trailingLineContinuation = optional(optional(whitespace) and lineContinuation)

    /**
     * Entry point of the grammar.
     * Parses the whole chain of function calls.
     */
    override val rootParser =
        (-begin and chainCallParser and -trailingLineContinuation) or
            (-argumentBegin and -begin and chainCallParser and -argumentEnd)
}

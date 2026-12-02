package com.quarkdown.core.source

import com.quarkdown.core.ast.Node
import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.lexer.Token
import com.quarkdown.core.util.concurrentMapOf

/**
 * The [SourceLocation] of the nodes of an AST, which tells where each node was written
 * and which function calls led to it being parsed.
 *
 * Nodes are associated by identity, and know nothing about their location: a location is recorded
 * when a token is parsed into a node, from the token itself, which knows the input it was lexed from and
 * its position in that input's source. What the token cannot know is which call is being expanded, since
 * the same tokens may be parsed by several calls (for instance, a function body): that is the parse's frame,
 * which callers set for the duration of an expansion via [expanding].
 *
 * Parsing and function call expansion are sequential, hence so are recording and the changes of frame.
 * Lookups are safe from any thread.
 */
class SourceLocations {
    private val entries = concurrentMapOf<Node, Entry>()

    /**
     * Location of the function call being expanded, if any.
     */
    private var expandedFrom: SourceLocation? = null

    /**
     * @return the location of [node], or `null` if it has none.
     *         A node has no location if it was not parsed from a token, for example if a function built it natively,
     *         or if the same node stands for several places of the source, as a singleton does
     */
    operator fun get(node: Node): SourceLocation? = (entries[node] as? Entry.Located)?.location

    /**
     * Records the location of a node that was just parsed from a token.
     * A node recorded at two different places ends up with no location, since it has no single one.
     * A token whose input is unknown records nothing.
     * @param token token [node] was parsed from
     * @param node node to locate
     */
    fun record(
        token: Token,
        node: Node,
    ) {
        val input = token.data.input ?: return
        val extent = token.extent
        // A token at the end of input may cover the virtual newline, which is not part of the source.
        val end = minOf(extent.last + 1, input.end)
        val location = SourceLocation(input, minOf(extent.first, end), end, expandedFrom)
        entries[node] =
            when (entries[node]) {
                null, Entry.Located(location) -> Entry.Located(location)
                else -> Entry.Ambiguous
            }
    }

    /**
     * Runs [block], during which the recorded nodes are known to be produced by the expansion of [call].
     * @param call function call being expanded. If it has no location, the nodes belong to the call being expanded
     *             outside of [block], if any
     * @return the result of [block]
     */
    fun <T> expanding(
        call: FunctionCallNode,
        block: () -> T,
    ): T {
        val previous = expandedFrom
        expandedFrom = this[call] ?: previous
        try {
            return block()
        } finally {
            expandedFrom = previous
        }
    }

    /**
     * Gives [to] the location of [from], if it has one.
     * This is to be used when a node is replaced by another one that stands for the same portion of the source.
     */
    fun inherit(
        from: Node,
        to: Node,
    ) {
        entries[from]?.let { entries[to] = it }
    }

    /**
     * What is known about the location of a node.
     */
    private sealed interface Entry {
        /**
         * The node was recorded at a single place.
         */
        data class Located(
            val location: SourceLocation,
        ) : Entry

        /**
         * The node was recorded at several different places, hence it has no single location.
         */
        data object Ambiguous : Entry
    }
}

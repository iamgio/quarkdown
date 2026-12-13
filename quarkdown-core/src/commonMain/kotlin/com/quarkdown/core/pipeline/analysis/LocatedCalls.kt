package com.quarkdown.core.pipeline.analysis

import com.quarkdown.core.ast.quarkdown.FunctionCallNode
import com.quarkdown.core.context.Context
import com.quarkdown.core.function.call.FunctionCallArgument
import com.quarkdown.core.function.call.sourceInput
import com.quarkdown.core.source.Source
import com.quarkdown.core.source.SourceInput
import com.quarkdown.core.source.SourceLocation
import com.quarkdown.core.source.reaches

/**
 * A [FunctionCallNode] paired with its recorded [SourceLocation].
 */
internal class LocatedCall(
    val node: FunctionCallNode,
    val location: SourceLocation,
) {
    val length: Int
        get() = location.endExclusive - location.start

    /**
     * @return the argument of this call whose source input reaches [offset], if any
     */
    fun argumentAt(offset: Int): FunctionCallArgument? =
        node.arguments.firstOrNull { argument ->
            argument.sourceInput?.let { it.source === location.source && it.reaches(offset) } == true
        }

    /**
     * Whether [offset] falls within this call, including trailing indented blank lines of its arguments.
     */
    operator fun contains(offset: Int): Boolean = offset in location.start..location.endExclusive || argumentAt(offset) != null
}

/**
 * Collection of [LocatedCall]s supporting position-based queries.
 */
internal class LocatedCalls(
    private val calls: List<LocatedCall>,
) {
    /**
     * @return the innermost call containing [offset], or `null`
     */
    fun innermostAt(offset: Int): LocatedCall? = calls.filter { offset in it }.minByOrNull { it.length }

    /**
     * @return the subset of calls written within [code]
     */
    fun within(code: SourceInput): LocatedCalls =
        LocatedCalls(
            calls.filter {
                it.location.source === code.source &&
                    it.location.start >= code.start &&
                    it.location.endExclusive <= code.end
            },
        )

    companion object {
        fun of(located: Iterable<Pair<FunctionCallNode, SourceLocation>>): LocatedCalls =
            LocatedCalls(located.map { (node, location) -> LocatedCall(node, location) })

        /**
         * Collects executed function calls located in [source], deduplicating repeated loop iterations
         * at the same source span.
         */
        fun ranIn(
            source: Source,
            context: Context,
        ): LocatedCalls {
            val bySpan = LinkedHashMap<Pair<Int, Int>, LocatedCall>()
            for ((node, location) in context.attributes.sourceLocations.locatedIn(source)) {
                if (node is FunctionCallNode) {
                    bySpan[location.start to location.endExclusive] = LocatedCall(node, location)
                }
            }
            return LocatedCalls(bySpan.values.toList())
        }
    }
}

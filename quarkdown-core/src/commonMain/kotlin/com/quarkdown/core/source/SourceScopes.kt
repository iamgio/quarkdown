package com.quarkdown.core.source

import com.quarkdown.core.context.Context
import com.quarkdown.core.util.withLock

/**
 * A lexical scope bound to a region of a [Source].
 *
 * @param region full source span covered by the scope (e.g. a lambda including its parameter header)
 * @param body executable body inside [region], parsed when descending statically into unexecuted code
 * @param context compiler context active within this scope
 * @param isExecuted `true` if the body actually ran during expansion; `false` for declared-only scopes
 */
data class SourceScope(
    val region: SourceInput,
    val body: SourceInput,
    val context: Context,
    val isExecuted: Boolean,
) {
    /**
     * Character length of [region], used to rank nested scopes from innermost to outermost.
     */
    val length: Int
        get() = region.end - region.start

    /**
     * Whether [offset] falls within this scope's region, including trailing indented blank lines.
     */
    operator fun contains(offset: Int): Boolean = region.reaches(offset)
}

/**
 * Lexical scope table mapping source regions to their active [Context].
 *
 * Populated during expansion whenever a lambda runs ([recordExecuted]) or declares implicit scope members
 * ahead of execution ([recordDeclared]), such as `.function` parameters or `.extend`'s `.super`.
 * Repeated executions of the same lexical region (e.g. loop iterations) coalesce into a single entry.
 */
class SourceScopes {
    private val lock = Any()
    private val entries = mutableListOf<SourceScope>()

    /**
     * Records a scope that actually executed during expansion, replacing any earlier entry for the same region.
     */
    fun recordExecuted(
        region: SourceInput,
        body: SourceInput,
        context: Context,
    ) {
        val scope = SourceScope(region, body, context, isExecuted = true)
        withLock(lock) {
            val index = indexOfRegion(region)
            if (index >= 0) entries[index] = scope else entries += scope
        }
    }

    /**
     * Records a declared scope for a region before it executes.
     * Never overwrites an already-executed scope for the same region.
     */
    fun recordDeclared(
        region: SourceInput,
        body: SourceInput,
        context: Context,
    ) {
        val scope = SourceScope(region, body, context, isExecuted = false)
        withLock(lock) {
            val index = indexOfRegion(region)
            when {
                index < 0 -> entries += scope
                !entries[index].isExecuted -> entries[index] = scope
            }
        }
    }

    /**
     * @return the innermost recorded scope in [source] (by identity) reaching [offset], or `null` if none does
     */
    fun innermostAt(
        source: Source,
        offset: Int,
    ): SourceScope? =
        withLock(lock) {
            entries
                .asSequence()
                .filter { it.region.source === source && offset in it }
                .minByOrNull { it.length }
        }

    /**
     * @return all recorded scopes belonging to [source] (by identity)
     */
    fun scopesIn(source: Source): List<SourceScope> =
        withLock(lock) {
            entries.filter { it.region.source === source }
        }

    private fun indexOfRegion(region: SourceInput): Int =
        entries.indexOfFirst {
            it.region.source === region.source &&
                it.region.start == region.start &&
                it.region.end == region.end
        }
}

package com.quarkdown.lsp

import com.quarkdown.core.function.Function
import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.util.ConcurrentCache
import com.quarkdown.lsp.cache.DocumentCache
import com.quarkdown.lsp.cache.DocumentedFunction

/**
 * Immutable snapshot of an open text document at a point in time.
 *
 * Derived state such as [cache] always matches [text], even when read concurrently
 * after a newer snapshot replaces it.
 *
 * @param text normalized document content
 * @param analysis latest completed [DocumentAnalysis], which may come from an older version of [text]
 */
class TextDocument private constructor(
    val text: String,
    val analysis: DocumentAnalysis?,
    cacheLazy: Lazy<DocumentCache>?,
    internal val analysisFunctionsCache: ConcurrentCache<Function<*>, DocumentedFunction>,
) {
    constructor(
        text: String,
        analysis: DocumentAnalysis? = null,
    ) : this(text, analysis, cacheLazy = null, analysisFunctionsCache = ConcurrentCache())

    private val cacheLazy: Lazy<DocumentCache> = cacheLazy ?: lazy { DocumentCache.compute(this) }

    /**
     * Precomputed attributes of [text], computed lazily on first access and reused across [withAnalysis] updates.
     */
    val cache: DocumentCache
        get() = cacheLazy.value

    /**
     * [analysis] if it was produced from this snapshot's exact [text], or `null` if absent or stale.
     */
    val currentAnalysis: DocumentAnalysis?
        get() = analysis?.takeIf { it.source.text == text }

    /**
     * @return a snapshot with updated [newText], retaining [analysis] and its converted-function cache until reanalysis completes
     */
    fun withText(newText: String): TextDocument =
        TextDocument(newText, analysis, cacheLazy = null, analysisFunctionsCache = analysisFunctionsCache)

    /**
     * @return a snapshot sharing [text] and [cache], updated with [analysis] and a fresh converted-function cache
     */
    fun withAnalysis(analysis: DocumentAnalysis): TextDocument =
        TextDocument(text, analysis, cacheLazy = cacheLazy, analysisFunctionsCache = ConcurrentCache())
}

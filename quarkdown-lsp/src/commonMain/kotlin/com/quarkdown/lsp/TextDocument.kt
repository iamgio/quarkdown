package com.quarkdown.lsp

import com.quarkdown.lsp.cache.DocumentCache

/**
 * An immutable snapshot of a text document that the user is working on.
 *
 * Each content change produces a new instance, so that data derived from a snapshot
 * (such as its [cache]) always matches its [text], even when read concurrently
 * by background tasks after a newer snapshot has replaced it.
 * @param text the content of the document
 */
class TextDocument(
    val text: String,
) {
    /**
     * Precomputed attributes of this snapshot, computed on first access and reused afterwards.
     */
    val cache: DocumentCache by lazy { DocumentCache.compute(this) }
}

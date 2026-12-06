package com.quarkdown.core.lexer.scan.inline

import com.quarkdown.core.lexer.Lexer
import com.quarkdown.core.lexer.Token
import com.quarkdown.core.lexer.TokenData
import com.quarkdown.core.source.SourceInput

/**
 * A [Lexer] that scans inline-level tokens in two passes.
 *
 * The first pass walks the input character by character, trying each recognizer in order at every index and
 * turning the spans nothing claimed into [InlinePiece.Raw]. The second pass resolves the delimiter runs the
 * first pass left behind into nested emphasis tokens and flattens everything else into plain text.
 *
 * As in [com.quarkdown.core.lexer.scan.block.BlockScanLexer], the input is read in place by absolute position,
 * skipping its gaps, and its virtual trailing newline lets a construct that needs a line terminator still be
 * recognized on the last line; the loop stops at the input's end.
 *
 * @param input the content to be tokenized
 * @param recognizers the recognizers to try, in descending order of priority
 * @param fill constructor of the token that covers unclaimed spans, or `null` to leave gaps
 */
class InlineScanLexer(
    override val input: SourceInput,
    private val recognizers: List<InlineRecognizer>,
    private val fill: ((TokenData) -> Token)?,
) : Lexer {
    override fun tokenize(): Sequence<Token> = EmphasisResolver(input, fill).resolve(scanPieces()).asSequence()

    private fun scanPieces(): List<InlinePiece> =
        buildList {
            var index = input.start
            var rawStart = input.start
            while (index < input.end) {
                var probe = index
                var match: InlineMatch? = null
                while (probe <= input.end) {
                    match = recognizers.firstNotNullOfOrNull { it.recognize(input, probe) }
                    if (match != null) break
                    probe = input.next(probe)
                }
                val found = match ?: break
                if (probe > rawStart) add(InlinePiece.Raw(rawStart, probe))
                add(found.piece)
                if (found.end <= index) break
                index = found.end
                rawStart = found.end
            }
            if (rawStart < input.end) add(InlinePiece.Raw(rawStart, input.end))
        }
}

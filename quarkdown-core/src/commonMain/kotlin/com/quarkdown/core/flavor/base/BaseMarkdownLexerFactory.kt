package com.quarkdown.core.flavor.base

import com.quarkdown.core.flavor.InlineLexerVariant
import com.quarkdown.core.flavor.LexerFactory
import com.quarkdown.core.lexer.Lexer
import com.quarkdown.core.lexer.scan.block.BaseInterruptions
import com.quarkdown.core.lexer.scan.block.BlockScanLexer
import com.quarkdown.core.lexer.scan.block.base.ListItemRecognizer
import com.quarkdown.core.lexer.scan.block.base.NewlineRecognizer
import com.quarkdown.core.lexer.scan.block.base.baseBlockRecognizers
import com.quarkdown.core.lexer.scan.inline.InlineScanLexer
import com.quarkdown.core.lexer.scan.inline.base.baseInlineRecognizers
import com.quarkdown.core.lexer.tokens.PlainTextToken
import com.quarkdown.core.source.SourceInput

/**
 * [BaseMarkdownFlavor] lexer factory.
 */
object BaseMarkdownLexerFactory : LexerFactory {
    private val blockRecognizers =
        baseBlockRecognizers(BaseInterruptions.paragraph, BaseInterruptions.tableRows, BaseInterruptions.list)

    private val listRecognizers = listOf(ListItemRecognizer, NewlineRecognizer)

    private val inlineRecognizers = InlineLexerVariant.entries.associateWith(::baseInlineRecognizers)

    override fun newBlockLexer(input: SourceInput): Lexer = BlockScanLexer(input, blockRecognizers)

    override fun newListLexer(input: SourceInput): Lexer = BlockScanLexer(input, listRecognizers)

    override fun newInlineLexer(
        input: SourceInput,
        variant: InlineLexerVariant,
    ): Lexer = InlineScanLexer(input, inlineRecognizers.getValue(variant), fill = ::PlainTextToken)

    // Functions aren't supported by this flavor
    override fun newExpressionLexer(
        input: SourceInput,
        allowBlockFunctionCalls: Boolean,
    ): Lexer = InlineScanLexer(input, recognizers = emptyList(), fill = null)
}

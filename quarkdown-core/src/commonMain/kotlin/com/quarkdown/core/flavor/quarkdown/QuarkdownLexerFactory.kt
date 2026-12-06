package com.quarkdown.core.flavor.quarkdown

import com.quarkdown.core.flavor.InlineLexerVariant
import com.quarkdown.core.flavor.LexerFactory
import com.quarkdown.core.flavor.base.BaseMarkdownLexerFactory
import com.quarkdown.core.lexer.Lexer
import com.quarkdown.core.lexer.scan.block.BlockScanLexer
import com.quarkdown.core.lexer.scan.block.QuarkdownInterruptions
import com.quarkdown.core.lexer.scan.block.base.baseBlockRecognizers
import com.quarkdown.core.lexer.scan.block.quarkdown.withQuarkdownBlockExtensions
import com.quarkdown.core.lexer.scan.inline.InlineScanLexer
import com.quarkdown.core.lexer.scan.inline.base.EscapeRecognizer
import com.quarkdown.core.lexer.scan.inline.base.baseInlineRecognizers
import com.quarkdown.core.lexer.scan.inline.quarkdown.ExpressionFunctionCallRecognizer
import com.quarkdown.core.lexer.scan.inline.quarkdown.InlineFunctionCallRecognizer
import com.quarkdown.core.lexer.scan.inline.quarkdown.withQuarkdownInlineExtensions
import com.quarkdown.core.lexer.tokens.PlainTextToken
import com.quarkdown.core.source.SourceInput

/**
 * [QuarkdownFlavor] lexer factory.
 */
object QuarkdownLexerFactory : LexerFactory {
    private val base = BaseMarkdownLexerFactory

    private val blockRecognizers =
        baseBlockRecognizers(
            QuarkdownInterruptions.paragraph,
            QuarkdownInterruptions.tableRows,
            QuarkdownInterruptions.list,
        ).withQuarkdownBlockExtensions()

    private val inlineRecognizers =
        InlineLexerVariant.entries.associateWith { baseInlineRecognizers(it).withQuarkdownInlineExtensions() }

    private val expressionRecognizers =
        mapOf(
            true to listOf(EscapeRecognizer, ExpressionFunctionCallRecognizer, InlineFunctionCallRecognizer),
            false to listOf(EscapeRecognizer, InlineFunctionCallRecognizer),
        )

    override fun newBlockLexer(input: SourceInput): Lexer = BlockScanLexer(input, blockRecognizers)

    override fun newListLexer(input: SourceInput): Lexer = base.newListLexer(input)

    override fun newInlineLexer(
        input: SourceInput,
        variant: InlineLexerVariant,
    ): Lexer = InlineScanLexer(input, inlineRecognizers.getValue(variant), fill = ::PlainTextToken)

    override fun newExpressionLexer(
        input: SourceInput,
        allowBlockFunctionCalls: Boolean,
    ): Lexer = InlineScanLexer(input, expressionRecognizers.getValue(allowBlockFunctionCalls), fill = ::PlainTextToken)

    /**
     * Creates a lexer for inline function calls.
     * This lexer is mainly used for function call completion and highlighting in the LSP.
     * @param input the content to tokenize
     * @return a lexer that recognizes inline function calls
     *         (block arguments are not included, as they are part of block function calls)
     */
    fun newInlineFunctionCallLexer(input: SourceInput): Lexer = InlineScanLexer(input, listOf(InlineFunctionCallRecognizer), fill = null)
}

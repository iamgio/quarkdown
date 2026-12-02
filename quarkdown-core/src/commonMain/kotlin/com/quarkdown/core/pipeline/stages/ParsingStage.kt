package com.quarkdown.core.pipeline.stages

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.context.parse
import com.quarkdown.core.lexer.Token
import com.quarkdown.core.pipeline.PipelineHooks
import com.quarkdown.core.pipeline.stage.PipelineStage
import com.quarkdown.core.pipeline.stage.SharedPipelineData

/**
 * Pipeline stage responsible for parsing tokens into an abstract syntax tree (AST).
 *
 * This stage takes a sequence of tokens (produced by the [LexingStage]) as input and
 * produces an [AstRoot] as output.
 */
object ParsingStage : PipelineStage<Sequence<Token>, AstRoot> {
    override val hook = PipelineHooks::afterParsing

    override fun process(
        input: Sequence<Token>,
        data: SharedPipelineData,
    ): AstRoot = AstRoot(children = data.context.parse(input))
}

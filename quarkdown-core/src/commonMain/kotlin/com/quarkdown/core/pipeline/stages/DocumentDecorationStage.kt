package com.quarkdown.core.pipeline.stages

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.function.call.FunctionCallNodeExpander
import com.quarkdown.core.pipeline.stage.PipelineStage
import com.quarkdown.core.pipeline.stage.SharedPipelineData

/**
 * Pipeline stage that applies the [com.quarkdown.core.document.decorator.DocumentDecorator] bound to the
 * document's [com.quarkdown.core.document.DocumentType] after function call expansion and before tree rewriting.
 */
object DocumentDecorationStage : PipelineStage<AstRoot, AstRoot> {
    override val hook = null

    override fun process(
        input: AstRoot,
        data: SharedPipelineData,
    ): AstRoot {
        val decorator = data.context.documentInfo.type.decorator ?: return input
        val expander = FunctionCallNodeExpander(data.context, data.pipeline.options.errorHandler)
        return decorator.decorate(input, data.context, expander::expand)
    }
}

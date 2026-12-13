package com.quarkdown.core.pipeline.stages

import com.quarkdown.core.pipeline.stage.PipelineStage
import com.quarkdown.core.pipeline.stage.SharedPipelineData

/**
 * Pipeline stage responsible for attaching a pipeline to the document context.
 *
 * This stage takes no specific input (Unit) and produces a Boolean output indicating
 * whether the attachment processing was successfully created if it was missing.
 *
 * In case the context is a scope context (e.g. for subdocuments),
 * the pipeline will likely already be attached from the parent context.
 * In this case, the output will be false, and hooks won't be invoked.
 */
object AttachmentStage : PipelineStage<Unit, Boolean> {
    override val hook = null

    override fun process(
        input: Unit,
        data: SharedPipelineData,
    ): Boolean {
        val uninitialized = data.context.attachedPipeline == null
        data.context.open(data.pipeline)
        if (uninitialized) {
            data.context.options.addExecutionGuard(data.pipeline.options.executionGuard)
        }
        return uninitialized
    }
}

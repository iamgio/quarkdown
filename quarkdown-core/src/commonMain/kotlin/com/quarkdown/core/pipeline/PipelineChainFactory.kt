package com.quarkdown.core.pipeline

import com.quarkdown.core.ast.AstRoot
import com.quarkdown.core.media.storage.options.MediaStorageOptions
import com.quarkdown.core.media.storage.options.ReadOnlyMediaStorageOptions
import com.quarkdown.core.pipeline.output.OutputResource
import com.quarkdown.core.pipeline.stage.PipelineStage
import com.quarkdown.core.pipeline.stage.then
import com.quarkdown.core.pipeline.stage.thenOptionally
import com.quarkdown.core.pipeline.stages.AfterAllRenderingPeek
import com.quarkdown.core.pipeline.stages.AttachmentStage
import com.quarkdown.core.pipeline.stages.AttributesUpdateStage
import com.quarkdown.core.pipeline.stages.DocumentDecorationStage
import com.quarkdown.core.pipeline.stages.DocumentSetupStage
import com.quarkdown.core.pipeline.stages.FunctionCallExpansionStage
import com.quarkdown.core.pipeline.stages.LexingStage
import com.quarkdown.core.pipeline.stages.LibrariesRegistrationStage
import com.quarkdown.core.pipeline.stages.ParsingStage
import com.quarkdown.core.pipeline.stages.PostRenderingStage
import com.quarkdown.core.pipeline.stages.RenderingStage
import com.quarkdown.core.pipeline.stages.ResourceGenerationStage
import com.quarkdown.core.pipeline.stages.TreeRewriteStage
import com.quarkdown.core.pipeline.stages.TreeTraversalStage
import com.quarkdown.core.rendering.RenderingComponents
import com.quarkdown.core.source.SourceInput

/**
 * Factory for standard pipeline stage chains.
 */
object PipelineChainFactory {
    /**
     * Shared frontend chain from source lexing through function call expansion and AST rewriting.
     */
    private fun expansionChain(
        input: SourceInput,
        preferredMediaStorageOptions: MediaStorageOptions = ReadOnlyMediaStorageOptions(),
    ): PipelineStage<Unit, AstRoot> =
        AttachmentStage then
            LibrariesRegistrationStage then
            LexingStage(input) then
            ParsingStage then
            AttributesUpdateStage(preferredMediaStorageOptions = preferredMediaStorageOptions) then
            DocumentSetupStage then
            FunctionCallExpansionStage then
            DocumentDecorationStage then
            TreeRewriteStage

    /**
     * Creates a full pipeline stage chain from source lexing through resource generation.
     */
    fun fullChain(
        input: SourceInput,
        renderingComponents: RenderingComponents,
        options: PipelineOptions,
    ): PipelineStage<Unit, Set<OutputResource>> =
        expansionChain(input, renderingComponents.postRenderer.preferredMediaStorageOptions) then
            TreeTraversalStage then
            RenderingStage(renderingComponents.nodeRenderer) thenOptionally
            PostRenderingStage(renderingComponents.postRenderer).takeIf { options.wrapOutput } then
            AfterAllRenderingPeek then
            ResourceGenerationStage(renderingComponents.postRenderer)

    /**
     * Creates a stage chain for document analysis: runs the frontend through function call expansion
     * and tree rewriting, stopping before tree traversal and rendering.
     */
    fun analysisChain(input: SourceInput): PipelineStage<Unit, AstRoot> = expansionChain(input)
}

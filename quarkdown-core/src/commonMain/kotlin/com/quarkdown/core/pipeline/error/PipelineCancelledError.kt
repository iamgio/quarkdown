package com.quarkdown.core.pipeline.error

/**
 * Thrown when a pipeline run is cooperatively canceled by an [com.quarkdown.core.pipeline.guard.ExecutionGuard].
 * Extends [Error] so node-level `catch (Exception)` blocks do not convert cancellation into a [com.quarkdown.core.ast.attributes.error.NodeError].
 */
class PipelineCancelledError : Error("The pipeline was cancelled")

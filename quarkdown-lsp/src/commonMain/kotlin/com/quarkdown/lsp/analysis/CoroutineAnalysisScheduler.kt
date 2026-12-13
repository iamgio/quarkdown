package com.quarkdown.lsp.analysis

import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.pipeline.error.PipelineCancelledError
import com.quarkdown.core.pipeline.guard.CancellationGuard
import com.quarkdown.core.pipeline.guard.ExecutionGuard
import com.quarkdown.core.source.Source
import com.quarkdown.core.util.withLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

val DEFAULT_ANALYSIS_DEBOUNCE: Duration = 300.milliseconds
val DEFAULT_ANALYSIS_BUDGET: Duration = 2.seconds

/**
 * Coroutine-backed [AnalysisScheduler] with per-URI debouncing, superseding cancellation, and a per-run time budget.
 *
 * @param scope coroutine scope executing analyses (its dispatcher should tolerate blocking compilation work)
 * @param debounce delay after the latest submission before starting analysis
 * @param budget maximum duration allowed for a single analysis before cooperative cancellation
 * @param analyze runs the analysis under the provided [ExecutionGuard]
 */
class CoroutineAnalysisScheduler(
    private val scope: CoroutineScope,
    private val debounce: Duration = DEFAULT_ANALYSIS_DEBOUNCE,
    private val budget: Duration = DEFAULT_ANALYSIS_BUDGET,
    private val analyze: (source: Source, guard: ExecutionGuard) -> DocumentAnalysis,
) : AnalysisScheduler {
    private val lock = Any()
    private val jobs = mutableMapOf<String, Job>()

    override fun submit(
        uri: String,
        source: Source,
        onResult: (DocumentAnalysis) -> Unit,
    ) {
        val job = scope.launch(start = CoroutineStart.LAZY) { run(uri, source, onResult) }
        val previous = withLock(lock) { jobs.put(uri, job) }
        previous?.cancel()
        job.invokeOnCompletion {
            withLock(lock) {
                if (jobs[uri] === job) jobs.remove(uri)
            }
        }
        job.start()
    }

    override fun cancel(uri: String) {
        val job = withLock(lock) { jobs.remove(uri) }
        job?.cancel()
    }

    override fun close() {
        val active =
            withLock(lock) {
                jobs.values.toList().also { jobs.clear() }
            }
        active.forEach { it.cancel() }
    }

    private suspend fun run(
        uri: String,
        source: Source,
        onResult: (DocumentAnalysis) -> Unit,
    ) {
        val currentJob = currentCoroutineContext()[Job]
        delay(debounce)
        val analysis =
            try {
                withTimeoutOrNull(budget) {
                    val guard = CancellationGuard { !isActive }
                    analyze(source, guard)
                }
            } catch (_: PipelineCancelledError) {
                null
            }
        if (analysis != null) {
            val shouldDeliver =
                withLock(lock) {
                    if (jobs[uri] === currentJob && currentCoroutineContext().isActive) {
                        jobs.remove(uri)
                        true
                    } else {
                        false
                    }
                }
            if (shouldDeliver) onResult(analysis)
        }
    }
}

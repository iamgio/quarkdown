package com.quarkdown.lsp.analysis

import com.quarkdown.core.pipeline.analysis.DocumentAnalysis
import com.quarkdown.core.pipeline.error.PipelineCancelledError
import com.quarkdown.core.source.Source
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class AnalysisSchedulerTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @AfterTest
    fun shutdown() {
        scope.cancel()
    }

    private fun source(text: String) = Source.File("/a.qd", text)

    private fun analysisOf(source: Source) = DocumentAnalysis(source, emptyList()).also { analyzed += source.text }

    private val analyzed = Collections.synchronizedList(mutableListOf<String>())

    @Test
    fun `rapid submits analyze only the latest`() {
        val dispatcher = ManualDelayDispatcher()
        val controlledScope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val results = mutableListOf<String>()
            val scheduler =
                CoroutineAnalysisScheduler(controlledScope, debounce = 100.milliseconds, budget = 1.seconds) { source, _ ->
                    analysisOf(source)
                }

            scheduler.submit("a", source("1")) { results += it.source.text }
            scheduler.submit("a", source("2")) { results += it.source.text }
            scheduler.submit("a", source("3")) { results += it.source.text }

            dispatcher.advanceBy(99.milliseconds)
            assertEquals(emptyList(), analyzed.toList())

            dispatcher.advanceBy(1.milliseconds)
            assertEquals(listOf("3"), analyzed.toList())
            assertEquals(listOf("3"), results)
        } finally {
            controlledScope.cancel()
        }
    }

    @Test
    fun `a run past the budget is cancelled and reports nothing`() {
        val stopped = CountDownLatch(1)
        var reported = false
        val scheduler =
            CoroutineAnalysisScheduler(scope, debounce = 10.milliseconds, budget = 100.milliseconds) { _, guard ->
                try {
                    while (true) {
                        guard.enter { Thread.sleep(5) }
                    }
                } catch (e: PipelineCancelledError) {
                    stopped.countDown()
                    throw e
                }
                error("unreachable")
            }
        scheduler.submit("a", source("loop")) { reported = true }
        assertTrue(stopped.await(2, TimeUnit.SECONDS))
        Thread.sleep(50)
        assertEquals(false, reported)
    }

    @Test
    fun `a newer submit cancels the running analysis`() {
        val started = CountDownLatch(1)
        val newerDone = CountDownLatch(1)
        val results = Collections.synchronizedList(mutableListOf<String>())
        val scheduler =
            CoroutineAnalysisScheduler(scope, debounce = 10.milliseconds, budget = 5.seconds) { source, guard ->
                if (source.text == "slow") {
                    started.countDown()
                    while (true) {
                        guard.enter { Thread.sleep(5) }
                    }
                }
                analysisOf(source)
            }
        scheduler.submit("a", source("slow")) { results += "slow" }
        assertTrue(started.await(2, TimeUnit.SECONDS))
        scheduler.submit("a", source("fast")) {
            results += "fast"
            newerDone.countDown()
        }
        assertTrue(newerDone.await(2, TimeUnit.SECONDS))
        assertEquals(listOf("fast"), results.toList())
    }

    @Test
    fun `close cancels pending and running analyses`() {
        val started = CountDownLatch(1)
        val stopped = CountDownLatch(1)
        var reported = false
        val scheduler =
            CoroutineAnalysisScheduler(scope, debounce = 10.milliseconds, budget = 5.seconds) { _, guard ->
                started.countDown()
                try {
                    while (true) {
                        guard.enter { Thread.sleep(5) }
                    }
                } catch (e: PipelineCancelledError) {
                    stopped.countDown()
                    throw e
                }
                error("unreachable")
            }
        scheduler.submit("a", source("loop")) { reported = true }
        assertTrue(started.await(2, TimeUnit.SECONDS))
        scheduler.close()
        assertTrue(stopped.await(2, TimeUnit.SECONDS))
        assertEquals(false, reported)
    }

    /**
     * Single-threaded virtual-time dispatcher for deterministic debounce tests without wall-clock sleeps.
     */
    @OptIn(InternalCoroutinesApi::class, ExperimentalCoroutinesApi::class)
    private class ManualDelayDispatcher :
        CoroutineDispatcher(),
        Delay {
        private data class Delayed(
            val dueTimeMillis: Long,
            val continuation: CancellableContinuation<Unit>,
        )

        private var nowMillis = 0L
        private val ready = ArrayDeque<Runnable>()
        private val delayed = mutableListOf<Delayed>()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            ready.addLast(block)
        }

        override fun scheduleResumeAfterDelay(
            timeMillis: Long,
            continuation: CancellableContinuation<Unit>,
        ) {
            delayed += Delayed(nowMillis + timeMillis, continuation)
        }

        fun advanceBy(duration: Duration) {
            drainReady()
            nowMillis += duration.inWholeMilliseconds
            while (true) {
                drainReady()
                val due = delayed.filter { it.dueTimeMillis <= nowMillis }
                if (due.isEmpty()) break
                delayed.removeAll(due.toSet())
                for (entry in due) {
                    if (entry.continuation.isActive) {
                        with(entry.continuation) { resumeUndispatched(Unit) }
                    }
                }
            }
            drainReady()
        }

        private fun drainReady() {
            while (ready.isNotEmpty()) {
                ready.removeFirst().run()
            }
        }
    }
}

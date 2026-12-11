package com.capstone.nik.mixology.repository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * Lets callers that ask for the same sync at the same time share one run, instead of each
 * queueing an identical one behind the last.
 *
 * A run belongs to [scope], not to whoever asked first: a screen that closes doesn't take
 * the run away from the others waiting on it.
 */
internal class SharedRun<T>(private val scope: CoroutineScope) {

    private class Run<T>(val key: Any?, val result: Deferred<T>)

    /** The run started last; guarded by this object's monitor. */
    private var latest: Run<T>? = null

    /**
     * Runs [block] and returns its result. With [join], a run for the same [key] that hasn't
     * finished is awaited instead: right for a caller that only wants the account's state
     * brought down, wrong for one that knows the server changed after that run began.
     * [key] is who the run is for, so a run begun for one account never answers for another.
     */
    suspend fun run(key: Any?, join: Boolean, block: suspend () -> T): T {
        val run = synchronized(this) {
            latest?.takeIf { join && it.key == key && !it.result.isCompleted }
                ?: Run(key, scope.async(start = CoroutineStart.LAZY) { block() }).also { latest = it }
        }
        run.result.start()
        return run.result.await()
    }

    /** Signed out: nothing begun before now may be joined. */
    fun forget() {
        synchronized(this) { latest = null }
    }
}

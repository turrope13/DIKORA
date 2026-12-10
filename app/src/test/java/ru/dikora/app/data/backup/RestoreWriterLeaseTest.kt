package ru.dikora.app.data.backup

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Test

class RestoreWriterLeaseTest {
    @Test fun leaseSurvivesSuspensionAndReleasesOnCancellation() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val hold = CompletableDeferred<Unit>()
        val job = launch {
            withRestoreWriter {
                entered.complete(Unit)
                hold.await()
            }
        }
        entered.await()
        assertNull(LocalRestoreWriteBarrier.instance.tryExclusive())
        job.cancelAndJoin()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).close()
    }
    @Test fun rejectedResultDoesNotEnterMutation() = runBlocking {
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            val result = Mutex().withRestoreWriterResult<Unit> { throw AssertionError("must not run") }
            assertTrue(result.isFailure)
        }
        assertTrue(Mutex().withRestoreWriterResult { Result.success(Unit) }.isSuccess)
    }
}

package ru.dikora.app.data.backup

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RestoreWriteBarrierTest {
    @Test fun activeWritersPreventExclusiveAdmission() {
        val barrier = RestoreWriteBarrier()
        val a = requireNotNull(barrier.tryWriter())
        val b = requireNotNull(barrier.tryWriter())
        assertNull(barrier.tryExclusive())
        a.close()
        a.close()
        assertEquals(1, barrier.state().writers)
        assertNull(barrier.tryExclusive())
        b.close()
        requireNotNull(barrier.tryExclusive()).use { assertTrue(barrier.state().exclusive) }
        assertFalse(barrier.state().exclusive)
    }

    @Test fun exclusiveBlocksWritersAndOtherExclusiveLeases() {
        val barrier = RestoreWriteBarrier()
        val exclusive = requireNotNull(barrier.tryExclusive())
        assertNull(barrier.tryWriter())
        assertNull(barrier.tryExclusive())
        exclusive.close()
        val next = requireNotNull(barrier.tryExclusive())
        exclusive.close()
        assertNull(barrier.tryWriter())
        next.close()
        requireNotNull(barrier.tryWriter()).close()
    }

    @Test fun staleExclusiveLeaseNeverRegainsProofAfterReacquisition() {
        val barrier = RestoreWriteBarrier()
        val first = requireNotNull(barrier.tryExclusive())
        assertTrue(first.isHeld())
        first.close()
        assertFalse(first.isHeld())
        requireNotNull(barrier.tryExclusive()).use { second ->
            assertTrue(second.isHeld())
            assertFalse(first.isHeld())
            first.close()
            assertTrue(second.isHeld())
            assertNull(barrier.tryWriter())
        }
        assertFalse(first.isHeld())
        assertFalse(barrier.state().exclusive)
    }

    @Test fun leaseProofObservesReleaseAcrossThreads() {
        val barrier = RestoreWriteBarrier()
        val lease = requireNotNull(barrier.tryExclusive())
        val executor = Executors.newSingleThreadExecutor()
        try {
            assertTrue(executor.submit<Boolean> { lease.isHeld() }.get(5, TimeUnit.SECONDS))
            executor.submit { lease.close() }.get(5, TimeUnit.SECONDS)
            assertFalse(lease.isHeld())
            requireNotNull(barrier.tryWriter()).close()
        } finally {
            lease.close()
            executor.shutdownNow()
        }
    }

    @Test fun exceptionReleasesSpecificExclusiveLease() {
        val barrier = RestoreWriteBarrier()
        val lease = requireNotNull(barrier.tryExclusive())
        assertThrows(IllegalStateException::class.java) {
            lease.use { error("simulated restore failure") }
        }
        assertFalse(lease.isHeld())
        requireNotNull(barrier.tryExclusive()).use { next ->
            assertTrue(next.isHeld())
            assertFalse(lease.isHeld())
        }
    }

    @Test fun exceptionReleasesWriterLease() {
        val barrier = RestoreWriteBarrier()
        assertTrue(runCatching {
            requireNotNull(barrier.tryWriter()).use { error("write failed") }
        }.isFailure)
        requireNotNull(barrier.tryExclusive()).close()
    }

    @Test fun writerOnAnotherThreadPreventsExclusiveUntilCompletion() {
        val barrier = RestoreWriteBarrier()
        val executor = Executors.newSingleThreadExecutor()
        val admitted = CountDownLatch(1)
        val release = CountDownLatch(1)
        try {
            val task = executor.submit {
                requireNotNull(barrier.tryWriter()).use {
                    admitted.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
            }
            assertTrue(admitted.await(5, TimeUnit.SECONDS))
            assertNull(barrier.tryExclusive())
            release.countDown()
            task.get(5, TimeUnit.SECONDS)
            requireNotNull(barrier.tryExclusive()).close()
        } finally {
            release.countDown()
            executor.shutdownNow()
        }
    }
}

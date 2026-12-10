package ru.dikora.app.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.gear.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreWriteBarrierPilotTest {
    @Test fun exclusiveLeaseRejectsPilotStoreWritesBeforeTransform() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val planner = SharedPreferencesPlannerStorage(context)
        val gear = SharedPreferencesGearStorage(context)
        val plansBefore = planner.load()
        val gearBefore = gear.load()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(planner.update { throw AssertionError("transform must not run") } is PlannerUpdateResult.Rejected)
            assertTrue(gear.update { throw AssertionError("transform must not run") } is GearUpdateResult.Rejected)
            assertEquals(plansBefore, planner.load())
            assertEquals(gearBefore, gear.load())
        }
        assertTrue(planner.update { it } is PlannerUpdateResult.Updated)
        assertTrue(gear.update { it } is GearUpdateResult.Updated)
    }
}

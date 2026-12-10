package ru.dikora.app.data.planner

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerPreparationConcurrencyTest {
    @Test fun stalePreparationEditCannotEraseNewerFlags() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = PlannerGearPreparationStore(context)
        val second = PlannerGearPreparationStore(context)
        val empty = PlannerGearPreparationState()
        val packed = empty.copy(isPacked = true)
        first.setState("plan", "item", packed, empty).getOrThrow()
        assertTrue(second.setState("plan", "item", empty.copy(isChecked = true), empty).isFailure)
        val both = packed.copy(isChecked = true)
        second.setState("plan", "item", both, packed).getOrThrow()
        val states = (first.load() as PlannerGearPreparationLoadResult.Success).states
        assertEquals(both, states[PlannerGearPreparationKey("plan", "item")])
    }
}

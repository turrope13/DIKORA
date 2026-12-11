package ru.dikora.app.data.planner

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerPreparationConcurrencyTest {
    @Test fun failedCommitCannotBeConfirmedByMatchingMemoryOrUnchangedRetry() {
        val backing = isolatedPreferences()
        val preferences = object : SharedPreferences by backing {
            override fun edit(): SharedPreferences.Editor {
                val delegate = backing.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean {
                        delegate.commit()
                        return false
                    }
                }
            }
        }
        val store = PlannerGearPreparationStore(preferences)
        val packed = PlannerGearPreparationState(isPacked = true)
        assertTrue(store.setState("p", "a", packed).isFailure)
        assertEquals(packed, (store.load() as PlannerGearPreparationLoadResult.Success)
            .states[PlannerGearPreparationKey("p", "a")])
        assertTrue(store.setState("p", "a", packed, packed).isFailure)
        assertTrue(PlannerGearPreparationStore(backing).setState("p", "a", packed, packed).isSuccess)
    }

    @Test fun successfulCommitWithoutMatchingReadbackIsRejected() {
        val backing = isolatedPreferences()
        val preferences = object : SharedPreferences by backing {
            override fun edit(): SharedPreferences.Editor {
                val delegate = backing.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor = this
                    override fun commit(): Boolean = true
                }
            }
        }
        val store = PlannerGearPreparationStore(preferences)
        assertTrue(store.setState("p", "a", PlannerGearPreparationState(isPacked = true)).isFailure)
        assertTrue((store.load() as PlannerGearPreparationLoadResult.Success).states.isEmpty())
    }

    private fun isolatedPreferences(): SharedPreferences =
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("preparation_test_" + UUID.randomUUID(), Context.MODE_PRIVATE)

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

package ru.dikora.app.data.map

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoutePersistenceConfirmationTest {
    private fun preferences() = RuntimeEnvironment.getApplication()
        .getSharedPreferences("route_test_" + UUID.randomUUID(), Context.MODE_PRIVATE)
    private fun route(id: String) = SavedRoute(id, id, emptyList())

    private fun simulate(backing: SharedPreferences, write: Boolean, success: Boolean): SharedPreferences =
        object : SharedPreferences by backing {
            override fun edit(): SharedPreferences.Editor {
                val delegate = backing.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        if (write) delegate.putString(key, value)
                        return this
                    }
                    override fun remove(key: String?): SharedPreferences.Editor {
                        if (write) delegate.remove(key)
                        return this
                    }
                    override fun commit(): Boolean {
                        if (write) delegate.commit()
                        return success
                    }
                }
            }
        }

    @Test fun failedCommitWithMatchingMemoryIsNotConfirmedOnConditionalRetry() {
        val backing = preferences()
        val item = route("a")
        val store = RouteStore(simulate(backing, write = true, success = false))
        assertTrue(store.save(item).isFailure)
        assertEquals(listOf(item), store.load().getOrThrow())
        assertTrue(store.saveIfUnchanged(item, item).isFailure)
        assertTrue(RouteStore(backing).saveIfUnchanged(item, item).isSuccess)
    }

    @Test fun claimedSuccessWithoutWriteIsRejectedForRoutesAndLinks() {
        val backing = preferences()
        val normal = RouteStore(backing)
        normal.save(route("a")).getOrThrow()
        val store = RouteStore(simulate(backing, write = false, success = true))
        assertTrue(store.save(route("b")).isFailure)
        assertTrue(store.linkPlan("plan", "a").isFailure)
        assertEquals(listOf(route("a")), normal.load().getOrThrow())
        assertNull(normal.linkedRouteId("plan").getOrThrow())
    }

    @Test fun importRetryDoesNotTreatInMemoryEqualityAsDurability() {
        val source = RouteStore(preferences())
        source.save(route("a")).getOrThrow()
        source.linkPlan("plan", "a").getOrThrow()
        val snapshot = source.exportSnapshot().getOrThrow()
        val backing = preferences()
        val store = RouteStore(simulate(backing, write = true, success = false))
        assertTrue(store.mergeImport(snapshot, setOf("plan")).isFailure)
        assertEquals(listOf(route("a")), store.load().getOrThrow())
        assertTrue(store.mergeImport(snapshot, setOf("plan")).isFailure)
        assertTrue(RouteStore(backing).mergeImport(snapshot, setOf("plan")).isSuccess)
    }

    @Test fun malformedLinkIsNotPresentedAsValid() {
        val backing = preferences()
        backing.edit().putString("plan_route:plan", " ").commit()
        val store = RouteStore(backing)
        assertTrue(store.linkedRouteId("plan").isFailure)
        assertTrue(store.loadForPlan("plan").isFailure)
        assertTrue(store.linkedRouteId(" ").isFailure)
    }
}

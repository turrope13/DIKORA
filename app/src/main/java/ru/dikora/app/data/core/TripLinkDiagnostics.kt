package ru.dikora.app.data.core

import android.content.Context
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.safety.*
import kotlinx.coroutines.CancellationException

/** Read-only diagnostics. Independent source failures remain unknown, not missing records. */
fun inspectLocalTripLinks(context: Context): Result<TripLinkIntegrity> {
    return try {
        val links = when (val loaded = PlannerTripLinksStore(context).load()) {
            is PlannerTripLinksLoadResult.Success -> loaded.links
            is PlannerTripLinksLoadResult.Failure -> return Result.failure(IllegalStateException(loaded.message))
        }
        fun <T> read(block: () -> T): T? = try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
        val plans = read { (SharedPreferencesPlannerStorage(context).load() as? PlannerLoadResult.Success)?.plans?.map { it.id } }
        val safety = read { (SharedPreferencesSafetyStorage(context).load() as? SafetyLoadResult.Success)?.snapshot?.plans?.map { it.id } }
        // Do not seed or repair the catalog while inspecting it.
        val catalog = read {
            (SharedPreferencesKnowledgeCatalogStorage(context).load() as? KnowledgeCatalogLoadResult.Success)?.catalog
        }
        val inactive = catalog?.articles?.filter { it.isArchived || it.sourceStatus == KnowledgeSourceStatus.WITHDRAWN }?.mapTo(hashSetOf()) { it.id }
        Result.success(inspectTripLinks(links, plans, safety, catalog?.articles?.map { it.id }, inactive))
    } catch (e: CancellationException) { throw e }
    catch (e: Exception) { Result.failure(e) }
}

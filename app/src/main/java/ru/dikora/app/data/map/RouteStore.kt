package ru.dikora.app.data.map

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import org.json.JSONArray
import org.json.JSONObject
import ru.dikora.app.data.PlaceCoordinates

data class SavedRoute(val id: String, val title: String, val stops: List<RouteStop>, val returnToStart: Boolean = false) {
    fun geometry() = calculateRouteGeometry(stops, returnToStart)
}

data class RouteImportPreview(
    val newRoutes: Int,
    val identicalRoutes: Int,
    val conflictingRouteIds: List<String>,
    val danglingPlanIds: List<String>,
    val conflictingPlanIds: List<String>
)

data class RouteIntegrityReport(val routes: Int, val incompleteRoutes: Int, val links: Int, val danglingRouteLinks: Int, val missingPlanLinks: Int? = null)

data class PlanRouteSnapshot(val routes: List<SavedRoute>, val linkedRouteId: String?)

class RouteStore internal constructor(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences("dikora_routes_v1", Context.MODE_PRIVATE)
    )

    fun load(): Result<List<SavedRoute>> =
        ru.dikora.app.data.core.PerformanceMonitor.session.measure("Чтение маршрутов") {
            synchronized(lock) { runCatching { read() } }
        }

    fun save(route: SavedRoute): Result<Unit> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                validate(route)
                val routes = read().filterNot { it.id == route.id } + route
                write(routes)
            }
        }
    }

    /** A null baseline means creation only. An edited or deleted route must never be silently replaced. */
    fun saveIfUnchanged(route: SavedRoute, expected: SavedRoute?): Result<Unit> =
        withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
            synchronized(lock) {
                runCatching {
                    validate(route)
                    require(expected == null || expected.id == route.id)
                    val routes = read()
                    val current = routes.singleOrNull { it.id == route.id }
                    check(current == expected) { "Маршрут изменился или удалён. Сохрани изменения отдельно или открой актуальную версию." }
                    // Recommit even an identical value: a previous failed commit may have changed memory.
                    write(if (current == route) routes else routes.filterNot { it.id == route.id } + route)
                }
            }
        }

    fun deleteIfUnchanged(expected: SavedRoute): Result<Unit> =
        withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
            synchronized(lock) {
                runCatching {
                    val routes = read()
                    check(routes.singleOrNull { it.id == expected.id } == expected) {
                        "Маршрут изменился или удалён. Обнови список перед удалением."
                    }
                    val links = readLinks()
                    require(links.keys().asSequence().none { links.getString(it) == expected.id }) {
                        "Маршрут связан с планами. Сначала убери связи в планировщике."
                    }
                    write(routes.filterNot { it.id == expected.id })
                }
            }
        }

    fun delete(id: String): Result<Unit> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                val routes = read()
                val links = readLinks()
                require(links.keys().asSequence().none { links.getString(it) == id }) {
                    "Маршрут связан с планами. Сначала убери связи в планировщике."
                }
                write(routes.filterNot { it.id == id })
            }
        }
    }

    fun linkedRouteId(planId: String): Result<String?> = synchronized(lock) {
        runCatching { readPlanLink(planId) }
    }

    fun loadForPlan(planId: String): Result<PlanRouteSnapshot> = synchronized(lock) {
        runCatching {
            require(planId.isNotBlank())
            PlanRouteSnapshot(read(), readPlanLink(planId))
        }
    }

    fun changePlanLink(planId: String, expectedRouteId: String?, routeId: String?): Result<PlanRouteSnapshot> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                val current = loadForPlan(planId).getOrThrow()
                check(current.linkedRouteId == expectedRouteId) { "Связь уже изменилась. Обнови данные планировщика." }
                linkPlan(planId, routeId).getOrThrow()
                loadForPlan(planId).getOrThrow()
            }
        }
    }

    fun linkPlan(planId: String, routeId: String?): Result<Unit> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                require(planId.isNotBlank())
                require(routeId == null || read().any { it.id == routeId }) { "Маршрут не найден" }
                val editor = prefs.edit()
                if (routeId == null) editor.remove("plan_route:" + planId)
                else editor.putString("plan_route:" + planId, routeId)
                check(editor.commit() && readPlanLink(planId) == routeId) { "Запись связи не подтверждена" }
            }
        }
    }

    /** Consistent read-only snapshot for future backup integration. */
    fun exportSnapshot(): Result<JSONObject> = synchronized(lock) {
        runCatching {
            read()
            val links = readLinks()
            val routes = prefs.getString("routes", null)?.let(::JSONObject)
                ?: JSONObject().put("version", 1).put("routes", JSONArray())
            JSONObject().put("schemaVersion", 1).put("library", routes).put("planLinks", links)
        }
    }

    /** Read-only diagnosis of the current route library and its route references. */
    fun inspectIntegrity(existingPlanIds: Set<String>? = null): Result<RouteIntegrityReport> = synchronized(lock) {
        runCatching {
            val routes = read()
            val ids = routes.mapTo(hashSetOf()) { it.id }
            val links = readLinks()
            RouteIntegrityReport(routes.size, routes.count { it.geometry().completeMeters == null },
                links.length(), links.keys().asSequence().count { links.getString(it) !in ids },
                existingPlanIds?.let { plans -> links.keys().asSequence().count { it !in plans } })
        }
    }

    /** Read-only import preview; never changes local preferences. */
    fun previewImport(snapshot: JSONObject): Result<RouteImportPreview> = synchronized(lock) {
        runCatching { previewImport(snapshot, read(), decodeLibrary(snapshot.getJSONObject("library"))).getOrThrow() }
    }

    private fun previewImport(snapshot: JSONObject, localRoutes: List<SavedRoute>, incoming: List<SavedRoute>): Result<RouteImportPreview> =
        runCatching {
            require(ru.dikora.app.data.core.StoredNumbers.exactInt(snapshot.get("schemaVersion")) == 1)
            val local = localRoutes.associateBy { it.id }
            val links = snapshot.getJSONObject("planLinks")
            val incomingIds = incoming.mapTo(hashSetOf()) { it.id }
            val dangling = mutableListOf<String>()
            val conflictingLinks = mutableListOf<String>()
            links.keys().forEach { planId ->
                require(planId.isNotBlank())
                val routeId = links.get(planId) as String
                require(routeId.isNotBlank())
                if (routeId !in incomingIds && routeId !in local) dangling.add(planId)
                val existing = readPlanLink(planId)
                if (existing != null && existing != routeId) conflictingLinks.add(planId)
            }
            RouteImportPreview(
                incoming.count { it.id !in local },
                incoming.count { local[it.id] == it },
                incoming.filter { it.id in local && local[it.id] != it }.map { it.id },
                dangling.sorted(), conflictingLinks.sorted()
            )
        }

    /** Additive import only. Rechecks conflicts under the same lock as the write. */
    fun mergeImport(snapshot: JSONObject, existingPlanIds: Set<String>): Result<RouteImportPreview> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(lock) {
            runCatching {
                val stable = JSONObject(snapshot.toString())
                val local = read()
                val incoming = decodeLibrary(stable.getJSONObject("library"))
                val preview = previewImport(stable, local, incoming).getOrThrow()
                require(preview.conflictingRouteIds.isEmpty() && preview.danglingPlanIds.isEmpty() &&
                    preview.conflictingPlanIds.isEmpty()) { "Импорт содержит конфликты" }
                val links = stable.getJSONObject("planLinks")
                require(links.keys().asSequence().all { it in existingPlanIds }) { "Экспедиция не найдена" }
                // Retry identical imports as real commits, not in-memory no-op successes.
                val ids = local.mapTo(hashSetOf()) { it.id }
                val merged = local + incoming.filter { it.id !in ids }
                val editor = prefs.edit().putString("routes", encodeLibrary(merged))
                links.keys().forEach { planId -> editor.putString("plan_route:" + planId, links.get(planId) as String) }
                check(editor.commit() && read() == merged &&
                    links.keys().asSequence().all { readPlanLink(it) == links.getString(it) }) {
                    "Запись импорта не подтверждена. Проверь маршруты и связи перед повтором."
                }
                preview
            }
        }
    }

    private fun readPlanLink(planId: String): String? {
        require(planId.isNotBlank()) { "ID плана не указан" }
        return prefs.getString("plan_route:" + planId, null)?.also {
            require(it.isNotBlank()) { "ID связанного маршрута повреждён" }
        }
    }

    private fun readLinks(): JSONObject {
        val links = JSONObject()
        prefs.all.entries.filter { it.key.startsWith("plan_route:") }.sortedBy { it.key }.forEach { (key, value) ->
            val planId = key.removePrefix("plan_route:")
            require(planId.isNotBlank())
            require(value is String && value.isNotBlank())
            links.put(planId, value)
        }
        return links
    }

    private fun read(): List<SavedRoute> {
        val raw = prefs.getString("routes", null) ?: return emptyList()
        return decodeLibrary(JSONObject(raw))
    }

    private fun decodeLibrary(root: JSONObject): List<SavedRoute> {
        require(ru.dikora.app.data.core.StoredNumbers.exactInt(root.get("version")) == 1) { "Неизвестная версия маршрутов" }
        val array = root.getJSONArray("routes")
        val routes = (0 until array.length()).map { i ->
            val row = array.getJSONObject(i)
            val stops = row.getJSONArray("stops")
            SavedRoute(row.get("id") as String, row.get("title") as String, (0 until stops.length()).map { j ->
                val stop = stops.getJSONObject(j)
                require(stop.has("lat") && stop.has("lon")) { "Координаты отсутствуют в записи" }
                val point = if (stop.isNull("lat") && stop.isNull("lon")) null else
                    PlaceCoordinates((stop.get("lat") as Number).toDouble(), (stop.get("lon") as Number).toDouble())
                RouteStop(stop.get("id") as String, stop.get("title") as String, point)
            }, row.get("returnToStart") as Boolean).also(::validate)
        }
        require(routes.map { it.id }.distinct().size == routes.size)
        return routes
    }

    private fun validate(route: SavedRoute) {
        require(route.id.isNotBlank() && route.title.isNotBlank())
        require(route.stops.size <= 500)
        require(route.stops.all { it.id.isNotBlank() && it.title.isNotBlank() })
        require(route.stops.map { it.id }.distinct().size == route.stops.size)
        require(route.stops.all { stop -> stop.coordinates?.let { OfflineGeodesy.leg(it,it) != null } ?: true })
    }

    private fun encodeLibrary(routes: List<SavedRoute>): String {
        val array = JSONArray()
        routes.forEach { route ->
            val stops = JSONArray()
            route.stops.forEach { stop ->
                stops.put(JSONObject().put("id",stop.id).put("title",stop.title)
                    .put("lat",stop.coordinates?.latitude ?: JSONObject.NULL)
                    .put("lon",stop.coordinates?.longitude ?: JSONObject.NULL))
            }
            array.put(JSONObject().put("id",route.id).put("title",route.title)
                .put("returnToStart",route.returnToStart).put("stops",stops))
        }
        return JSONObject().put("version",1).put("routes",array).toString()
    }

    private fun write(routes: List<SavedRoute>) {
        check(prefs.edit().putString("routes",encodeLibrary(routes)).commit() && read() == routes) {
            "Запись маршрутов не подтверждена. Проверь данные перед повтором."
        }
    }

    private companion object { val lock = Any() }
}

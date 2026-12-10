package ru.dikora.app.data.map

enum class RouteMilestone { FIRST_ROUTE, FIVE_ROUTES, FIRST_COMPLETE_ROUTE, FIRST_COMPLETE_LOOP }

data class PersonalRouteStatistics(
    val routes: Int,
    val stops: Long,
    val completeRoutes: Int,
    val plannedDirectMeters: Double,
    val milestones: Set<RouteMilestone>
)

fun personalRouteStatistics(routes: List<SavedRoute>): PersonalRouteStatistics {
    val unique = routes.groupBy { it.id }.values.filter { it.size == 1 }.map { it.single() }
    val complete = unique.mapNotNull { route -> route.geometry().completeMeters?.let { route to it } }
    return PersonalRouteStatistics(unique.size, unique.sumOf { it.stops.size.toLong() },
        complete.size, complete.sumOf { it.second }, buildSet {
            if (unique.isNotEmpty()) add(RouteMilestone.FIRST_ROUTE)
            if (unique.size >= 5) add(RouteMilestone.FIVE_ROUTES)
            if (complete.isNotEmpty()) add(RouteMilestone.FIRST_COMPLETE_ROUTE)
            if (complete.any { it.first.returnToStart }) add(RouteMilestone.FIRST_COMPLETE_LOOP)
        })
}

package ru.dikora.app.data.map

data class RouteLegDetail(val fromTitle: String, val toTitle: String, val direct: DirectLeg?)
data class RouteLegSummary(val legs: List<RouteLegDetail>, val knownMeters: Double, val completeMeters: Double?) {
    val unknownLegCount: Int get() = legs.count { it.direct == null }
}

/** Offline geometric segments only, never a traversable path or magnetic bearing. */
fun routeLegSummary(route: SavedRoute): RouteLegSummary {
    val geometry = route.geometry()
    val titles = route.stops.groupBy { it.id }.mapValues { (_, rows) -> rows.singleOrNull()?.title }
    return RouteLegSummary(geometry.segments.map { segment ->
        RouteLegDetail(titles[segment.fromId] ?: "Неоднозначная точка",
            titles[segment.toId] ?: "Неоднозначная точка", segment.geometry)
    }, geometry.knownMeters, geometry.completeMeters)
}

/** A loop keeps its original start; an open route swaps start and finish. */
fun reverseRoute(route: SavedRoute): SavedRoute {
    if (route.stops.size < 2) return route
    val stops = if (route.returnToStart) listOf(route.stops.first()) + route.stops.drop(1).reversed()
        else route.stops.reversed()
    return route.copy(stops = stops)
}

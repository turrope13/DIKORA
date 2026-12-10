package ru.dikora.app.ui

import androidx.compose.runtime.saveable.listSaver
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.data.planner.PlannerTripType

internal val PlannerJournalLaunchSaver = listSaver<PlannerJournalLaunch?, String>(
    save = { launch -> launch?.let(::encodePlannerJournalLaunch).orEmpty() },
    restore = ::decodePlannerJournalLaunch
)

internal fun encodePlannerJournalLaunch(launch: PlannerJournalLaunch): List<String> =
    listOf(launch.planId, launch.title, launch.type.name,
        launch.placeId.orEmpty(), launch.placeName.orEmpty(), launch.goals, launch.notes,
        (launch.placeId != null).toString(), (launch.placeName != null).toString())

internal fun decodePlannerJournalLaunch(values: List<String>): PlannerJournalLaunch? {
    if (values.size != 9) return null
    val type = PlannerTripType.entries.firstOrNull { it.name == values[2] } ?: return null
    if (values[7] !in listOf("true", "false") || values[8] !in listOf("true", "false")) return null
    return PlannerJournalLaunch(
        planId = values[0], title = values[1], type = type,
        placeId = values[3].takeIf { values[7] == "true" },
        placeName = values[4].takeIf { values[8] == "true" },
        goals = values[5], notes = values[6]
    )
}

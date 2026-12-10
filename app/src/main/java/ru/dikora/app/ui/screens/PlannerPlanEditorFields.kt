package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.planner.ExpeditionTemplate
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType

internal class PlannerPlanEditorFields(
    val title: MutableState<String>,
    val type: MutableState<PlannerTripType>,
    val startsAt: MutableState<Long>,
    val durationMinutes: MutableState<String>,
    val placeId: MutableState<String?>,
    val notes: MutableState<String>,
    val goals: MutableState<String>,
    val status: MutableState<PlannerStatus>,
    val selectedKitIds: MutableState<List<String>>,
    val selectedTemplate: MutableState<ExpeditionTemplate?>
)

@Composable
internal fun rememberPlannerPlanEditorFields(
    initial: PlannerPlan?,
    initialStatus: PlannerStatus
): PlannerPlanEditorFields {
    val id = initial?.id
    return PlannerPlanEditorFields(
        title = rememberSaveable(id) { mutableStateOf(initial?.title.orEmpty()) },
        type = rememberSaveable(id) { mutableStateOf(initial?.type ?: PlannerTripType.FISHING) },
        startsAt = rememberSaveable(id) { mutableLongStateOf(initial?.startsAt ?: System.currentTimeMillis()) },
        durationMinutes = rememberSaveable(id) { mutableStateOf((initial?.durationMinutes ?: 240).toString()) },
        placeId = rememberSaveable(id) { mutableStateOf(initial?.placeId) },
        notes = rememberSaveable(id) { mutableStateOf(initial?.notes.orEmpty()) },
        goals = rememberSaveable(id) { mutableStateOf(initial?.goals.orEmpty()) },
        status = rememberSaveable(id) { mutableStateOf(initialStatus) },
        selectedKitIds = rememberSaveable(id) { mutableStateOf<List<String>>(ArrayList(initial?.gearKitIds.orEmpty())) },
        selectedTemplate = rememberSaveable(id) { mutableStateOf<ExpeditionTemplate?>(null) }
    )
}

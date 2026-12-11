package ru.dikora.app.data.core

enum class ExpeditionArea { DESTINATION, COORDINATES, CHECKLIST, EQUIPMENT, SAFETY, WEATHER }
enum class ReviewState { READY, ACTION_NEEDED, UNKNOWN, NOT_CONFIGURED }
data class ExpeditionReviewInput(
    val destinationSelected: Boolean,
    val destinationResolved: Boolean,
    val coordinatesValid: Boolean,
    val checklistTotal: Int,
    val checklistDone: Int,
    val equipmentConfigured: Boolean,
    val equipmentReady: Boolean?,
    val safetyLinked: Boolean?,
    val weatherRecorded: Boolean?
)
data class ExpeditionReview(val areas: Map<ExpeditionArea, ReviewState>) {
    val readyCount get() = areas.values.count { it == ReviewState.READY }
    val attentionCount get() = areas.values.count { it != ReviewState.READY }
}
fun reviewExpedition(input: ExpeditionReviewInput): ExpeditionReview = ExpeditionReview(linkedMapOf(
    ExpeditionArea.DESTINATION to when {
        !input.destinationSelected -> ReviewState.NOT_CONFIGURED
        input.destinationResolved -> ReviewState.READY
        else -> ReviewState.UNKNOWN
    },
    ExpeditionArea.COORDINATES to when {
        !input.destinationSelected -> ReviewState.NOT_CONFIGURED
        !input.destinationResolved -> ReviewState.UNKNOWN
        input.coordinatesValid -> ReviewState.READY
        else -> ReviewState.ACTION_NEEDED
    },
    ExpeditionArea.CHECKLIST to when {
        input.checklistTotal < 0 || input.checklistDone !in 0..input.checklistTotal -> ReviewState.UNKNOWN
        input.checklistTotal == 0 -> ReviewState.NOT_CONFIGURED
        input.checklistDone == input.checklistTotal -> ReviewState.READY
        else -> ReviewState.ACTION_NEEDED
    },
    ExpeditionArea.EQUIPMENT to when {
        !input.equipmentConfigured -> ReviewState.NOT_CONFIGURED
        input.equipmentReady == null -> ReviewState.UNKNOWN
        input.equipmentReady -> ReviewState.READY
        else -> ReviewState.ACTION_NEEDED
    },
    ExpeditionArea.SAFETY to when (input.safetyLinked) {
        null -> ReviewState.UNKNOWN
        true -> ReviewState.READY
        false -> ReviewState.NOT_CONFIGURED
    },
    ExpeditionArea.WEATHER to when (input.weatherRecorded) {
        null -> ReviewState.UNKNOWN
        true -> ReviewState.READY
        false -> ReviewState.NOT_CONFIGURED
    }
))

/** A missing or ambiguous reference must never count as prepared equipment. */
fun reviewEquipmentReferences(
    selectedKitIds: Collection<String>, availableKitIds: Collection<String>,
    selectedItemIds: Collection<String>, availableItemIds: Collection<String>,
    prepared: Boolean?
): Boolean? {
    if (unresolvedReferenceIds(selectedKitIds, availableKitIds).isNotEmpty() ||
        unresolvedReferenceIds(selectedItemIds, availableItemIds).isNotEmpty()) return false
    return prepared
}

/** Distinct selected IDs that do not resolve to exactly one available record. */
fun unresolvedReferenceIds(selected: Collection<String>, available: Collection<String>): Set<String> {
    val counts = available.groupingBy { it }.eachCount()
    return selected.filterTo(linkedSetOf()) { it.isBlank() || counts[it] != 1 }
}

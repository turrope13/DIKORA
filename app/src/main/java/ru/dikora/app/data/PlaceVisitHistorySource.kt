package ru.dikora.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.dikora.app.data.journal.JournalRepository

/** MAP-facing read model; keeps MAP screens decoupled from Room and JOURNAL entities. */
data class PlaceVisitHistoryOuting(
    val id: String,
    val title: String,
    val startedAt: Long,
    val updatedAt: Long,
    val kindLabel: String
)

fun interface PlaceVisitHistorySource {
    fun observeOutings(): Flow<List<PlaceVisitHistoryOuting>>
}

/** App-boundary adapter translating the existing JOURNAL repository into MAP's small read model. */
class JournalPlaceVisitHistorySource(
    private val journalRepository: JournalRepository
) : PlaceVisitHistorySource {
    override fun observeOutings(): Flow<List<PlaceVisitHistoryOuting>> =
        journalRepository.observeOutings().map { outings ->
            outings.map { outing ->
                PlaceVisitHistoryOuting(
                    id = outing.id,
                    title = outing.title,
                    startedAt = outing.startedAt,
                    updatedAt = outing.updatedAt,
                    kindLabel = outing.kind.label
                )
            }
        }
}

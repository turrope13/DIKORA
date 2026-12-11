package ru.dikora.app.data.planner

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

class PlannerRepository(private val storage: PlannerStorage) {
    private val mutex = PLANNER_MUTATION_MUTEX

    fun load(): PlannerLoadResult = storage.load()

    /** A creation ID owned by a restored editor makes retries return the already saved plan. */
    suspend fun save(draft: PlannerPlanDraft, creationId: UUID? = null): Result<PlannerPlan> = withContext(Dispatchers.IO) {
        mutex.withLock {
            capture {
                validateDraft(draft)
                var saved: PlannerPlan? = null
                when (val update = storage.update { current ->
                    val existing = draft.id?.let { id ->
                        val matches = current.filter { it.id == id }
                        require(matches.size == 1) { "План не найден или его ID неоднозначен." }
                        matches.single()
                    }
                    if (existing == null) {
                        val previous = creationId?.let { token -> current.singleOrNull { it.id == token.toString() } }
                        if (previous != null) {
                            saved = previous
                            current
                        } else {
                            val plan = draft.toPlan(null).let { candidate ->
                                creationId?.let { candidate.copy(id = it.toString()) } ?: candidate
                            }
                            require(current.none { it.id == plan.id }) { "Не удалось назначить уникальный ID плану." }
                            saved = plan
                            listOf(plan) + current
                        }
                    } else {
                        require(draft.expectedUpdatedAt == null || draft.expectedUpdatedAt == existing.updatedAt) {
                            "План изменился после открытия редактора. Открой актуальную запись."
                        }
                        val edited = draft.toPlan(existing)
                        saved = edited
                        current.map { if (it.id == existing.id) edited else it }
                    }
                }) {
                    is PlannerUpdateResult.Updated -> requireNotNull(saved)
                    is PlannerUpdateResult.Rejected -> error(update.message)
                    is PlannerUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    suspend fun setStatus(planId: String, status: PlannerStatus): Result<PlannerPlan> = mutatePlan(planId) { it.copy(status = status) }

    suspend fun setGearKits(planId: String, kitIds: Set<String>): Result<PlannerPlan> = mutatePlan(planId) {
        require(kitIds.none(String::isBlank)) { "ID комплекта указан неверно." }
        it.copy(gearKitIds = kitIds.toList())
    }

    suspend fun addChecklistEntry(planId: String, title: String, kind: PlannerChecklistKind): Result<PlannerPlan> = mutatePlan(planId) { plan ->
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Укажи название пункта." }
        plan.copy(checklist = plan.checklist + PlannerChecklistEntry(title = cleanTitle, kind = kind))
    }

    suspend fun updateChecklistEntry(planId: String, entryId: String, title: String, isCompleted: Boolean): Result<PlannerPlan> =
        mutatePlan(planId) { plan ->
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty()) { "Название пункта не может быть пустым." }
            require(plan.checklist.any { it.id == entryId }) { "Пункт чек-листа не найден." }
            plan.copy(checklist = plan.checklist.map { entry ->
                if (entry.id == entryId) entry.copy(title = cleanTitle, isCompleted = isCompleted) else entry
            })
        }

    suspend fun renameChecklistEntry(planId: String, entryId: String, title: String): Result<PlannerPlan> =
        mutatePlan(planId) { plan ->
            val cleanTitle = title.trim()
            require(cleanTitle.isNotEmpty()) { "Название пункта не может быть пустым." }
            require(plan.checklist.any { it.id == entryId }) { "Пункт чек-листа не найден." }
            plan.copy(checklist = plan.checklist.map { if (it.id == entryId) it.copy(title = cleanTitle) else it })
        }

    suspend fun setChecklistCompleted(planId: String, entryId: String, completed: Boolean): Result<PlannerPlan> =
        mutatePlan(planId) { plan ->
            require(plan.checklist.any { it.id == entryId }) { "Пункт чек-листа не найден." }
            plan.copy(checklist = plan.checklist.map { if (it.id == entryId) it.copy(isCompleted = completed) else it })
        }

    suspend fun deleteChecklistEntry(planId: String, entryId: String): Result<PlannerPlan> = mutatePlan(planId) { plan ->
        require(plan.checklist.any { it.id == entryId }) { "Пункт чек-листа не найден." }
        plan.copy(checklist = plan.checklist.filterNot { it.id == entryId })
    }

    /** Adds JOURNAL IDs only. Multiple factual outings per plan are supported. */
    suspend fun linkOuting(planId: String, outingId: String): Result<PlannerPlan> = mutatePlan(planId) { plan ->
        require(outingId.isNotBlank()) { "ID выезда указан неверно." }
        if (outingId in plan.linkedOutingIds) plan else plan.copy(linkedOutingIds = plan.linkedOutingIds + outingId)
    }

    suspend fun deletePlan(planId: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            capture {
                when (val update = storage.update { plans ->
                    require(plans.count { it.id == planId } == 1) { "План не найден или его ID неоднозначен." }
                    plans.filterNot { it.id == planId }
                }) {
                    is PlannerUpdateResult.Updated -> Unit
                    is PlannerUpdateResult.Rejected -> error(update.message)
                    is PlannerUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    private suspend fun mutatePlan(planId: String, transform: (PlannerPlan) -> PlannerPlan): Result<PlannerPlan> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                capture {
                    var resultPlan: PlannerPlan? = null
                    when (val update = storage.update { plans ->
                        val matches = plans.filter { it.id == planId }
                        require(matches.size == 1) { "План не найден или его ID неоднозначен." }
                        val before = matches.single()
                        val proposed = transform(before)
                        val changed = if (proposed == before) before else proposed.copy(updatedAt = nextPlannerVersion(before.updatedAt))
                        resultPlan = changed
                        plans.map { if (it.id == planId) changed else it }
                    }) {
                        is PlannerUpdateResult.Updated -> requireNotNull(resultPlan)
                        is PlannerUpdateResult.Rejected -> error(update.message)
                        is PlannerUpdateResult.WriteFailed -> error(update.message)
                    }
                }
            }
        }

    private fun validateDraft(draft: PlannerPlanDraft) {
        require(draft.title.isNotBlank()) { "Укажи название плана." }
        require(draft.startsAt > 0L) { "Укажи дату и время начала." }
        require(draft.durationMinutes in 1..525_600) { "Длительность должна быть от 1 минуты до года." }
        require(draft.placeId == null || draft.placeId.isNotBlank()) { "ID места указан неверно." }
        require(draft.gearKitIds.none(String::isBlank)) { "ID комплекта указан неверно." }
        require(draft.checklist.all { it.id.isNotBlank() && it.title.isNotBlank() }) { "Пункты чек-листа должны иметь ID и название." }
        require(draft.checklist.map { it.id }.distinct().size == draft.checklist.size) { "ID пунктов чек-листа не должны повторяться." }
        require(draft.startsAt <= Long.MAX_VALUE - draft.durationMinutes * 60_000L) { "Дата окончания выезда выходит за допустимый диапазон." }
    }

    private inline fun <T> capture(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    private companion object {
        val PLANNER_MUTATION_MUTEX = Mutex()
    }
}

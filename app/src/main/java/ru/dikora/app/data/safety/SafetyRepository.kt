package ru.dikora.app.data.safety

import java.util.UUID

data class SafetyPlanDraft(
    val id: String? = null,
    val title: String,
    val type: SafetyTripType,
    val place: String = "",
    val returnAt: Long? = null,
    val participants: String = "",
    val trustedContact: String = "",
    val notes: String = ""
)

class SafetyRepository(private val storage: SafetyStorage) {
    fun load(): SafetyLoadResult = storage.load()

    fun savePlan(draft: SafetyPlanDraft): Result<SafetyPlan> = mutate { snapshot ->
        val title = draft.title.trim()
        require(title.isNotEmpty()) { "Укажи название поездки." }
        require(draft.returnAt == null || draft.returnAt > 0L) { "Укажи корректное время возвращения." }
        val existing = draft.id?.let { id -> snapshot.plans.singleOrNull { it.id == id } ?: error("План не найден.") }
        val now = System.currentTimeMillis()
        require(existing?.updatedAt != Long.MAX_VALUE) { "Версия плана исчерпана." }
        val plan = SafetyPlan(
            id = existing?.id ?: draft.id ?: UUID.randomUUID().toString(), title = title, type = draft.type,
            place = draft.place.trim(), returnAt = draft.returnAt,
            participants = draft.participants.trim(), trustedContact = draft.trustedContact.trim(), notes = draft.notes.trim(),
            status = existing?.status ?: SafetyPlanStatus.ACTIVE,
            createdAt = existing?.createdAt ?: now, updatedAt = maxOf(now, (existing?.updatedAt ?: 0L) + 1L)
        )
        snapshot.copy(plans = if (existing == null) listOf(plan) + snapshot.plans else snapshot.plans.map { if (it.id == plan.id) plan else it }) to plan
    }

    fun setPlanStatus(planId: String, status: SafetyPlanStatus): Result<SafetyPlan> = mutate { snapshot ->
        val plan = snapshot.plans.singleOrNull { it.id == planId } ?: error("План не найден.")
        require(plan.updatedAt != Long.MAX_VALUE) { "Версия плана исчерпана." }
        val changed = plan.copy(status = status, updatedAt = maxOf(System.currentTimeMillis(), plan.updatedAt + 1L))
        snapshot.copy(plans = snapshot.plans.map { if (it.id == planId) changed else it }) to changed
    }

    fun deletePlan(planId: String): Result<Unit> = mutate { snapshot ->
        require(planId.isNotBlank() && snapshot.plans.count { it.id == planId } == 1) { "План не найден или его ID неоднозначен." }
        snapshot.copy(plans = snapshot.plans.filterNot { it.id == planId }) to Unit
    }

    fun saveContact(id: String? = null, name: String, phone: String, relationship: String = ""): Result<SafetyContact> = mutate { snapshot ->
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        require(cleanName.isNotEmpty()) { "Укажи имя контакта." }
        require(cleanPhone.isNotEmpty()) { "Укажи номер телефона." }
        val existing = id?.let { value -> snapshot.contacts.singleOrNull { it.id == value } ?: error("Контакт не найден.") }
        val contact = SafetyContact(existing?.id ?: id ?: UUID.randomUUID().toString(), cleanName, cleanPhone, relationship.trim())
        snapshot.copy(contacts = if (existing == null) listOf(contact) + snapshot.contacts else snapshot.contacts.map { if (it.id == contact.id) contact else it }) to contact
    }

    fun deleteContact(id: String): Result<Unit> = mutate { snapshot ->
        require(id.isNotBlank() && snapshot.contacts.count { it.id == id } == 1) { "Контакт не найден или его ID неоднозначен." }
        snapshot.copy(contacts = snapshot.contacts.filterNot { it.id == id }) to Unit
    }

    fun setChecklistChecked(kind: SafetyChecklistKind, itemId: String, checked: Boolean): Result<Unit> = mutate { snapshot ->
        val group = snapshot.checklists.singleOrNull { it.kind == kind } ?: error("Чек-лист не найден.")
        require(itemId.isNotBlank() && group.items.count { it.id == itemId } == 1) { "Пункт чек-листа не найден или его ID неоднозначен." }
        val changed = group.copy(items = group.items.map { if (it.id == itemId) it.copy(checked = checked) else it })
        snapshot.copy(checklists = snapshot.checklists.map { if (it.kind == kind) changed else it }) to Unit
    }

    fun addChecklistItem(kind: SafetyChecklistKind, title: String): Result<SafetyChecklistItem> = mutate { snapshot ->
        val clean = title.trim()
        require(clean.isNotEmpty()) { "Укажи название пункта." }
        val group = snapshot.checklists.singleOrNull { it.kind == kind } ?: error("Чек-лист не найден.")
        val item = SafetyChecklistItem(title = clean)
        snapshot.copy(checklists = snapshot.checklists.map { if (it.kind == kind) it.copy(items = it.items + item) else it }) to item
    }

    fun updateChecklistItem(kind: SafetyChecklistKind, itemId: String, title: String): Result<Unit> = mutate { snapshot ->
        val clean = title.trim()
        require(clean.isNotEmpty()) { "Название пункта не может быть пустым." }
        val group = snapshot.checklists.singleOrNull { it.kind == kind } ?: error("Чек-лист не найден.")
        require(itemId.isNotBlank() && group.items.count { it.id == itemId } == 1) { "Пункт чек-листа не найден или его ID неоднозначен." }
        val changed = group.copy(items = group.items.map { if (it.id == itemId) it.copy(title = clean) else it })
        snapshot.copy(checklists = snapshot.checklists.map { if (it.kind == kind) changed else it }) to Unit
    }

    fun deleteChecklistItem(kind: SafetyChecklistKind, itemId: String): Result<Unit> = mutate { snapshot ->
        val group = snapshot.checklists.singleOrNull { it.kind == kind } ?: error("Чек-лист не найден.")
        require(itemId.isNotBlank() && group.items.count { it.id == itemId } == 1) { "Пункт чек-листа не найден или его ID неоднозначен." }
        val changed = group.copy(items = group.items.filterNot { it.id == itemId })
        snapshot.copy(checklists = snapshot.checklists.map { if (it.kind == kind) changed else it }) to Unit
    }

    fun restoreDefaultChecklists(): Result<Unit> = mutate { snapshot ->
        snapshot.copy(checklists = defaultSafetyChecklists()) to Unit
    }

    private fun <T> mutate(change: (SafetySnapshot) -> Pair<SafetySnapshot, T>): Result<T> = try {
        var operationResult: T? = null
        when (val updated = storage.update { before ->
            val (snapshot, result) = change(before)
            operationResult = result
            snapshot
        }) {
            is SafetyWriteResult.Success -> {
                val committedResult = operationResult
                if (committedResult == null) Result.failure(IllegalStateException("Операция SAFETY не вернула результат."))
                else Result.success(committedResult)
            }
            is SafetyWriteResult.Failure -> Result.failure(IllegalStateException(updated.message))
        }
    } catch (error: Exception) {
        Result.failure(error)
    }
}

package ru.dikora.app.data.safety

import java.util.UUID

enum class SafetyTripType(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота"), HIKE("Отдых / поход")
}

enum class SafetyPlanStatus(val label: String) {
    ACTIVE("Активен"), RETURNED("Возвращение подтверждено"), CANCELLED("Отменён")
}

enum class SafetyChecklistKind(val label: String) {
    BEFORE_DEPARTURE("Перед выходом"), EQUIPMENT("Снаряжение и необходимые вещи"), BEFORE_RETURN("Проверка перед возвращением")
}

data class SafetyPlan(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: SafetyTripType,
    val place: String = "",
    val returnAt: Long? = null,
    val participants: String = "",
    val trustedContact: String = "",
    val notes: String = "",
    val status: SafetyPlanStatus = SafetyPlanStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt
)

data class SafetyContact(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String,
    val relationship: String = ""
)

data class SafetyChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val checked: Boolean = false
)

data class SafetyChecklistGroup(val kind: SafetyChecklistKind, val items: List<SafetyChecklistItem>)

data class SafetySnapshot(
    val plans: List<SafetyPlan> = emptyList(),
    val contacts: List<SafetyContact> = emptyList(),
    val checklists: List<SafetyChecklistGroup> = defaultSafetyChecklists()
)

sealed interface SafetyLoadResult {
    data class Success(val snapshot: SafetySnapshot) : SafetyLoadResult
    data class Failure(val message: String) : SafetyLoadResult
}

sealed interface SafetyWriteResult {
    data class Success(val snapshot: SafetySnapshot) : SafetyWriteResult
    data class Failure(val message: String) : SafetyWriteResult
}

fun defaultSafetyChecklists(): List<SafetyChecklistGroup> = listOf(
    SafetyChecklistGroup(SafetyChecklistKind.BEFORE_DEPARTURE, listOf(
        SafetyChecklistItem("departure-weather", "Проверить прогноз и предупреждения"),
        SafetyChecklistItem("departure-route", "Сообщить доверенному лицу место и план возвращения"),
        SafetyChecklistItem("departure-health", "Оценить самочувствие и условия поездки"),
        SafetyChecklistItem("departure-charge", "Зарядить телефон и взять резервное питание")
    )),
    SafetyChecklistGroup(SafetyChecklistKind.EQUIPMENT, listOf(
        SafetyChecklistItem("gear-water", "Вода и подходящая одежда"),
        SafetyChecklistItem("gear-light", "Фонарь и запас питания"),
        SafetyChecklistItem("gear-first-aid", "Индивидуально необходимая аптечка"),
        SafetyChecklistItem("gear-navigation", "Карта или другое средство навигации"),
        SafetyChecklistItem("gear-communication", "Средство связи и контакты на случай ЧС")
    )),
    SafetyChecklistGroup(SafetyChecklistKind.BEFORE_RETURN, listOf(
        SafetyChecklistItem("return-person", "Сообщить доверенному лицу, что возвращение началось"),
        SafetyChecklistItem("return-group", "Проверить, что все участники вместе и в безопасности"),
        SafetyChecklistItem("return-equipment", "Проверить людей, снаряжение и транспорт")
    ))
)

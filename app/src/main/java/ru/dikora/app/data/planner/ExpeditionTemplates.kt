package ru.dikora.app.data.planner

enum class ExpeditionTemplate(val label: String, val type: PlannerTripType, val minutes: Int, val tasks: List<String>, val items: List<String>) {
    FISHING("Рыболовный выезд", PlannerTripType.FISHING, 360, listOf("Проверить местные правила рыбалки", "Проверить прогноз и условия на воде", "Сообщить план возвращения"), listOf("Снасти", "Вода", "Аптечка")),
    HUNTING("Охотничий выезд", PlannerTripType.HUNTING, 360, listOf("Проверить разрешения и местные ограничения", "Проверить прогноз", "Согласовать контрольное время"), listOf("Документы", "Аптечка", "Средства связи")),
    WALK("Поход на природу", PlannerTripType.REST, 240, listOf("Проверить маршрут", "Проверить прогноз", "Подготовить офлайн-карту"), listOf("Вода", "Аптечка", "Подходящая одежда")),
    EXPEDITION("Длительная экспедиция", PlannerTripType.REST, 1440, listOf("Проверить маршрут и запасные варианты", "Согласовать контрольное время", "Проверить доступность офлайн-данных"), listOf("Запас воды и еды", "Аптечка", "Источник питания", "Средства связи"));

    fun newChecklist(): List<PlannerChecklistEntry> =
        tasks.map { PlannerChecklistEntry(title = it, kind = PlannerChecklistKind.TASK) } +
        items.map { PlannerChecklistEntry(title = it, kind = PlannerChecklistKind.REQUIRED_ITEM) }
}

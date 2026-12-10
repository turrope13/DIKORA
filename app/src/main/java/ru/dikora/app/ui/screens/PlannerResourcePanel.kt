package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.planner.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun PlannerResourcePanel(plan: PlannerPlan) {
    var expanded by rememberSaveable(plan.id) { mutableStateOf(false) }
    var participants by rememberSaveable(plan.id) { mutableStateOf("1") }
    var water by rememberSaveable(plan.id) { mutableStateOf("") }
    var food by rememberSaveable(plan.id) { mutableStateOf("") }
    var cost by rememberSaveable(plan.id) { mutableStateOf("") }
    var reserve by rememberSaveable(plan.id) { mutableStateOf("0") }
    val end = plannedExpeditionEnd(plan.startsAt, plan.durationMinutes)
    val endLabel = end?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT)) }
    Text("Плановое окончание: ${endLabel ?: "не рассчитано"}", style = MaterialTheme.typography.bodySmall)
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Скрыть расчёт ресурсов" else "Рассчитать ресурсы группы") }
    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Расчёт по вашим нормам на человека за 24 часа. Не является рекомендацией по безопасному запасу воды или питания.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(participants, { participants = it.take(4) }, label = { Text("Участников (1–1000)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(water, { water = it.take(12) }, label = { Text("Вода, л/чел./сутки") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(food, { food = it.take(12) }, label = { Text("Еда, кг/чел./сутки") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(cost, { cost = it.take(12) }, label = { Text("Расходы, ₽/чел./сутки") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(reserve, { reserve = it.take(3) }, label = { Text("Резерв, % (0–100)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val rates = listOf(water, food, cost)
            val validRates = rates.all { it.isBlank() || parseExpeditionRate(it) != null }
            val count = participants.toIntOrNull()
            val percent = reserve.toIntOrNull()
            val result = if (validRates && count != null && percent != null)
                estimateExpeditionResources(plan.durationMinutes, count, parseExpeditionRate(water),
                    parseExpeditionRate(food), parseExpeditionRate(cost), percent) else null
            if (result == null) Text("Проверьте числовые значения.", color = MaterialTheme.colorScheme.error)
            else {
                Text("Человеко-суток: ${result.participantDays.toPlainString()}", style = MaterialTheme.typography.titleSmall)
                Text("Вода: ${result.waterLiters?.toPlainString()?.plus(" л") ?: "норма не задана"}")
                Text("Еда: ${result.foodKilograms?.toPlainString()?.plus(" кг") ?: "норма не задана"}")
                Text("Расходы: ${result.budget?.toPlainString()?.plus(" ₽") ?: "норма не задана"}")
                Text("Учтён резерв $percent%. Расчёт предварительный; не изменяет план и список снаряжения.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

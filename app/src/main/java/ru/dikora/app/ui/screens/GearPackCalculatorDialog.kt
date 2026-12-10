package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.gear.*
import java.math.BigDecimal

@Composable
internal fun GearPackCalculatorDialog(kit: GearKit, items: List<GearItem>, onDismiss: () -> Unit) {
    var quantities by remember(kit.id) { mutableStateOf(emptyMap<String, String>()) }
    var weights by remember(kit.id) { mutableStateOf(emptyMap<String, String>()) }
    val ids = kit.itemIds.distinct()
    val parsed = ids.associateWith { id ->
        val quantity = (quantities[id] ?: "1").toIntOrNull()
        val rawWeight = weights[id].orEmpty()
        val weight = rawWeight.toLongOrNull()
        if (quantity == null || (rawWeight.isNotBlank() && weight == null)) null else GearPackInput(quantity, weight)
    }
    val estimate = if (parsed.values.any { it == null }) null
        else estimateGearPack(kit, items, parsed.mapValues { it.value!! })
    fun kg(grams: Long) = BigDecimal.valueOf(grams, 3).stripTrailingZeros().toPlainString() + " кг"
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Вес и комплектность · ${kit.name}") },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Введите количество для поездки и вес одной единицы в граммах. Пустой вес неизвестен, а не равен нулю. Расчёт временный, инвентарь не изменяется.", style = MaterialTheme.typography.bodySmall)
                if (ids.isEmpty()) Text("Комплект пуст.")
                val grouped = remember(items) { items.distinct().groupBy { it.id } }
                ids.forEach { id ->
                    val matches = grouped[id].orEmpty()
                    val item = matches.singleOrNull()
                    Text(item?.name ?: "Недоступная позиция", style = MaterialTheme.typography.titleSmall)
                    Text(if (item == null) "Нет однозначной записи инвентаря" else "В наличии: ${item.quantity} · ${item.condition.label}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(quantities[id] ?: "1", { quantities = quantities + (id to it.take(6)) },
                        label = { Text("Взять, шт.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(weights[id].orEmpty(), { weights = weights + (id to it.take(9)) },
                        label = { Text("Вес одной единицы, г") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    estimate?.lines?.firstOrNull { it.id == id }?.shortage?.takeIf { it > 0 }?.let {
                        Text("Не хватает: $it шт.", color = MaterialTheme.colorScheme.error)
                    }
                    HorizontalDivider()
                }
                if (estimate == null) Text("Проверьте количество и вес.", color = MaterialTheme.colorScheme.error)
                else {
                    Text("Единиц к упаковке: ${estimate.units}")
                    Text("Известный вес: ${kg(estimate.knownGrams)}")
                    Text("Полный вес: ${estimate.completeGrams?.let(::kg) ?: "не рассчитан"}")
                    Text("Нехватка по известным остаткам: ${estimate.shortageUnits} шт.")
                    Text("Позиций без полного набора данных: ${estimate.unresolvedPositions}")
                    Text("Проверка количества и веса не подтверждает исправность и безопасность комплекта.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }, confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}

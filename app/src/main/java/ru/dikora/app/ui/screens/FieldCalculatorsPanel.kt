package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.core.*
import ru.dikora.app.data.map.OfflineGeodesy
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun FieldCalculatorsPanel() {
    var tool by rememberSaveable { mutableStateOf("") }
    listOf("travel" to "Время движения", "bearing" to "Расстояние и азимут", "scale" to "Масштаб карты").forEach { (id, label) ->
        OutlinedButton(onClick = { tool = if (tool == id) "" else id },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(if (tool == id) "Скрыть · $label" else label)
        }
    }
    when (tool) {
        "travel" -> FieldTravelCalculator()
        "bearing" -> FieldBearingCalculator()
        "scale" -> FieldScaleCalculator()
    }
    Text("Расчёты автономные и ориентировочные. Не учитывают проходимость, рельеф, погоду и препятствия.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun FieldNumericInput(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(value, { onChange(it.take(20)) }, label = { Text(label) },
        singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun FieldTravelCalculator() {
    var distance by rememberSaveable { mutableStateOf("") }
    var speed by rememberSaveable { mutableStateOf("") }
    var breaks by rememberSaveable { mutableStateOf("0") }
    FieldNumericInput(distance, { distance = it }, "Расстояние по маршруту, км")
    FieldNumericInput(speed, { speed = it }, "Средняя скорость движения, км/ч")
    FieldNumericInput(breaks, { breaks = it }, "Сумма остановок, мин")
    val d = parseFieldDecimal(distance)
    val v = parseFieldDecimal(speed)
    val b = breaks.toIntOrNull()
    val estimate = if (d != null && v != null && b != null) estimateFieldTravel(d, v, b) else null
    fun duration(minutes: Long) = "${minutes / 60} ч ${minutes % 60} мин"
    if (estimate != null) {
        Text("Движение: ${duration(estimate.movingMinutes)}")
        Text("Всего: ${duration(estimate.totalMinutes)}", style = MaterialTheme.typography.titleMedium)
    } else Text("Укажите расстояние 0–10 000 км, скорость 0,01–300 км/ч и остановки 0–10 080 мин.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun FieldBearingCalculator() {
    var latA by rememberSaveable { mutableStateOf("") }
    var lonA by rememberSaveable { mutableStateOf("") }
    var latB by rememberSaveable { mutableStateOf("") }
    var lonB by rememberSaveable { mutableStateOf("") }
    FieldNumericInput(latA, { latA = it }, "Широта точки A")
    FieldNumericInput(lonA, { lonA = it }, "Долгота точки A")
    FieldNumericInput(latB, { latB = it }, "Широта точки B")
    FieldNumericInput(lonB, { lonB = it }, "Долгота точки B")
    val from = (CoordinateValidator.parse(latA, lonA) as? CoordinateInputResult.Valid)?.coordinates
    val to = (CoordinateValidator.parse(latB, lonB) as? CoordinateInputResult.Valid)?.coordinates
    val forward = if (from != null && to != null) OfflineGeodesy.leg(from, to) else null
    val back = if (from != null && to != null) OfflineGeodesy.leg(to, from) else null
    fun bearing(value: Double?) = value?.let { "${it.roundToInt() % 360}° ${OfflineGeodesy.cardinalDirection(it).orEmpty()}" } ?: "не определён"
    if (forward != null) {
        Text(String.format(Locale.getDefault(), "По прямой: %.3f км", forward.meters / 1000), style = MaterialTheme.typography.titleMedium)
        Text("Начальный азимут A → B: ${bearing(forward.bearingDegrees)}")
        Text("Начальный азимут B → A: ${bearing(back?.bearingDegrees)}")
    } else Text("Введите обе пары координат в десятичных градусах.", style = MaterialTheme.typography.bodySmall)
    Text("Азимут от истинного, а не магнитного севера. Обратный азимут рассчитывается отдельно.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun FieldScaleCalculator() {
    var centimeters by rememberSaveable { mutableStateOf("") }
    var denominator by rememberSaveable { mutableStateOf("50000") }
    FieldNumericInput(centimeters, { centimeters = it }, "Измерено на карте, см")
    FieldNumericInput(denominator, { denominator = it }, "Масштаб 1 : …")
    val cm = parseFieldDecimal(centimeters)
    val scale = denominator.toLongOrNull()
    val meters = if (cm != null && scale != null) mapScaleDistanceMeters(cm, scale) else null
    if (meters != null) Text("На местности по масштабу: ${meters.toPlainString()} м", style = MaterialTheme.typography.titleMedium)
    else Text("Укажите измеренное расстояние и положительный знаменатель масштаба.", style = MaterialTheme.typography.bodySmall)
}

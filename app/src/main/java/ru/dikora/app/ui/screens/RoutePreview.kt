package ru.dikora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.data.map.OfflineGeodesy

@Composable
fun RoutePreview(route: SavedRoute) {
    val valid = route.stops.mapNotNull { stop ->
        stop.coordinates?.takeIf { OfflineGeodesy.leg(it,it) != null }?.let { stop.id to it }
    }
    if (valid.isEmpty()) return
    val origin = valid.first().second.longitude
    val points = valid.associate { (id,p) -> id to (((p.longitude-origin+540.0)%360.0-180.0) to p.latitude) }
    val minX = points.values.minOf { it.first }
    val maxX = points.values.maxOf { it.first }
    val minY = points.values.minOf { it.second }
    val maxY = points.values.maxOf { it.second }
    val color = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surfaceVariant
    val geometry = route.geometry()
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        drawRect(background)
        val pad = 16.dp.toPx()
        fun position(id: String): Offset? = points[id]?.let { (x,y) ->
            Offset(
                if (maxX == minX) size.width/2 else pad + ((x-minX)/(maxX-minX)).toFloat()*(size.width-2*pad),
                if (maxY == minY) size.height/2 else size.height-pad-((y-minY)/(maxY-minY)).toFloat()*(size.height-2*pad)
            )
        }
        geometry.segments.filter { it.geometry != null }.forEach { segment ->
            val a = position(segment.fromId)
            val b = position(segment.toId)
            if (a != null && b != null) drawLine(color,a,b,strokeWidth=3.dp.toPx())
        }
        points.keys.forEach { id -> position(id)?.let { drawCircle(color,5.dp.toPx(),it) } }
    }
    Text("Схема остановок · не карта и не навигация", style = MaterialTheme.typography.bodySmall)
}

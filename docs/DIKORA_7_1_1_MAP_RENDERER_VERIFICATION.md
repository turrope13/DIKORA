# DIKORA 7.1.1 — Проверка рендерера и слоёв (MAP RENDERER VERIFICATION)

## 1. Проверка жизненного цикла рендерера

### 1.1. Создание и переиспользование `MapView`
- В `MapsforgeMapSurface` используется ключ `androidx.compose.runtime.key(entry.id)`:
  При переключении активной карты предыдущий экземпляр `MapView` демонтируется, его `DisposableEffect` гарантированно вызывает `view.destroyAll()`, закрывает старый `openedMap.close()`, освобождает память `TileCache` и отписывает `LifecycleObserver` и `mapViewPosition.Observer`.
- Новый экземпляр создаётся с чистым состоянием слоёв, что исключает наслоение базовых тайлов разных карт.

### 1.2. Обработка ухода приложения в фон (Background/Foreground)
- Слушатель `LifecycleEventObserver` корректно пробрасывает события:
  - `Lifecycle.Event.ON_RESUME` $\rightarrow$ `view.onResume()`
  - `Lifecycle.Event.ON_PAUSE` $\rightarrow$ `view.onPause()`
- Это останавливает потоки фонового рендеринга тайлов Mapsforge, когда приложение свернуто, экономя заряд аккумулятора в автономном походе.

---

## 2. Проверка слоёв меток и кластеризации

### 2.1. Связка `PlaceOverlayProvider` и `MapsforgeMapProvider`
- В методе `syncPlaceMarkers` выполняется:
  ```kotlin
  val clusters = PlaceOverlayProvider.clusterPoints(request.points)
  ```
- Для каждого кластера создаётся `Marker` с координатами `cluster.center` (центроид точек кластера).
- Растровое изображение маркера генерируется через `createPlaceMarkerBitmap`:
  - Если точка одна: цвет фона соответствует категории (`FISHING`, `HUNTING`, `UNIVERSAL`, `CAMP`, `PARKING`, `OTHER`), внутри рисуется первая буква названия.
  - Если точек несколько: рисуется счётчик точек в кластере.
  - Избранные точки помечаются золотой звездой `★`.
  - Выбранная точка получает контрастное внешнее кольцо подсветки.

### 2.2. Обработка касаний (Hit Testing) в `PlaceTapLayer`
- Метод `onTap(tapLatLong, layerXY, tapXY)` использует метод проекции Mapsforge:
  ```kotlin
  val projected = mapView.mapViewProjection.toPixels(LatLong(cluster.center.latitude, cluster.center.longitude), true)
  ```
- Проверяется евклидово расстояние в экранных пикселях: $dx^2 + dy^2 \le (48 \cdot \text{density})^2$.
- При попадании в кластер из нескольких точек повторные нажатия циклически переключают выделение:
  `(selectedIndex + 1).mod(hitCluster.points.size)`.
- Вызов `onPlaceSelected(point.placeId)` передаёт стабильный ID места в `PlacesScreen`.

---

## 3. Проверка интерактивной карточки места

В `PlacesScreen.kt` карточка выбранного места (`selectedMapPlace`) предоставляет пользователю 5 действий:
1. **«Подробнее» / «Карточка»:** открывает `PlaceDetailDialog` со всеми деталями, описанием и полноразмерными фотографиями.
2. **«В центр»:** выполняет центрирование камеры на координатах места с зумом 16:
   `centerMapAt(PlaceCoordinates(lat, lon), 16)`.
3. **«Изменить»:** открывает полноценный редактор места (`editingPlace = place; showEditor = true`).
4. **«★ В избранное»:** вызывает `repository.setFavorite(place.id, !place.isFavorite)` с мгновенным обновлением.
5. **«История»:** отображает историю выходов и посещений данного места из `PlaceVisitStore`.
6. **«✕» (Закрыть):** сбрасывает `selectedPlace = null`.

---

## 4. Проверка масштаба, компаса и GPS

### 4.1. Масштабная линейка (`MapScaleBar`)
- Формула разрешения земной поверхности (Web Mercator WGS84):
  $$\text{metersPerPixel} = \frac{40\,075\,016.686 \times \cos(\text{latitude})}{256 \times 2^{\text{zoom}}}$$
- Динамически выбирается шаг из дискретного ряда (20 м, 50 м, 100 м, 200 м, 500 м, 1 км, 2 км, 5 км, 10 км, 20 км...).
- Линейка отображает реальное расстояние по прямой.

### 4.2. Компас (`MapCompass`)
- Показывает угол поворота камеры стрелкой, ориентированной строго на Север (`-rotationDegrees`).
- При нажатии плавно сбрасывает поворот карты в 0° (North-up).

### 4.3. GPS-позиционирование
- Запрос запускается исключительно по нажатию кнопки «Моё местоположение».
- Вызывается `GpsLocationProvider.requestSingleFix()`.
- Исключены утечки: по завершении или таймауту 30 секунд слушатель гарантированно удаляется через `LocationManager.removeUpdates()`.
- Кэшированные старые координаты ОС отсекаются по монотонному времени `elapsedRealtimeNanos`.
- Координаты пользователя не сохраняются публично и не передаются в сеть.

# DIKORA 7.1.1 — Отчёт о верификации интеграции картографического рендерера (STAGE 36.1)

## 1. Общие сведения
- **Этап:** DIKORA 7.1 — STAGE 36.1: MAP RENDERER INTEGRATION VERIFICATION.
- **Дата:** 2026-12-05.
- **Статус:** Успешно завершён.
- **Цель этапа:** Проверка фактической интеграции Mapsforge 0.25.0 в Android-приложение DIKORA, подтверждение использования реального движка и реальных данных по исходному коду, устранение возможных разрывов интеграции, проверка жизненного цикла, маркеров, карточек мест, вьюпорта, разделение статусов валидации карт (`CANDIDATE`, `HEADER_VALID`, `RENDERER_OPENED`, `RENDER_VERIFIED`, `OPEN_FAILED`) и фиксация границ проверенного.

---

## 2. Результаты проверки по ключевым пунктам

### 2.1. Зависимости в Gradle
- **Подтверждено:** В `app/build.gradle.kts` подключены официальные артефакты Mapsforge 0.25.0 (`mapsforge-core`, `mapsforge-map`, `mapsforge-map-reader`, `mapsforge-themes`, `mapsforge-map-android`) и `com.caverock:androidsvg:1.4`.
- **Лишние компоненты:** Десктопные компоненты (`mapsforge-map-awt`) отсутствуют.
- **Сравнение 0.25.0 vs 0.26.1:** 0.25.0 признана оптимальной стабильной версией, совместимой с Java 17, AGP 8.7.3 и minSdk 26. Обновление не проводилось во избежание рисков нарушения сигнатур без компиляции.

### 2.2. Реальный рендерер и открытие файлов
- **Подтверждено:**
  - Создаётся реальный `org.mapsforge.map.android.view.MapView`.
  - Открывается реальный `.map` через `MapFile(file)`.
  - Инициализируется графическая фабрика `AndroidGraphicFactory.createInstance()`.
  - Подключается `AndroidUtil.createTileCache` и `AndroidUtil.createTileRendererLayer`.
  - `AndroidView` обёрнут в `androidx.compose.runtime.key(entry.id)` для исключения утечек и смешивания слоёв при смене карт.
  - При отсутствии карты отображается честное пустое состояние без фиктивных тайлов.

### 2.3. Жизненный цикл и ресурсы
- В `DisposableEffect(mapView, lifecycleOwner, entry.id)` гарантированно вызываются `mapView.destroyAll()`, закрытие `openedMap.close()`, отписка слушателей жизненного цикла (`LifecycleEventObserver`) и наблюдателя позиции камеры.

### 2.4. Маркеры и карточка места
- `PlaceOverlayProvider.clusterPoints()` интегрирован непосредственно в слой меток карты `syncPlaceMarkers`.
- Маркеры отображают категории, избранное (★) и счётчик кластера.
- `PlaceTapLayer` вычисляет расстояние в экранных пикселях через `mapViewProjection.toPixels()` и при повторных нажатиях циклически перебирает точки внутри кластера.
- Нажатие открывает интерактивную карточку с 5 действиями («Карточка», «В центр», «Изменить», «★ В избранное», «История»).

### 2.5. Разделение статусов валидации карты
В `OfflineMapState` реализовано строгое разделение:
1. `CANDIDATE` — файл импортирован через SAF, проверен размер и SHA-256;
2. `VERIFYING` — идёт проверка;
3. `HEADER_VALID` — проверена сигнатура `mapsforge binary OSM`;
4. `RENDERER_OPENED` — заголовок и покрытие прочитаны Mapsforge;
5. `RENDER_VERIFIED` — тестовый блок геометрии успешно прочитан через `mapFile.readMapData(testTile)` (рендеринг подтверждён);
6. `OPEN_FAILED` — ошибка открытия или повреждение данных.

---

## 3. Таблица контрольных сумм SHA-256

### Исходные файлы до модификации (snapshot-001):
| Файл | SHA-256 до изменений |
| :--- | :--- |
| `OfflineMapCatalog.kt` | `856a839ceaab18445750982a2f08a4d9f3285ef6e13d7a1c930356a1521ddc2f` |
| `MapsforgeMapProvider.kt` | `f7591bf5e830023dfa25d918f8edeb9ee0392b6d22f6c1dcdebfc6c563d020a2` |
| `PlacesScreen.kt` | `2c9ea213646b2a078a4502a0f17d00847a1cff306e9c01d0cc2d9344d8ec9263` |
| `OfflineMapCatalogTest.kt` | `8fbbee2b20687761345526bbffd3cc2d0b759488cffa40b8da79f995b6acde85` |
| `MapOfflineModuleTest.kt` | `ce99bf6c26149e89b66d14cc6cd8579a0090b77083cba6002c1fe2215516d0ac` |

### Файлы после модификации (stage-36-1-final):
| Файл | SHA-256 после изменений |
| :--- | :--- |
| `OfflineMapCatalog.kt` | `cfb47018b871d9ed9214de102ee99fb9bac3756ac40b8d48ba0ec89ffc20c5e1` |
| `MapsforgeMapProvider.kt` | `bb9bb1f55780994c3fa57c4357f7b11b6aebe811ef1d1f9eb5978b3236b00f72` |
| `PlacesScreen.kt` | `762ff148aac49523bd89722661bfb2ef01cd4b49a0729a1004644d72c701d529` |
| `OfflineMapCatalogTest.kt` | `6ebc8e52c9b1af9362fa8faed3c97ffaf86af59a34f2c879be64e198fd4b2510` |
| `MapOfflineModuleTest.kt` | `423da7d82d4e9df3d2da776331e22ef632c30d3da52a65628578ee0c6abb083e` |

---

## 4. Границы проверенного и подтверждённого
- **Подтверждено по исходному коду и статической проверке:** корректность вызовов Mapsforge API, привязка `MapView` к Compose, изоляция жизненного цикла, кластеризация меток, обработка касаний, сохранение stable ID, математика масштабной линейки, компас со сбросом, одноразовый GPS без трекинга, глубокая валидация блоков тайлов.
- **Не проверено компиляцией и сборкой:** в соответствии с ограничениями среды сборка APK/AAB и вызов Gradle запрещены.
- **Требует реального устройства:** визуальный рендеринг аппаратным графическим ускорителем и физический приём сигналов GPS со спутников.

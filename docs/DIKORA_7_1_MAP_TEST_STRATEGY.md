# DIKORA 7.1 — Стратегия тестирования картографического модуля (MAP TEST STRATEGY)

## 1. Обзор стратегии

В соответствии с правилами проекта DIKORA, тесты подготавливаются в исходных кодах (`src/test`), но **не запускаются** через Gradle/JUnit во время выполнения этапа разработки в песочнице без прямого указания.
Все тестовые сценарии спроектированы для быстрой компиляции и выполнения на стандартной JVM без эмулятора Android.

---

## 2. Набор тестов OfflineMapCatalogTest

Файл: `app/src/test/java/ru/dikora/app/data/map/OfflineMapCatalogTest.kt`

| Тест | Проверяемое поведение |
| :--- | :--- |
| `isMapsforgeHeader_detectsValidSignature` | Проверяет распознавание сигнатуры `mapsforge binary OSM` (20 байт ASCII). |
| `isMapsforgeHeader_rejectsUnsupportedFormatOrNonMap` | Отклоняет текстовые файлы, GeoJSON, пустые файлы и неподдерживаемые форматы. |
| `isMapsforgeHeader_rejectsCorruptedHeader` | Отклоняет обрезанные заголовки длиной менее 20 байт. |
| `catalogSnapshot_emptyWhenNoEntries` | Проверяет корректность пустого состояния каталога. |
| `catalogSnapshot_resolvesActiveMapCorrectly` | Проверяет резолвинг активной карты по `activeMapId`. |
| `catalogSnapshot_activeMapNullWhenIdMismatchOrUnopened` | Гарантирует, что непроверенная карта (`CANDIDATE`) не станет активной. |
| `coverage_contains_checksCoordinatesAccurately` | Проверяет попадание географических координат в BoundingBox карты. |
| `removingMap_preservesUserDataAndPlacesContract` | Проверяет контракт: удаление файла карты не затрагивает файл мест и пользовательских данных. |

---

## 3. Набор тестов MapOfflineModuleTest

Файл: `app/src/test/java/ru/dikora/app/ui/map/MapOfflineModuleTest.kt`

| Тест | Проверяемое поведение |
| :--- | :--- |
| `placeOverlayProvider_preservesStableIdsAndTitles` | Проверяет сохранение неизменных stable ID и названий мест при формировании слоя меток. |
| `placeOverlayProvider_filtersOutMissingCoordinates` | Отфильтровывает места с отсутствующими координатами (`null`). |
| `placeOverlayProvider_filtersOutInvalidCoordinates` | Отфильтровывает точки с `NaN`, `Infinity` и координатами вне допустимого диапазона ($-90..90$, $-180..180$). |
| `placeOverlayProvider_clustersNearbyPointsCorrectly` | Проверяет объединение близких точек в кластер с сохранением идентификаторов. |
| `placeOverlayProvider_supportsAllPlaceCategories` | Проверяет наличие валидного цвета и символа для всех категорий (`FISHING`, `HUNTING`, `UNIVERSAL`, `CAMP`, `PARKING`, `OTHER`). |
| `placeOverlayProvider_distanceCalculation_haversine` | Проверяет формулу гаверсинусов для точного офлайн-расчёта расстояний и форматирование строк. |
| `gpsFixPolicy_verifiesAccuracyContract` | Проверяет политику точности GPS (допустимо $\le 100$ м, отклонение $> 100$ м или нечисловых значений). |
| `privacy_placesAndGpsInvariants` | Проверяет инвариант приватности мест (`isPrivate = true`) и модель изолированной GPS-позиции. |
| `mapViewport_initializationAndBounds` | Проверяет корректность инициализации модели вьюпорта (центр, зум, поворот). |
| `mapBasemapAvailability_statesContract` | Проверяет контракт состояний доступности гео-основы карты (`Available`, `Unavailable`). |

# DIKORA 7.2.1 — Navigation & Transitions Audit (Stage 37.1)

## 1. Введение
В рамках контрольного аудита Stage 37.1 проведена сквозная верификация всех навигационных цепочек приложения по исходному коду `DikoraApp.kt`, `Screens.kt`, `KnowledgeScreen.kt`, `AiAssistantScreen.kt`, `OfflineCenterScreen.kt` и `PersonalControlCenterScreen.kt`.

---

## 2. Сводная таблица пунктов Единого каталога возможностей (`FeatureCatalogScreen`)

| № | Название пункта | Группа каталога | Коллбэк / Маршрут | Экран назначения | Возможность возврата | Статус проверки |
|---|---|---|---|---|---|---|
| 1 | **Дневник выездов** | 1. Мои выезды и активность | `onOpenJournal` (`onSelectTab(AppTab.DIARY)`) | `JournalScreen` (вкладка Дневник) | Да (нижняя панель / системный Back) | `VERIFIED_IN_SOURCE` |
| 2 | **Полевой режим** | 1. Мои выезды и активность | `onOpenFieldMode` (`showFieldMode = true`) | `FieldModeScreen` | Да (`BackHandler` / кнопка закрытия) | `VERIFIED_IN_SOURCE` |
| 3 | **История и статистика** | 1. Мои выезды и активность | `onOpenJournal` (`onSelectTab(AppTab.DIARY)`) | `JournalScreen` | Да (нижняя панель) | `VERIFIED_IN_SOURCE` |
| 4 | **Карта и личные места** | 2. Места и навигация | `onOpenPlaces` (`onSelectTab(AppTab.PLACES)`) | `PlacesScreen` (вкладка Места) | Да (нижняя панель) | `VERIFIED_IN_SOURCE` |
| 5 | **Офлайн-карты** | 2. Места и навигация | `onOpenOfflineCenter` (`showOfflineCenter = true`) | `OfflineCenterScreen` | Да (кнопка «Назад» в заголовке / Back) | `VERIFIED_IN_SOURCE` |
| 6 | **Каталог снаряжения** | 3. Снаряжение и подготовка | `onOpenGear` (`showGear = true`) | `GearScreen` | Да (`DikoraModuleHeader` / Back) | `VERIFIED_IN_SOURCE` |
| 7 | **Планировщик поездок** | 3. Снаряжение и подготовка | `onOpenPlanner` (`showPlanner = true`) | `PlannerScreen` | Да (`DikoraModuleHeader` / Back) | `VERIFIED_IN_SOURCE` |
| 8 | **Справочник и определители** | 4. Знания и помощник | `onOpenKnowledge` (`showKnowledge = true`) | `KnowledgeScreen` | Да (`DikoraModuleHeader` / Back) | `VERIFIED_IN_SOURCE` |
| 9 | **Локальный помощник** | 4. Знания и помощник | `onOpenAi` (`launchAiFromCurrentScreen()`) | `AiAssistantScreen` | Да (кнопка в заголовке / Back) | `VERIFIED_IN_SOURCE` |
| 10 | **Погода и наблюдения** | 5. Погода и безопасность | `onOpenWeather` (`showWeather = true`) | `WeatherScreen` | Да (`DikoraModuleHeader` / Back) | `VERIFIED_IN_SOURCE` |
| 11 | **План безопасности** | 5. Погода и безопасность | `onOpenSafety` (`showSafety = true`) | `SafetyScreen` | Да (`DikoraModuleHeader` / Back) | `VERIFIED_IN_SOURCE` |
| 12 | **Сообщество и публикации** | 6. Сообщество | `onOpenCommunity` (`showCommunity = true`) | `CommunityScreen` | Да (`DikoraModuleHeader` / Back) | `VERIFIED_IN_SOURCE` |
| 13 | **Офлайн-центр** | 7. Управление приложением | `onOpenOfflineCenter` (`showOfflineCenter = true`) | `OfflineCenterScreen` | Да (кнопка «Назад» в заголовке) | `VERIFIED_IN_SOURCE` |
| 14 | **Резервное копирование** | 7. Управление приложением | `onOpenBackupCenter` (`onSelectTab(AppTab.PROFILE)`) | `ProfileScreen` (раздел «Данные») | Да (нижняя панель) | `PARTIAL` *(UI-заглушка; дата-слой готов)* |
| 15 | **Центр управления** | 7. Управление приложением | `onOpenControlCenter` (`showControlCenter = true`) | `PersonalControlCenterScreen` | Да (кнопка «← Профиль» / Back) | `VERIFIED_IN_SOURCE` |
| 16 | **Профиль и приватность** | 7. Управление приложением | `onOpenProfile` (`onSelectTab(AppTab.PROFILE)`) | `ProfileScreen` | Да (нижняя панель) | `VERIFIED_IN_SOURCE` |

---

## 3. Анализ навигационных сценариев и Back-стека

### 3.1. Переходы между вложенными экранами
- При переходе из `FeatureCatalogScreen` в специализированные экраны (`GearScreen`, `PlannerScreen`, `KnowledgeScreen`, `SafetyScreen`, `WeatherScreen`, `CommunityScreen`) состояние каталога сбрасывается (`showFeatureCatalog = false`), открывается целевой полноэкранный модуль.
- При нажатии системного Back или стрелки «Назад» в заголовке модуля управление возвращается на активную главную вкладку (`HomeScreen` / `ProfileScreen`).
- При открытии `GlobalSearchScreen` из каталога используется флаг `globalSearchReturnToCatalog = true`, благодаря которому при закрытии поиска пользователь возвращается строго обратно в каталог.

### 3.2. Системный Back и жест возврата
- Все 12 состояний навигации централизованно зарегистрированы в блоке `BackHandler(enabled = ...)` в `DikoraApp.kt`.
- Иерархия обработки возврата исключает тупиковые циклы:
  1. `showOfflineCenter` -> закрытие Офлайн-центра.
  2. `returnToOfflineCenter` -> возврат в Офлайн-центр.
  3. `showControlCenter` -> закрытие Центра управления.
  4. `showFieldMode` -> выход из Полевого режима.
  5. `showAi` -> закрытие помощника.
  6. `returnToPlannerAfterGear` / `returnToPlannerAfterWeather` -> возврат в Планировщик.
  7. `showFeatureCatalog` -> возврат на Главную.

---

## 4. Выводы по навигации
- **Пустые или битые переходы:** Отсутствуют. Все 16 пунктов каталога привязаны к реальным экранам.
- **Тупиковые состояния:** Отсутствуют. Все экраны снабжены физическими кнопками возврата и поддерживают системный Back-жест.
- **Статус пункта «Резервное копирование»:** Честно классифицирован как `PARTIAL`, так как на уровне UI экран `ProfileScreen` пока информирует пользователя о статусе облачного бэкапа (`FutureFeatureCard`), несмотря на наличие архитектурного менеджера экспорта `BackupArchiveManager` в коде.

# DIKORA 7.3 — Navigation & State Preservation (Stage 38)

## 1. Карта экранных состояний и переходов

```
                          ┌───────────────────────────┐
                          │   BOTTOM NAVIGATION BAR   │
                          │ [HOME] [DIARY] [MAP] [PRO]│
                          └─────────────┬─────────────┘
                                        │
           ┌────────────────────────────┼────────────────────────────┐
           ▼                            ▼                            ▼
     [HOME SCREEN]              [JOURNAL SCREEN]              [PLACES SCREEN]
           │                            │                            │
           ├─► OutingDetail             ├─► OutingDetail             ├─► PlaceDetail
           ├─► PlanDetail               ├─► FieldMode                └─► MapOverview
           ├─► PlaceDetail              └─► Weather
           │
           ├─► [DIKORA AI] (Локальный помощник)
           ├─► [GLOBAL SEARCH] (Глубокий поиск данных)
           └─► [FEATURE CATALOG] (Каталог возможностей)
                     │
    ┌────────────────┴────────────────┬──────────────────────────────┐
    ▼                                 ▼                              ▼
[GEAR SCREEN]                 [PLANNER SCREEN]              [KNOWLEDGE SCREEN]
[SAFETY SCREEN]               [WEATHER SCREEN]              [COMMUNITY SCREEN]
[OFFLINE CENTER]              [CONTROL CENTER]              [PROFILE/BACKUP]
```

---

## 2. Иерархия BackHandler и защита от тупиков

Централизованный блок `BackHandler` в `DikoraApp.kt` обрабатывает системные жесты возврата в строгом порядке приоритета:

1. `showOfflineCenter` -> закрытие Офлайн-центра, возврат на вызывающий экран.
2. `showControlCenter` -> закрытие Центра управления, возврат в Профиль.
3. `showFieldMode` -> безопасное завершение или свёртывание Полевого режима.
4. `showAi` -> закрытие помощника, возврат в активный контекст.
5. Специализированные дочерние экраны (`showGear`, `showPlanner`, `showKnowledge`, `showSafety`, `showWeather`, `showCommunity`):
   - Если открыты из Планировщика (`returnToPlannerAfterGear` и т.д.) -> возврат в Планировщик.
   - Если открыты из Каталога возможностей -> возврат в Каталог или на Главную.
6. `showFeatureCatalog` -> возврат на Главную панель управления (`HomeScreen`).
7. Базовые вкладки (`HOME`, `DIARY`, `PLACES`, `PROFILE`) -> стандартный выход из приложения Android.

---

## 3. Скрытие глобального FAB на полноэкранных подэкранах
Чтобы плавающая кнопка вызова AI не конфликтовала с кнопками списков и форм, в `DikoraApp.kt` реализовано динамическое скрытие:
```kotlin
val hideFab = showAi || showFieldMode || showGlobalSearch || showControlCenter || showOfflineCenter ||
    showKnowledge || showGear || showPlanner || showSafety || showWeather || showCommunity || showFeatureCatalog
if (!hideFab) {
    FloatingActionButton(...)
}
```
FAB отображается только на базовых вкладках приложения, где он не перекрывает рабочий контент.

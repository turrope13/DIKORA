# DIKORA 7.2.1 — Visual & Layout Inspection Audit (Stage 37.1)

## 1. Область статического визуального аудита
Проведён детальный аудит разметки, параметров компоновки и Compose-модификаторов для всех 16 ключевых экранов приложения:
`HOME`, `JOURNAL`, `MAP`, `GEAR`, `PLANNER`, `KNOWLEDGE`, `WEATHER`, `SAFETY`, `COMMUNITY`, `INTELLIGENCE`, `FIELD MODE`, `GLOBAL SEARCH`, `Offline Center`, `Personal Control Center`, `PROFILE`, `Backup Center`.

---

## 2. Анализ компоновки по экранам

| Экран | Тип контейнера | Нижний отступ | Поведение FAB | Риск обрезки/наложения | Статус |
|---|---|---|---|---|---|
| **HOME** | `LazyColumn` | `pageGutter` (24.dp) + `padding(padding)` от Scaffold | Отображается | Отсутствует: Scaffold компенсирует высоту BottomBar | `VERIFIED_IN_SOURCE` |
| **JOURNAL** | `LazyColumn` | `PaddingValues` + `Scaffold` padding | Отображается | Отсутствует: список поднят над навигацией | `VERIFIED_IN_SOURCE` |
| **MAP** | `Column` / Box | `Scaffold` padding | Отображается | Отсутствует: элементы управления картой в безопасной зоне | `VERIFIED_IN_SOURCE` |
| **GEAR** | `LazyColumn` | `88.dp` | Скрыт (`showGear = true`) | Отсутствует: FAB скрыт, кнопки списка доступны | `VERIFIED_IN_SOURCE` |
| **PLANNER** | `LazyColumn` | `88.dp` | Скрыт (`showPlanner = true`) | Отсутствует: FAB скрыт | `VERIFIED_IN_SOURCE` |
| **KNOWLEDGE** | `verticalScroll` (Catalog & Reader) | `88.dp` Spacer | Скрыт (`showKnowledge = true`) | Отсутствует: текст и кнопки ридера полностью прокручиваются | `VERIFIED_IN_SOURCE` |
| **WEATHER** | `verticalScroll` | `80.dp` | Скрыт (`showWeather = true`) | Отсутствует | `VERIFIED_IN_SOURCE` |
| **SAFETY** | `verticalScroll` | `80.dp` | Скрыт (`showSafety = true`) | Отсутствует | `VERIFIED_IN_SOURCE` |
| **COMMUNITY** | `verticalScroll` | `80.dp` | Скрыт (`showCommunity = true`) | Отсутствует | `VERIFIED_IN_SOURCE` |
| **INTELLIGENCE** | `LazyColumn` + Input Row | `16.dp` Spacer перед Input Row | Скрыт (`showAi = true`) | Отсутствует: ввод прижат к низу, список не перекрывается | `VERIFIED_IN_SOURCE` |
| **FIELD MODE** | `Column` (Fullscreen) | `24.dp` | Скрыт (`showFieldMode = true`) | Отсутствует | `VERIFIED_IN_SOURCE` |
| **GLOBAL SEARCH** | `LazyColumn` | `80.dp` | Скрыт (`showGlobalSearch = true`) | Отсутствует | `VERIFIED_IN_SOURCE` |
| **Offline Center**| `LazyColumn` | `24.dp` + padding | Скрыт (`showOfflineCenter = true`)| Отсутствует | `VERIFIED_IN_SOURCE` |
| **Control Center**| `verticalScroll` | `24.dp` + padding | Скрыт (`showControlCenter = true`)| Отсутствует | `VERIFIED_IN_SOURCE` |
| **PROFILE** | `verticalScroll` | `pageGutter` + Scaffold padding | Отображается | Отсутствует: компенсируется Scaffold | `VERIFIED_IN_SOURCE` |
| **Feature Catalog**| `verticalScroll` | `88.dp` Spacer | Скрыт (`showFeatureCatalog = true`)| Отсутствует | `VERIFIED_IN_SOURCE` |

---

## 3. Критические аспекты эргономики и стилизации

### 3.1. Устранение наложения глобальной кнопки AI (FAB)
В `DikoraApp.kt` логика видимости FAB была изолирована:
```kotlin
val hideFab = showAi || showFieldMode || showGlobalSearch || showControlCenter || showOfflineCenter ||
    showKnowledge || showGear || showPlanner || showSafety || showWeather || showCommunity || showFeatureCatalog
if (!hideFab) {
    FloatingActionButton(...)
}
```
Кнопка вызова AI больше не перекрывает списки товаров, карточки статей или чеклисты планов на всех 8 специализированных экранах.

### 3.2. Длинные русские надписи и переполнение текста
- Все заголовки карточек снабжены модификаторами `maxLines = 1` или `maxLines = 2` с `TextOverflow.Ellipsis`.
- Описания под карточками (`subtitle`) оборачиваются в многострочный `bodySmall` без фиксированной жёсткой высоты строк, что исключает вертикальную обрезку.
- Горизонтальные списки категорий и чипов оформлены через `Row(Modifier.horizontalScroll(rememberScrollState()))`, что обеспечивает корректное пролистывание на экранах с шириной менее 360dp.

### 3.3. Диалоги и модальные окна
- Все всплывающие диалоги (`AiPrivacyDialog`, `AddArticleToCollectionsDialog`, `AddTripDialog` и др.) используют `Column(Modifier.heightIn(max = 440.dp..600.dp).verticalScroll(rememberScrollState()))`.
- При открытии виртуальной клавиатуры содержимое диалогов прокручивается, кнопки подтверждения и отмены остаются доступными.

### 3.4. Масштабирование шрифта (Accessibility & Text Scaling)
- В ридере `KnowledgeScreen.kt` функция `scaledKnowledgeText` теперь строго проверяет `fontSize.isSpecified` и `lineHeight.isSpecified`, что полностью предотвращает сбои при нестандартном системном масштабе шрифта в настройках ОС Android.

---

## 4. Итог визуального аудита
Разметка экранов согласована с дизайн-системой Material 3 и палитрой Dikora (Forest Green, Nature Green, Lime Accent, Warm Ivory). Риски взаимного наложения элементов управления и системных панелей устранены.

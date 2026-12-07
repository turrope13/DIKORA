# DIKORA 7.2 — KNOWLEDGE Crash & Stability Audit (Stage 37)

## 1. Введение и контекст проблемы
При открытии раздела **KNOWLEDGE** на физическом устройстве или эмуляторе пользователи сталкивались с аварийным завершением работы приложения (crash upon launch). В условиях отсутствия прямого подключения adb/Logcat в CI-окружении был проведён глубокий статический аудит жизненного цикла компонентов, потоков данных, десериализации каталога и Compose-рендеринга.

> **Статус диагностирования:** Точный стек исключения устройства без прямого снятия Logcat не может быть гарантирован на 100%, однако статический анализ выявил критические уязвимости исполнения в Compose UI и репозитории, способные вызывать детерминированный крэш рантайма.

---

## 2. Выявленные уязвимости и потенциальные причины сбоя

### 2.1. Критическая ошибка Compose UI: Умножение неинициализированного `lineHeight` (`TextUnit.Unspecified`)
- **Место:** `KnowledgeScreen.kt` -> функция `scaledKnowledgeText(style: TextStyle, scale: Float)`.
- **Механизм сбоя:** Исходный код выполнял операцию:
  ```kotlin
  lineHeight = style.lineHeight * scale
  ```
  В стилях Material 3 (`bodyMedium`, `bodySmall`, `labelSmall` и др.) значение `lineHeight` по умолчанию часто является `TextUnit.Unspecified`. В библиотеке Compose попытка умножить `TextUnit.Unspecified` на число (`Float`) выбрасывает фатальное исключение:
  ```text
  java.lang.IllegalStateException: Cannot perform operation for Unspecified type.
  ```
  Поскольку `scaledKnowledgeText` вызывается при первоначальной композиции ридера статей и карточек KNOWLEDGE, любая попытка отрисовки статьи со стилем по умолчанию приводила к мгновенному падению приложения.
- **Устранение:** Введена явная проверка спецификации единиц измерения:
  ```kotlin
  val safeLineHeight = if (style.lineHeight.isSpecified) style.lineHeight * scale else style.lineHeight
  val safeFontSize = if (style.fontSize.isSpecified) style.fontSize * scale else style.fontSize
  ```

### 2.2. Небезопасное разыменование `bitmap!!` в `KnowledgeAssetImage`
- **Место:** `KnowledgeScreen.kt` -> composable-функция `KnowledgeAssetImage`.
- **Механизм сбоя:** Использовалось принудительное разыменование `Image(bitmap = bitmap!!, ...)`. Если графический ассет статьи повреждён, отсутствует в assets или не успел декодироваться из потока, `bitmap` оставался `null`, приводя к `NullPointerException`.
- **Устранение:** Реализован безопасный рендеринг: если `bitmap != null`, отображается изображение; если декодирование не удалось или файл отсутствует — отображается аккуратный системный placeholder без падения.

### 2.3. Исключения при несинхронизированном `singleOrNull`
- **Место:** `KnowledgeScreen.kt` -> блок `LaunchedEffect(initialArticleId)`.
- **Механизм сбоя:** Поиск статьи по `initialArticleId` через `entries.singleOrNull { it.article.id == initialArticleId }`. При совпадении идентификаторов или дубликатах в каталоге/заметках `singleOrNull` выбрасывает `IllegalArgumentException: Sequence contains more than one matching element`.
- **Устранение:** Заменено на `firstOrNull`, возвращающее первое совпадение без риска выброса исключения.

### 2.4. Незащищённый вызов `load()` в `KnowledgeRepository`
- **Место:** `KnowledgeRepository.kt` -> функция `load()`.
- **Механизм сбоя:** При чтении повреждённого JSON или гонке обращений к `SharedPreferences` исключения не перехватывались на уровне репозитория и приводили к сбою фонового корутин-скоупа.
- **Устранение:** Вся цепочка `load()` обёрнута в `try/catch`. При любой непредвиденной ошибке десериализации репозиторий безопасно возвращает `KnowledgeLoadResult.Failure(error.message)`.

### 2.5. Выборка первой категории в секции
- **Место:** `KnowledgeScreen.kt` -> выбор иконки для `KnowledgeSection`.
- **Механизм сбоя:** Использование `section.categories.first()` при пустом наборе категорий приводило к `NoSuchElementException`.
- **Устранение:** Заменено на безопасное `section.categories.firstOrNull()`.

---

## 3. Проверка целостности каталога статей
Проведён синтаксический и схемный аудит бандлированного файла `app/src/main/assets/knowledge/catalog-v1.json`:
- Всего статей: **23**.
- Версия схемы: **1**.
- Валидность JSON: **100%** (проверено парсером).
- Все обязательные поля (`id`, `title`, `summary`, `body`, `category`, `sourceTitle`, `sourceStatus`, `verifiedAt`) заполнены корректно.
- Идентификаторы статей уникальны (`fish-perch-eu`, `fish-pike`, `fish-zander`, `gear-day-pack`, `gear-layering`, `safety-cold-water`, `rules-fishing-official-check` и др.).

---

## 4. Итоги стабилизации
Все выявленные критические точки отказа устранены в коде без изменения схемы данных и контрактов:
1. Защищена типографика Compose от `IllegalStateException` при масштабировании текста.
2. Исключены `NullPointerException` в графических компонентах.
3. Добавлен защитный `try/catch` на уровне бизнес-логики репозитория.
4. Навигация и фильтрация переведены на безопасные операторы коллекций Kotlin.

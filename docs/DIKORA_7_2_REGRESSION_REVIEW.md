# DIKORA 7.2 — Regression Review (Stage 37)

## 1. Область оценки регрессионных рисков
На 37-м этапе стабилизации изменения затронули следующие компоненты:
1. `KnowledgeScreen.kt` (Compose UI ридера, масштабирование шрифта, ассеты изображений).
2. `KnowledgeRepository.kt` (обработка ошибок `load()`).
3. `AiContext.kt` (потоки чтения публичных и личных данных).
4. `AiLocalEngine.kt` (маршрутизация намерений, логика отказов).
5. `AiAssistantScreen.kt` (UI статуса приватности, карточки сообщений, диалог настроек).
6. `DikoraApp.kt` (логика видимости плавающей кнопки AI).

---

## 2. Анализ обратной совместимости по модулям

### 2.1. Модуль KNOWLEDGE
- **Схема хранения заметок и избранного:** Изменения не затронули `KnowledgePersonalStorage` и формат JSON в `SharedPreferences`. Существующие пользовательские заметки, избранные статьи и истории поиска сохраняются полностью.
- **Схема каталога:** Каталог `catalog-v1.json` не модифицировался. Все 23 статьи сохраняют свои ID, категории и ссылки.
- **UI и ридер:** Введённые проверки `style.lineHeight.isSpecified` и безопасный `KnowledgeAssetImage` устраняют сбои рантайма, сохраняя при этом исходное визуальное оформление, размер шрифта и палитру.

### 2.2. Модуль DIKORA INTELLIGENCE
- **Схема диалогов и сообщений:** Структуры данных `AiConversation`, `AiMessage`, `AiPreferences` не модифицировались. Сериализация и десериализация диалогов в `SharedPreferencesAiStorage` остаётся 100% совместимой.
- **Контракт `AiContextGateway`:** Метод `read` сохранил свою сигнатуру, добавлено внутреннее разделение публичных справочников и персональных модулей.
- **Детерминизм ответов:** Добавленная ветка `isFishingPrep` активируется строго на комбинации ключевых слов рыбалки и сборов («рыбалка» + «взять/собрать/снаряжение»), не ломая существующие алгоритмы поиска по другим разделам (`JOURNAL`, `MAP`, `SAFETY`, `WEATHER`).

### 2.3. Навигация и экранная оболочка (`DikoraApp`)
- Скрытие FAB на экранах `showKnowledge`, `showGear`, `showPlanner`, `showSafety`, `showWeather`, `showCommunity` предотвращает перекрытие кнопок списков и форм, но не ограничивает доступ к AI: пользователь может открыть ассистента с главных вкладок приложения или вернуться назад по кнопке «Назад».

---

## 3. Модульное и регрессионное покрытие тестами
- Добавлен специализированный модульный тест `app/src/test/java/ru/dikora/app/data/ai/AiLocalEngineTest.kt`:
  - `fishingPreparationReturnsKnowledgeAndGearRecommendationsWhenEnabled`: верифицирует объединение личного снаряжения GEAR и рекомендаций KNOWLEDGE при наличии разрешений.
  - `fishingPreparationExplainsPrivacyWhenPersonalDataIsDisabled`: верифицирует корректный отказ в доступе к личным снастям при сохранении рекомендаций из KNOWLEDGE и наличии ссылки на приватность.
  - `moduleRefusalExplainsDisabledPermissionAndPointsToSettings`: верифицирует детерминированное разъяснение причины отказа при запросах к отключённым модулям.
- Сохранены все существующие тесты:
  - `KnowledgeRepositoryTest`
  - `KnowledgeCollectionRepositoryTest`
  - `KnowledgeV2AuditRegressionTest`, `KnowledgeV2ModelContractTest`, `KnowledgeV2ParserTest`, `KnowledgeV2ValidatorTest`
  - `GearRepositoryTest`, `JournalRepositoryTest`, `SafetyRepositoryTest`, `PlannerRepositoryTest`

---

## 4. Заключение по регрессионной устойчивости
Все внесённые изменения являются точечными, обратно-совместимыми и не содержат деструктивных операций над данными пользователя или базами данных Room / SharedPreferences. Риск регрессии оценивается как **минимальный**.

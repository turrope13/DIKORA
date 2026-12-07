# DIKORA 7.2.1 — KNOWLEDGE & INTELLIGENCE Deep Audit (Stage 37.1)

## 1. Контрольный аудит исправлений в модуле KNOWLEDGE

| Исправление Stage 37 | Место в коде | Механизм проверки | Статус |
|---|---|---|---|
| Защита `TextUnit.isSpecified` | `KnowledgeScreen.kt` (`scaledKnowledgeText`) | `lineHeight` и `fontSize` проверяются на `isSpecified` перед умножением. Исключён `IllegalStateException`. | `VERIFIED_IN_SOURCE` |
| Безопасный `KnowledgeAssetImage` | `KnowledgeScreen.kt` | Устранено `bitmap!!`. При `null` отображается плейсхолдер `KnowledgeNoImage`. Исключён `NullPointerException`. | `VERIFIED_IN_SOURCE` |
| Замена `singleOrNull` на `firstOrNull` | `KnowledgeScreen.kt` | В `LaunchedEffect(initialArticleId)` берётся первое совпадение без риска `IllegalArgumentException`. | `VERIFIED_IN_SOURCE` |
| Защита пустых категорий | `KnowledgeScreen.kt` | Использовано `categories.firstOrNull()`. Исключён `NoSuchElementException`. | `VERIFIED_IN_SOURCE` |
| Обработка ошибок в `load()` | `KnowledgeRepository.kt` | Цепочка чтения обёрнута в `try/catch`. Возвращает `KnowledgeLoadResult.Failure`. | `VERIFIED_IN_SOURCE` |
| Обработка ошибок в `refresh()` | `KnowledgeScreen.kt` | Исключения перехватываются и присваиваются в `loadError`. Экран переходит в `DikoraErrorState` с кнопкой «Повторить». Ошибки не скрываются! | `VERIFIED_IN_SOURCE` |
| Навигация по статьям | `KnowledgeScreen.kt` | Переход к статье, сохранение личной заметки, перелистывание «Предыдущая/Следующая» и возврат назад. | `VERIFIED_IN_SOURCE` |

> **Проверка скрытия ошибок:** Проверено, что `try/catch` не «проглатывает» ошибку пустым экраном: переменная `loadError` при наличии ошибки активирует компонент `DikoraErrorState(loadError, onRetry = ::reload)`, позволяя пользователю увидеть причину и повторить загрузку.

---

## 2. Контрольный аудит поведения DIKORA INTELLIGENCE

### 2.1. Разрешения на анализ личных данных
- **По умолчанию:** `preferences.usePersonalData = false`. Автоматическое включение категорически запрещено.
- **Главный переключатель:** В `AiPrivacyDialog` переключатель управляет `usePersonalData`. При его выключении все зависимые модули деактивируются.
- **Помодульный контроль:** Модули `JOURNAL`, `MAP`, `GEAR`, `PLANNER`, `WEATHER`, `SAFETY`, `COMMUNITY` включаются только индивидуальными чекбоксами.
- **Сохранение:** Изменения применяются только при нажатии кнопки «Сохранить локально» и сохраняются в `SharedPreferencesAiStorage`. Отмена сбрасывает временный стейт диалога.

### 2.2. Разделение публичного справочника и персональных данных
- В `AiContextGateway.read()`:
  - При `usePersonalData == false` личные базы `JOURNAL`, `GEAR`, `MAP`, `PLANNER` не читаются, но предустановленные 23 статьи KNOWLEDGE загружаются.
  - Помощник может отвечать на энциклопедические вопросы и давать рекомендации по сборам на основе справочника, не имея доступа к личной истории пользователя.

### 2.3. Обработка намерения «Что взять на рыбалку?»
В `AiLocalEngine.kt`:
1. Алгоритм `isFishingPrep` распознаёт подготовку к рыбалке.
2. Проверяется доступ к `GEAR`:
   - Если **разрешён**: извлекаются спиннинги, катушки, приманки и комплекты пользователя.
   - Если **запрещён**: возвращается чёткое объяснение:
     > *«Личное снаряжение GEAR не проверялось: Анализ личных данных отключён в настройках приватности. Чтобы помощник мог сверить твои реальные снасти и комплекты, разреши доступ в настройках приватности.»*
3. К ответу **всегда** добавляются выверенные рекомендации из KNOWLEDGE:
   - Проверка дневного рюкзака (аптечка, нож, фонарь, навигатор, вода);
   - Одежда по слоям (ветро- и влагозащита);
   - Безопасность у воды (спасательный жилет, защита от гипотермии);
   - Правила рыболовства (проверка лицензий и норм вылова).
4. В карточке ответа формируется кнопка «Перейти к настройкам приватности».

### 2.4. Регрессионное покрытие тестами
Создан модульный тестовый набор в `app/src/test/java/ru/dikora/app/data/ai/AiLocalEngineTest.kt`:
- `fishingPreparationReturnsKnowledgeAndGearRecommendationsWhenEnabled` — `VERIFIED_IN_SOURCE`.
- `fishingPreparationExplainsPrivacyWhenPersonalDataIsDisabled` — `VERIFIED_IN_SOURCE`.
- `moduleRefusalExplainsDisabledPermissionAndPointsToSettings` — `VERIFIED_IN_SOURCE`.

---

## 3. Итог аудита
Оба модуля соответствуют принципам локальности, прозрачности согласий и детерминированности. Галлюцинации и утечки личных данных исключены архитектурно.

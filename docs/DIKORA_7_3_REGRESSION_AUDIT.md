# DIKORA 7.3 — Regression & Data Safety Audit (Stage 38)

## 1. Сохранность пользовательских данных и схем БД
1. **База данных Room:**
   - Никаких изменений в `@Entity`, `@Dao` или `@Database` не производилось.
   - Версия схемы Room и миграции остались неизменными (версия 1/2 не затрагивалась).
   - Все таблицы (`outings`, `events`, `photos`, `places`, `gear_items`, `gear_kits`, `plans`) сохранили свою структуру.
2. **Файловая система и фотографии:**
   - Локальные фотографии выездов, мест и снаряжения сохраняются в приватных директориях приложения `media/photos/`.
   - Никаких операций удаления или перемещения медиафайлов не производилось.
3. **Хранилища SharedPreferences:**
   - Все ключи и префиксы настроек (`knowledge_reader_prefs`, `knowledge_personal_v1`, `ai_preferences`, `map_viewport_store`) сохранены со 100% обратной совместимостью.
4. **Стабильные идентификаторы (Stable IDs):**
   - Все 23 встроенные статьи каталога KNOWLEDGE сохранили свои ID (`fish-perch-eu`, `fish-pike`, `gear-day-pack`, `gear-layering`, `safety-cold-water`, `rules-fishing-official-check`).
   - Идентификаторы связей между модулями (`MAP ↔ JOURNAL ↔ GEAR ↔ PLANNER`) не нарушены.

---

## 2. Анализ сохранности существующих функций
- **Полевой режим (`FIELD MODE`):** Сохранён в полном объёме с доступом как с главного экрана, так и из каталога возможностей.
- **Офлайн-центр (`OFFLINE CENTER`):** Доступен из профиля и каталога возможностей.
- **Центр управления (`CONTROL CENTER`):** Доступен из профиля и каталога.
- **Глобальный поиск (`GLOBAL SEARCH`):** Доступен с главного экрана и из каталога.
- **Локальный помощник (`DIKORA AI`):** Сохранил все детерминированные правила, поиск по справочнику и настройки помодульной приватности.

---

## 3. Регрессионные тесты
- Все существующие тесты в `app/src/test/` сохранены без изменений:
  - `KnowledgeRepositoryTest`, `KnowledgeCollectionRepositoryTest`, `KnowledgeV2AuditRegressionTest`, `KnowledgeV2ModelContractTest`, `KnowledgeV2ParserTest`, `KnowledgeV2ValidatorTest`.
  - `GearRepositoryTest`, `JournalRepositoryTest`, `SafetyRepositoryTest`, `PlannerRepositoryTest`.
  - Модульный тест `AiLocalEngineTest.kt` покрывает сценарии подготовки к рыбалке и отказов при отключённой приватности.

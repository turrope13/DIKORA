# DIKORA 7.4 — STAGE 41: DATA INTEGRITY, LOCAL STORAGE & RECOVERY READINESS AUDIT

## 1. Инвентаризация фактических хранилищ всех модулей

В ходе аудита исходного кода установлено принципиальное архитектурное различие между **постоянным хранилищем в рантайме Android** и **структурой экспортного ZIP-архива**:
- **В рантайме Android**: все модули, кроме `JOURNAL` (работающего на Room / SQLite), используют **Android SharedPreferences** (`/data/data/ru.dikora.app/shared_prefs/*.xml`), внутри которых вся совокупность сущностей модуля сериализуется в **единую JSON-строку** под определённым строковым ключом.
- **В экспортном архиве (BACKUP ZIP)**: при создании бэкапа менеджер архива `BackupArchiveManager` извлекает эти JSON-строки из SharedPreferences и упаковывает их в отдельные файлы архива (`data/gear.json`, `data/planner.json`, `data/map.json` и т.д.). Ранее в отчётах ошибочно отождествлялись имена файлов внутри ZIP с файлами на диске смартфона. На диске смартфона отдельных JSON-файлов для этих модулей **не существует** — они хранятся в XML-файлах SharedPreferences.

### Сводная таблица постоянных хранилищ

| Модуль | Фактический тип хранилища | Имя базы / SharedPreferences | Расположение на устройстве | Формат сериализации | Способ чтения и записи | Стабильные ID | Проверка повреждений | Поведение при ошибке |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **JOURNAL** | **Room DB (SQLite)** | `dikora_journal.db` | `databases/dikora_journal.db` | Реляционные таблицы SQLite | DAO, Flow, транзакции `withTransaction` | UUID (`id` String) | Встроенная целостность SQLite / B-Tree | `catch { emit(emptyList()) }`, `LoadResult.Failure` |
| **MAP (Места)** | SharedPreferences | `dikora_local.xml` (ключ `saved_places`) | `shared_prefs/dikora_local.xml` | JSON Array в String | `preferences.getString()` / `commit()` | UUID (`id` String) | Валидация координат и полей в `toPlaceEntry()` | `PlaceLoadResult.Failure`, запись блокируется |
| **MAP (Связи)** | SharedPreferences | `dikora_place_visits_v1.xml` (ключ `links_v1`) | `shared_prefs/dikora_place_visits_v1.xml` | JSON Array в String | `preferences.getString()` / `commit()` | UUID выезда и места | Проверка версий `pendingUpdatedAt` | `PlaceVisitLoadResult.Failure`, не сбрасывает базу |
| **MAP (Карты)** | Каталог файлов + SP | `dikora_offline_maps.xml` + папка `files/maps/` | `shared_prefs/` + `files/maps/` | Mapsforge binary v3–v5 + JSON индекс | Mapsforge reader + IO поток | SHA-256 / ID записи | Проверка заголовка Mapsforge при импорте | `OfflineMapVerificationResult.Failed` |
| **GEAR** | SharedPreferences | `dikora_gear.xml` (ключ `snapshot_v1`) | `shared_prefs/dikora_gear.xml` | JSON Object (`items`, `kits`) | `preferences.getString()` / `commit()` | UUID (`id` String) | `validateSnapshot()` (уникальность ID, enum, bounds) | `GearLoadResult.Failure`, `GearUpdateResult.Rejected` |
| **PLANNER** | SharedPreferences | `dikora_planner.xml` (ключ `plans_v1`) | `shared_prefs/dikora_planner.xml` | JSON Array в String | `preferences.getString()` / `commit()` | UUID (`id` String) | `validatePlan()` (даты, чек-листы, ID) | `PlannerLoadResult.Failure`, отказ от перезаписи |
| **KNOWLEDGE (Личное)** | SharedPreferences | `dikora_knowledge_personal.xml` (ключ `records_v1`) | `shared_prefs/dikora_knowledge_personal.xml` | JSON Array в String | `preferences.getString()` / `commit()` | `articleId` (String) | Валидация длины заметок и флагов | `Result.failure`, сохранение предыдущего состояния |
| **KNOWLEDGE (Подборки)** | SharedPreferences | `dikora_knowledge_collections.xml` (ключ `collections_v1`) | `shared_prefs/dikora_knowledge_collections.xml` | JSON Array в String | `preferences.getString()` / `commit()` | UUID подборки | Проверка лимитов (80 симв. имя, 500 описание) | `CollectionLoadResult.Failure` |
| **WEATHER** | SharedPreferences | `dikora_weather.xml` (ключ `store_v1`) | `shared_prefs/dikora_weather.xml` | JSON Object (места, наблюдения, кэш) | `preferences.getString()` / `commit()` | UUID наблюдения/места | Проверка диапазонов температуры, давления, ветра | `WeatherLoadResult.Failure`, отказ от замены пустым |
| **SAFETY** | SharedPreferences | `dikora_safety.xml` (ключ `payload_v1`) | `shared_prefs/dikora_safety.xml` | JSON Object (планы, контакты, чеклисты) | `preferences.getString()` / `commit()` | UUID плана/контакта | Валидация дат `returnAt`, телефонов и названий | `SafetyLoadResult.Failure`, `SafetyWriteResult.Failure` |
| **COMMUNITY** | SharedPreferences | `dikora_community.xml` (ключ `store_v1`) | `shared_prefs/dikora_community.xml` | JSON Object (черновики, профиль) | `preferences.getString()` / `commit()` | UUID черновика | `validate()` (проверка ссылок, типов, дат) | `CommunityLoadResult.Failure`, отказ от сброса |
| **INTELLIGENCE** | SharedPreferences | `dikora_ai.xml` (ключ `history_v1`) | `shared_prefs/dikora_ai.xml` | JSON Array в String | `preferences.getString()` / `commit()` | UUID диалога/сообщения | Лимиты: макс. 30 диалогов, 60 сообщений | `AiLoadResult.Failure`, отказ от очистки |

---

## 2. JOURNAL и Room

Детальный анализ реализации `JournalDatabase.kt`, `JournalDao.kt`, `JournalRepository.kt`:
- **Сущности и внешние ключи (Foreign Keys)**:
  - `OutingEntity` (таблица `journal_outings`, первичный ключ `id`).
  - `JournalEventEntity` (таблица `journal_events`, FK `outingId -> journal_outings.id` с каскадным удалением `ON DELETE CASCADE`).
  - `JournalPhotoEntity` (таблица `journal_photos`, FK `outingId -> journal_outings.id` ON DELETE CASCADE и FK `eventId -> journal_events.id` ON DELETE CASCADE).
  - Индексы: `startedAt`, `openSlot` (уникальный), `outingId`, `occurredAt`, `eventId`.
- **Версия Room и миграции**:
  - Текущая версия: **1** (`version = 1`, `exportSchema = true`).
  - Массив миграций: `MIGRATIONS = emptyArray<Migration>()`.
  - **Отсутствие destructive fallback**: вызов `fallbackToDestructiveMigration()` **НЕ НАСТРОЕН**. Это защищает данные: при несовпадении версий Room выбросит исключение, но **не удалит** таблицу пользователей.
  - **Экспорт схемы**: в Gradle настроен путь `room.schemaLocation`, однако компилятор KSP в текущей среде ещё не запускался, поэтому директория `app/schemas` физически отсутствует (baseline JSON схемы v1 пока не сгенерирован компилятором).
- **Транзакционность**:
  - Все составные операции (`startOuting`, `pauseOuting`, `resumeOuting`, `completeOuting`, `deleteEvent`, `deleteOuting`) обёрнуты в блок `database.withTransaction { ... }`.
  - Связь с `PlaceVisitStore` координируется через двухфазный протокол: `prepareChange()` -> коммит в Room -> `finishChange()`, а при падении транзакции вызывается `rollbackChange()`.
- **Восстановление активного выезда после перезапуска**:
  - Уникальный индекс на поле `openSlot` гарантирует, что только одна запись может иметь статус `ACTIVE` или `PAUSED`.
  - При холодном старте `dao.observeOpenOuting()` выполняет `SELECT ... WHERE status IN ('ACTIVE', 'PAUSED') LIMIT 1`, полностью восстанавливая состояние незавершённого выезда.
- **Удаление выезда**:
  - Метод `deleteOuting(outingId)` перед выполнением запроса считывает список файлов фото `dao.getOutingPhotos(outingId)`, затем в транзакции удаляет запись из базы (каскад удаляет события и строки фото), а затем удаляет физические файлы с диска.

---

## 3. Аудит фотографий и медиафайлов

| Модуль | Расположение каталога на устройстве | Способ связывания | Лимит размера файла | Лимит каталога | Проверка формата | Защита от удаления разделяемых файлов |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: |
| **JOURNAL** | `files/journal_photos/` | Имя файла в `JournalPhotoEntity.localFileName` | **НЕТ** | **НЕТ** | По mime из resolver (fallback `"image/jpeg"`) | Удаляются только файлы, привязанные к удаляемому выезду/событию |
| **MAP** | `files/places/photos/` | Список имён в `PlaceEntry.photoFileNames` | 20 МБ | 256 МБ | MIME начинается с `"image/"` | **ДА**: `deletePlace` проверяет `filterNot { fileName in otherPlaces }` |
| **GEAR** | `files/gear_photos/` | Имя файла в `GearItem.photoFileName` | 20 МБ | 128 МБ | MIME начинается с `"image/"` | Имя генерируется через UUID, удаление при замене предмета |
| **WEATHER** | `files/weather/photos/` | Имя в `WeatherObservation.photoFileName` | 10 МБ | 128 МБ | Декодирование `BitmapFactory` + ресайз до 2048px | Атомарная запись через `.part`, удаление при удалении записи |
| **COMMUNITY** | `files/community_media/` | Имена в `CommunityDraft.photoFileNames` | 20 МБ | 256 МБ | Проверка `BitmapFactory.decodeBounds` > 0 | `discardUnreferencedPhoto` очищает только непривязанные |

### Критическая уязвимость в `InternalJournalPhotoStore`:
В файле `JournalRepository.kt` метод `copyIntoPrivateStorage` использует прямое потоковое копирование `source.copyTo(output)` **без проверки размера файла и без лимита на суммарный объём каталога**. При попытке пользователя прикрепить несжатый RAW-снимок или серию тяжелых видео/фото свободная память устройства `/data` может быть исчерпана, что приведет к системному `DiskFullException` при следующем коммите SQLite WAL-журнала.

---

## 4. Поведение при повреждении и потере данных

Проверена реакция каждого класса хранилища на нештатные ситуации:
1. **Пустое содержимое или отсутствие файла**:
   - `LocalStore` (MAP): возвращает пустой список `PlaceLoadResult.Success(emptyList())`, если ключ отсутствует.
   - `SharedPreferencesGearStorage`: при отсутствии ключа создаёт чистый `GearSnapshot()` со встроенными комплектами по умолчанию.
   - `SharedPreferencesPlannerStorage`: возвращает пустой список планов.
   - `SharedPreferencesWeatherStorage`, `SafetyStorage`, `CommunityStorage`: возвращают пустые валидные структуры данных.
2. **Повреждённый JSON (битая строка)**:
   - Все SharedPreferences-хранилища перехватывают `JSONException` в блоке `catch`.
   - Возвращается типизированный результат ошибки (`PlaceLoadResult.Failure`, `GearLoadResult.Failure`, `PlannerLoadResult.Failure`, `WeatherLoadResult.Failure` и т.д.).
   - **Защита от перезаписи пустыми данными**: в методах `update()` каждого хранилища первой строкой вызывается чтение:
     ```kotlin
     val before = when (val result = loadUnsafe()) {
         is LoadResult.Success -> result.data
         is LoadResult.Failure -> return@synchronized UpdateResult.Rejected(result.message)
     }
     ```
     Если чтение завершилось ошибкой, `update()` **немедленно прерывает выполнение** и не записывает данные. Повреждённая строка **не заменяется** пустым списком.
3. **Атомарность записи**:
   - `SharedPreferences`: запись выполняется через `preferences.edit().putString(...).commit()`. Android на уровне ОС сначала пишет во временный файл `<name>.xml.bak`, а затем выполняет переименование. Однако внутри процесса сериализация сотен объектов в одну JSON-строку не защищена от OutOfMemoryError.
   - Фотографии: в `WeatherPhotoStore`, `CommunityPhotoStore` и `InternalGearPhotoStorage` запись выполняется в `.tmp` / `.part` файлы с `output.fd.sync()` и последующим `renameTo`. В `InternalJournalPhotoStore` запись ведётся сразу в целевой файл (при сбое остаётся битый файл).
4. **Аварийное завершение (Crash / Kill)**:
   - Если процесс убит между коммитом в Room и удалением фото с диска, физические файлы остаются на диске как сиротские (orphaned media).

---

## 5. Соответствие содержимого BACKUP фактическим хранилищам

Анализ класса `BackupArchiveManager.kt`:
- **Полнота экспорта данных**:
  - В архив упаковываются данные всех 10 модулей: `data/journal.json`, `data/map.json`, `data/gear.json`, `data/planner.json`, `data/knowledge.json`, `data/weather.json`, `data/safety.json`, `data/community.json`, `data/ai.json`.
  - Связи `PlaceVisitStore` (связка выезд ↔ место) упаковываются в `data/map.json`.
  - Связи `PlannerTripLinks` (связка план ↔ safety/knowledge) упаковываются в `data/planner.json`.
  - Все пользовательские фотографии упаковываются в директории `media/<MODULE>/`.
- **Что НЕ попадает в экспорт**:
  - Встроенный каталог статей KNOWLEDGE (он встроен в APK и не требует дублирования).
  - Внешний кэш офлайн-карт Mapsforge (файлы `.map` могут весить гигабайты и не упаковываются в лёгкий бэкап данных).
  - Временные артефакты (`.tmp`, `.part`).
- **Состояние восстановления**:
  - В текущей версии **восстановление данных из ZIP заблокировано на 100%**.
  - Класс `PortableRestoreGate` в `PortableDataContract.kt` оценивает условия восстановления и возвращает статус `UNSUPPORTED`, так как транзакционный координатор восстановления, изолированный staging-буфер и механизм rollback ещё не реализованы.
  - Кнопки в UI отключены. Текущий бэкап работает исключительно в режиме **«Экспорт и проверка валидности»**.

---

## 6. Приватность и безопасность данных

1. **Сетевая изоляция на уровне ОС**:
   - В файле `app/src/main/AndroidManifest.xml` **ОТСУТСТВУЕТ разрешение `android.permission.INTERNET`**.
   - Ядро Android и песочница SELinux аппаратно блокируют любые попытки создания TCP/UDP сокетов. Ни координаты, ни фотографии, ни личные тексты физически не могут быть отправлены на удалённый сервер.
2. **Изоляция локальных файлов**:
   - Все базы данных и фотографии сохраняются в закрытой директории приложения `context.filesDir` (`/data/data/ru.dikora.app/`). Доступ другим приложениям без Root-прав заблокирован ОС Android.
   - В `AndroidManifest.xml` установлен флаг `android:allowBackup="false"`, запрещающий неконтролируемое извлечение данных через Google Cloud Backup и adb backup.
3. **Отсутствие утечек в системные логи**:
   - В кодовой базе приложения отсутствуют вызовы `android.util.Log` с выводом координат, личных заметок или путей к фотографиям.

---

## 7. Ранжированный перечень рисков (P0–P3)

### P0 — Непосредственный риск потери или повреждения данных
1. **Отсутствие лимитов размера в `InternalJournalPhotoStore`**:
   - *Файл*: `app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt`
   - *Метод*: `InternalJournalPhotoStore.copyIntoPrivateStorage`
   - *Причина*: Использование `source.copyTo(output)` без контроля размера копируемого файла и остатка места на носителе.
   - *Последствия*: Переполнение дискового пространства `/data`, сбой последующих транзакций Room и SharedPreferences (`DiskFullException`).

### P1 — Серьёзный риск при обычном использовании
1. **Монолитная сериализация всего модуля в один ключ SharedPreferences**:
   - *Файлы*: `LocalStore.kt`, `GearStorage.kt`, `PlannerStorage.kt`, `WeatherStorage.kt`, `SafetyStorage.kt`, `CommunityStorage.kt`.
   - *Причина*: При росте объёма данных весь массив сущностей превращается в огромную JSON-строку.
   - *Последствия*: Нагрузка на GC, лаги интерфейса при синхронном `.commit()`, а при повреждении XML-файла ОС теряется весь модуль целиком, а не одна запись.
2. **Невозможность восстановления из резервной копии при сбое**:
   - *Файл*: `app/src/main/java/ru/dikora/app/data/backup/PortableDataContract.kt`
   - *Метод*: `PortableRestoreGate.assess`
   - *Причина*: Функция восстановления заблокирована до реализации staging-координатора.
   - *Последствия*: Пользователь имеет валидный ZIP-архив, но при аппаратном сбое или случайном удалении приложения не может восстановить свои записи штатными средствами.
3. **Накопление сиротских файлов (Orphaned photos) при аварийном завершении**:
   - *Файл*: `app/src/main/java/ru/dikora/app/data/journal/JournalRepository.kt`
   - *Методы*: `deleteOuting`, `deleteEvent`
   - *Причина*: Удаление файлов фото с диска выполняется после коммита транзакции в SQLite.
   - *Последствия*: При завершении процесса ОС между коммитом в базу и циклом удаления файлы остаются в закрытой папке навсегда.

### P2 — Ограничение или технический долг
1. **Отсутствие экспортированной baseline-схемы Room**:
   - *Файл*: `app/src/main/java/ru/dikora/app/data/journal/JournalDatabase.kt`
   - *Причина*: Отсутствует сгенерированная компилятором папка `app/schemas/.../1.json`.
   - *Последствия*: Сложность написания автоматических тестов миграции базы данных при переходе на v2.
2. **Неточные сигналы `setAndAllowWhileIdle` в Safety**:
   - *Файл*: `app/src/main/java/ru/dikora/app/data/safety/SafetyReminderScheduler.kt`
   - *Причина*: Отказ от `SCHEDULE_EXACT_ALARM`.
   - *Последствия*: В режиме Doze напоминание может прийти с задержкой 10–15 минут.
3. **Отсутствие интерфейсного инструмента очистки неиспользуемых фото**:
   - *Файл*: `BackupArchive.kt` (`warnAboutUnreferencedMedia`).
   - *Причина*: О неиспользуемых фото сообщается только в логе валидации бэкапа.

### P3 — Улучшение на будущее
1. **Миграция хранилищ MAP, GEAR, PLANNER на Room или DataStore Proto**:
   - Замена монолитных JSON в SharedPreferences на реляционные таблицы SQLite для атомарности отдельных строк.
2. **Реализация безопасного Staging / Rollback для Backup Restore**:
   - Позволит пользователю безопасно распаковать архив с гарантией отката при ошибке.

---

## 8. Подтверждение отсутствия изменений пользовательских данных

В соответствии с правилами диагностического этапа STAGE 41:
- Схемы Room, миграции и SQLite-файлы **не изменялись**.
- Ключи SharedPreferences, JSON-структуры и форматы сериализации **не модифицировались**.
- Идентификаторы UUID сущностей **не перезаписывались**.
- Пользовательские фотографии и файлы в `filesDir` **не перемещались и не удалялись**.
- Архитектура хранилищ осталась в исходном, 100% стабильном состоянии.

---

## 9. План безопасных исправлений на следующих этапах

Исправления, которые можно вносить точечно без риска повреждения пользовательских данных:
1. **Внедрение квот и проверок в `InternalJournalPhotoStore`**:
   - Добавить проверку `copiedBytes <= MAX_PHOTO_BYTES` (20 МБ) и проверку свободного места на диске перед началом копирования.
2. **Фоновый сборщик мусора сиротских фото (Orphan Media Cleaner)**:
   - Реализовать утилиту, сверяющую реальные файлы в `journal_photos`, `places/photos`, `gear_photos` с записями в базе и безопасно удаляющую файлы, на которые нет ссылок в течение 7+ дней.
3. **Генерация baseline JSON-схемы Room v1**:
   - Зафиксировать схему базы данных в `app/schemas` при плановом релизном билде.
4. **Проектирование транзакционного staging-буфера для Backup Restore**:
   - Реализовать распаковку архива во временную папку `files/staging/`, полную валидацию всех внешних ключей и атомарную замену SharedPreferences и SQLite в единой транзакции.

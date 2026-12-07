# DIKORA 6.6 — Stage 31: Интеграция и верификация медиафайлов

Дата анализа: 2026-12-05 (UTC).
Статический аудит конвейера медиа.

---

## 1. Фактическая связь `mediaId` с исходными записями

В экспорте DIKORA медиафайлы не существуют изолированно — каждый файл строго привязан к родительской записи в данных:

1. **JOURNAL (фотографии выездов и событий):**
   - Источник: таблица `journal_photos` в Room (`id`, `outingId`, `eventId`, `localFileName`, `mimeType`).
   - Привязка: `ownerRecordId = photo.outingId`. В переносимом контракте сущность `JOURNAL_PHOTO` ссылается на `id:JOURNAL:{photo.id}`.
   - Архивный путь: `media/photos/journal/{outingId}/{photoId}.{ext}`.
2. **MAP (фотографии сохранённых мест):**
   - Источник: массив `photoFileNames` внутри объекта места в `saved_places`.
   - Привязка: `ownerRecordId = place.id`, `mediaId = sha256:{digest}`. В DTO места ссылка представлена как `PortableMediaReference("photo", mediaId, position = index)`.
   - Архивный путь: `media/photos/map/{placeId}/{placeId}#photo-{index}.{ext}`.
3. **MAP (файлы офлайн-карт):**
   - Источник: каталог `offline-map-catalog/` и бинарные файлы `.map`.
   - Привязка: `ownerRecordId = map.id`, `mediaId = sha256:{digest}`. В DTO сущности `MAP_OFFLINE_MAP`.
   - Архивный путь: `media/offline-maps/{id}.map`.
4. **GEAR (фотографии предметов снаряжения):**
   - Источник: поле `photoFileName` объекта предмета в `snapshot_v1`.
   - Привязка: `ownerRecordId = item.id`, `mediaId = sha256:{digest}`. Позиция `position = 0`.
   - Архивный путь: `media/photos/gear/{itemId}/{itemId}.{ext}`.
5. **WEATHER (фотографии погодных наблюдений):**
   - Источник: поле `photoFileName` в массиве `observations` хранилища `weather_v1`.
   - Привязка: `ownerRecordId = observation.id`, `mediaId = sha256:{digest}`.
   - Архивный путь: `media/photos/weather/{observationId}/{observationId}.{ext}`.
6. **COMMUNITY (аватар профиля и фото черновиков):**
   - Источник: `avatarFileName` профиля и `photoFileNames` в `drafts`.
   - Привязка: для аватара `ownerRecordId = profile.id` (`mediaId = sha256:{digest}`, роль `avatar`). Для фото черновика `ownerRecordId = draft.id` (`position = index`).
   - Архивный путь: `media/photos/community/{id}/{id}#avatar.{ext}` или `...#photo-{index}.{ext}`.

---

## 2. Гарантии целостности медиафайлов

Конвейер экспорта гарантирует:
- **Запрет догадок (No Guessing):** Владелец определяется строго по исходной записи. Использование имени файла для предположения о владельце исключено.
- **Проверка сигнатур:** Метод `detectImageMime` валидирует первые 16 байт каждого фото (JPEG, PNG, WebP, GIF, BMP, TIFF, HEIF). Файлы с повреждёнными заголовками немедленно отбраковываются.
- **Запрет скрытого пропуска (No Silent Drop):** Если запись ссылается на фото, но файл физически отсутствует или повреждён, экспорт останавливается с ошибкой. Запрещено создавать архив со статусом «успешно», если часть вложений утеряна.
- **Дедупликация:** Файлы с одинаковым SHA-256 объединяются под одним `mediaId` с указанием всех владельцев в `additionalOwners` и путей в `duplicatePaths`.
- **Потоковая запись:** Поток ZIP пишет медиа чанками по 64 KiB, непрерывно обновляя SHA-256. В heap не накапливаются массивы байтов изображений.

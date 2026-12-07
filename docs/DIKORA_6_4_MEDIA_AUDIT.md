# DIKORA 6.4 — Stage 29: аудит media pipeline

Статический аудит `BackupArchive.kt` и `PortableDataContract.kt`, 2026-12-05. Не выполнялся на реальном устройстве; фактическая доступность конкретных файлов не утверждается. Ниже `COMPLETE` не выставляется ни одному модулю.

## Источники и ownership

| Модуль / источник | Владелец и локальная ссылка | Archive mapping / ограничения |
|---|---|---|
| JOURNAL | Room `journal_photos`: `id`, `outingId`, optional `eventId`, `localFileName`, `mimeType`, `addedAt`; owner для пути — outing, portable owner record — photo stable ID | `media/photos/journal/{stable outing segment}/{stable photo id}.{detected ext}`. Проверяется event относится к тому же outing; любое отсутствующее/unreadable фото прерывает export |
| MAP | `dikora_local/saved_places[*].photoFileNames[n]`; owner `place.id`, media id `{placeId}#photo-{n}` | `media/photos/map/{place}/{media id}.{ext}`. Portable reference хранит role `photo`, mediaId и position; local filename удаляется. Offline map — отдельный бинарный ресурс, не фотография |
| GEAR | `dikora_gear/snapshot_v1.items[*].photoFileName`; owner/item stable ID | `media/photos/gear/{item}/{item}.{ext}`. Локальное имя не включается в portable record |
| WEATHER | `dikora_weather/weather_v1.observations[*].photoFileName`; owner observation ID | `media/photos/weather/{observation}/{observation}.{ext}`. Файл должен быть читаемым |
| COMMUNITY | profile `avatarFileName`; draft `photoFileNames[n]`; owner profile/draft ID | `media/photos/community/{owner}/{id#avatar или id#photo-n}.{ext}`. Локальный filename удаляется. Источник `CommunityPhotoStore` сохраняет EXIF и явно не утверждает, что геометки удалены; не локальный/server-media pipeline отсутствует |
| MAP offline maps | `filesDir/offline-map-catalog/catalog.properties` и соответствующий content file | Exported as `media/offline-maps/{id}.map`, expected MIME map-specific; checksum и catalog metadata проверяются. Не переносится как photo |

Другие аудированные модули не имеют подключённого экспортного фотоисточника. KNOWLEDGE `imageAssetPath` указывает на APK asset, а не на пользовательский файл; это reference-only и image bytes не включены. INTELLIGENCE image recognition — не настроенный provider, не является media export.

## Проверки pipeline в коде

1. `addPhoto` требует `isFile`, `canRead`, размер `1..MAX_ENTRY_BYTES`, читает сигнатуру и отклоняет неизвестный/несовпадающий MIME. Для JOURNAL ожидаемый MIME берётся из Room; остальные локальные фото проходят MIME detection по signature.
2. Signature detector поддерживает JPEG, PNG, WEBP, GIF, BMP, TIFF, HEIC/HEIF/AVIF; расширение archive entry выбирается по распознанному содержимому. Статический просмотр не является fuzz-тестом детектора и не подтверждает все варианты контейнеров.
3. Поток архива пишет каждый file source в `ZipOutputStream`, одновременно обновляя `MessageDigest(SHA-256)` и размер. JSON/manifest/portable contract тоже получают SHA-256. Содержимое фотографии не читается целиком в дополнительный byte array; image path экспортируется как stream.
4. Archive entry path строится из модуля, стабильного owner/media ID и extension, а не локального filename. Переименование на целевом устройстве не требуется. Original file read-only: pipeline не вызывает delete/move/rename.
5. `PortableMediaInput` формирует `mediaId`: JOURNAL использует `id:JOURNAL:{photo stable ID}`, остальные — `sha256:{digest}`. Идентичный checksum группируется в один manifest entry с `duplicatePaths`; несовпадающие checksum под одним mediaId валидатор объявляет конфликтом.
6. Manifest связывает archivePath, duplicatePaths, MIME, size, sha256, format, owner/additionalOwners и verificationStatus. Record media references включают role/mediaId/position; позиции round-trip через contract JSON. Reference без manifest item или неизвестный owner дают validation error/неполный contract.
7. Cancellation проверяется между sources и внутри копирования/hash offline maps. `CancellationException` при validate не превращается в обычный успех. Ошибка открытия/чтения file или изменившийся expected checksum отклоняет экспорт; частичный архив нельзя маркировать как успешный.

## Результаты по полноте и пределы

- Повреждённая, отсутствующая, нечитаемая или невалидного MIME объявленная фотография приводит к export error; без неё честный `COMPLETE` невозможен. Этот путь не подтверждён тестом на реальном filesystem.
- Предварительная сигнатура читается отдельным коротким потоком, затем полный media file повторно stream-ится в ZIP. Между этими чтениями существует потенциальное race window; размер/source checksum перепроверяются в export flow, но локальный filename mapping не образует filesystem snapshot.
- `warnAboutUnreferencedMedia` сканирует только immediate regular files в JOURNAL/MAP/GEAR/WEATHER/COMMUNITY media directories. Она предупреждает о `.tmp`/`.part` и регулярных файлах без перечисленного owner name. Nested files, symlinks, directory enumeration races, неизвестные типы и неразрешённое владение не классифицируются полноценно; warning не приписывает владельца.
- В каталоге экспортируемых фото существуют только файлы, найденные из текущих persisted references; лишний файл не импортируется в чужую запись. Ошибка directory listing даёт warning. Само отсутствие найденного unreferenced file не доказывает, что все источники приложения исчерпаны.
- `mediaId` для повторяющегося checksum надёжен только при совпадающем MIME и подтверждённых owner links. Если связь не найдена, manifest оставляет `UNKNOWN_MEDIA_OWNER`, который validator отвергает как отсутствующую portable owner record; неизвестное владение не теряется молча.
- Валидация MIME, checksum и streaming была проверена только по исходникам. Не запускались тесты, компиляция, архивирование, нагрузка, cancellation race, измерение peak memory или проверка устройства.

Итог: media layer технически проектирует потоковый перенос и детерминированное archive mapping, но модульная полнота фотографий не доказана. `COMPLETE` по media не заявляется.

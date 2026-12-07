# DIKORA 6.4 — Stage 29: manifest v2 и archive validation

Статический аудит `BackupArchive.kt` / `PortableDataContract.kt`, дата 2026-12-05. Версия формата `DIKORA_BACKUP`, `formatVersion=2`, `minimumReaderVersion=1`; portable contract schema сейчас 1. Ниже перечислено реализованное по коду, не runtime-утверждение.

## Формирование и источники истины

- ZIP содержит `data/*.json`, media entry, `portable-data.json` (portable contract) и `manifest.json`. В manifest сериализуются `complete`, `exportStatus`, `portableRecordCount`, `relationshipCount`, contract path, `restoreLimitations`, per-module IDs/status/count, files и warnings.
- `complete` вычисляется сравнением реального `portable.status == COMPLETE`; не из наличия файлов и не из старого preview. `PortableDataContractBuilder` назначает известные adapters статус `PARTIAL`, missing module snapshot — `UNSUPPORTED`, adapter failure — `PARTIAL`. Поэтому текущий honest outcome не может стать `COMPLETE` только потому, что архив читается.
- Per-module manifest содержит source `recordCount`/schemaVersion и normalized `portableRecordCount`, stable IDs, status, limitations. Отдельные portable module status тоже содержат `stableIds`; validator сопоставляет длины с record count и сверяет module list с portable records. Stable ID scoped по `(module,entityType,stableId)`; массив `stableIds` отображает ID без entityType, поэтому сам по себе не является глобальным ключом.
- File manifest entries несут path/module/size/SHA-256 и, для media, owner ID, media ID/kind/MIME metadata. Contract имеет `mediaManifest` и `relationshipManifest`; validator проверяет ссылки record→manifest, owner existence, SHA-256 формат, archive path presence, duplicate archive paths и verified media status.
- `PortableDataContract.parse` требует точную версию schema, так что неизвестная версия контракта отклоняется; backup validator распознаёт несовместимый будущий format/minimum reader version как `UNSUPPORTED_VERSION`, не как успешную валидацию.

## SHA-256, streaming, limits

- Все archive entries считаются потоково: `ZipOutputStream`, `MessageDigest(SHA-256)` во время копирования, fixed-size buffer; полный image byte array не создаётся. Portable contract hash вычисляется из уже ограниченного JSON byte array; JSON уже сериализуется в память для соответствующего entry.
- Архив проверяет per-file/per-JSON/total JSON и total uncompressed limits: manifest 1 MiB, JSON 32 MiB, aggregate JSON 256 MiB, individual entry 2 GiB, total 8 GiB. Практический memory footprint для исходных JSON и contract может быть заметным; это не bounded-streaming для всех JSON rows.
- Cancellation checks выполняются перед обработкой и в цикле чтения/копирования и hashing offline maps. Ошибка/предел/отмена не должны создавать подтверждённый успешный archive result. Исключения в файловой системе не заменяются фиктивными media values.
- Validator потоково пересчитывает SHA-256 entries, соблюдает limits, обрабатывает cancellation и отклоняет hash/size mismatch. Проверяются формат/версия, required entries, дубли путей и portable/manifest consistency.

## Версии и ограничения

- Понимаются archive v1 и текущая v2; unknown future format version или `minimumReaderVersion` выше поддерживаемого даёт `UNSUPPORTED_VERSION`. Неизвестная portable schema не принимается.
- Contract schema v1 включает `status`, modules, records, media manifest, relationships и limitations. Media reference `position` добавлен в JSON как nullable; при чтении отсутствие трактуется как null (аддитивная совместимость требует теста, он добавлен как исходник, но не выполнялся).
- `relationshipCount` — число relationship manifest edges, не количество уникальных связанных records и не доказательство валидности. `portableRecordCount` — normalized records, не source rows. Предупреждения/limitations остаются видимыми.
- SHA-256 подтверждает совпадение байтов, не происхождение, authenticity, подпись или безопасность содержимого.
- Snapshot consistency обозначена `independent-store-best-effort`; между разными SharedPreferences/Room/data files нет общего атомарного snapshot token. JOURNAL Room rows берутся в одной транзакции, но sidecars/media могут быть прочитаны в другое время.
- Manifest не включает Restore capability. Read-only merge analyzer не применяет решения к сторам. Unsupported version нельзя parse/merge доверительно.

## Подтверждённые пробелы

Нет runtime исполнения. Нет проверки на реальных повреждённых архивных данных, больших фото, cancellation race, записи ZIP при нехватке места, восстановления после process death, hash collision или старых архивов реальными клиентами. Эти пробелы исключают утверждение production-complete.

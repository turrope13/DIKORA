# DIKORA 6.0 — известные ограничения и неготовые обещания

**Назначение:** пользовательская и инженерная честность. Перечень отражает просмотренный workspace и не является исчерпывающим runtime defect list.

## Блокеры данных и восстановления

1. Полный backup/restore, merge, versioned archive importer, tombstones, storage generations, pre-restore rollback и crash recovery отсутствуют. Экспорт отдельных записей через SAF не заменяет backup. `allowBackup=false`; пользователь может потерять данные при удалении/потере устройства. Нельзя обещать безопасное восстановление.
2. JOURNAL Room schema v1 и пустой migrations list; в inspected workspace не найден проверенный Room schema JSON baseline. Room extension/sidecars нельзя мигрировать до подготовки и migration tests.
3. JOURNAL legacy importer запускается через Room `onCreate` и читает живое `dikora_local/journal_entries`; эту DB factory нельзя использовать для будущего staging restore.
4. Room, SharedPreferences, photo stores и cross-module relations не имеют общей атомарной транзакции. Некоторые repositories имеют локальные rollback/recheck safeguards, но whole-app atomicity не доказана.
5. Исторические recovery artifacts относятся к разным этапам; current `Screens.kt`, `PlannerScreen.kt`, `DikoraApp.kt` не byte-equal выбранным snapshots. `recovery/pre-restoration/*` labels содержат reconstructed/pre-recovery; не восстанавливать поверх current автоматически.
6. `LocalStore.trips()` legacy helper использует forgiving row decoder и может вернуть неполный список при неверных элементах; основной JOURNAL сейчас Room-based. До повторного использования legacy helper нужна явная diagnostics/failure API без молчаливой потери.

## Модули и внешние ограничения

- **MAP:** Mapsforge 0.25.0 renderer path/каталог присутствуют в source; нет licensed map fixture, full format validation, render/device proof, attribution verification или confirmed redistribution. Coverage вне файла честно не появится. Нет routing/route model.
- **GPS:** foreground one-shot; нет persistent tracking. Устройство/provider/permission denial могут не дать свежую позицию. Нет авто-save.
- **WEATHER:** provider по умолчанию не настроен. Пользовательский дневник работает отдельно, но current/hours/days forecast не гарантируется. Cached forecast может быть устаревшим; его нужно показать с source/fetchedAt/validUntil.
- **COMMUNITY:** локальный профиль/draft/photo studio, не сеть. Публикация, аккаунты, модерация, likes/comments и social activity не реализованы.
- **INTELLIGENCE:** детерминированный local rules/search/summary engine. Нет генеративной LLM, cloud model, image recognition или доказанной causal inference.
- **KNOWLEDGE:** все 23 V1 articles в packaged catalog имеют `NEEDS_VERIFICATION`. V2 parser/validator не даёт оснований считать сами species/law/medical claims фактологически проверенными.
- **SAFETY:** local reminder system best effort; ОС/OEM/notification permission/exact alarm policy влияют на срок доставки. Не заменяет экстренные службы. Никакого автоматического звонка/SMS/coordinate transmission.
- **ROUTES:** line-of-sight distance only; нет ordered route geometry, GPX import/recording/history, route solver или pedestrian/automotive navigation.
- **FREEMIUM:** нет billing/subscription/entitlement; нет оснований блокировать базовые локальные возможности.
- **CLOUD:** account/cloud sync absent; no backup to server. SAF document provider may itself synchronize a user-selected file, outside DIKORA's local storage.

## UI, архитектура и производительность

- Один большой `:app`; root `DikoraApp.kt`, `Screens.kt`, `PlannerScreen.kt` остаются крупными composition surfaces. Их нельзя переписывать без функционального тестового baseline.
- Root navigation uses transient Compose state/callbacks, not a persisted multi-backstack router. Process death can discard transient tab/module/unsaved editor context.
- HOME JOURNAL Flow теперь обёрнут в `catch` и показывает отдельные loading/error состояния; SOURCE и UI не компилировались/не тестировались, поэтому отсутствие root crash и корректное повторное чтение ещё не доказаны. Sidecar `PlaceVisitStore` failures тоже требуют UI acceptance review.
- Global Search limits results but may materialize broad source metadata before result caps; large histories can impact memory/latency. No benchmark/paging evidence.
- Offline Center samples status at screen open, not in continuous background. A non-error catalog state does not prove actual map render or usable geographic coverage.
- Photo files and rows are separate; some operations preserve orphan files rather than risk dangling references. Orphan inventory/cleanup tool and complete multi-owner reference graph are not universal.
- Current theme uses system sans-serif; explicit Manrope/Inter font assets/adaptive icon variants were not confirmed in source inventory. Accessibility/TalkBack/large-font device review not performed.
- `targetSdk=35` and notification/location/receiver behavior need API/device review; manifest source inspection is not merged-manifest verification.

## Commercial/release readiness

- No compile/dependency resolution/unit test/instrumented test/lint/device/CI result is available in this cycle.
- No release keystore/signing procedure, SBOM, full dependency license audit, privacy policy, 152-ФЗ legal determination, data safety disclosure or release artifact exists as verified evidence.
- Current version metadata (`1.1.0`, code 2) is not a 6.0 release declaration.
- No App Store/Google Play upload or publication is authorized or performed.

## How to communicate

Use explicit verbs: “source code added”, “statically inspected”, “test source exists”, “test executed”, “compiled”, “device verified”. Never turn one status into another. If an external service/data package is missing, show `not configured` or `unavailable`; never use demo output that looks real.

# DIKORA Export — format version 1

An offline, single-record export written as a UTF-8 ZIP document through Android Storage Access Framework. The user chooses the destination with `ACTION_CREATE_DOCUMENT` (`application/zip`). Export does not upload data or modify the source record. The ZIP is plaintext: it is not encrypted and has no password protection.

## Archive layout

- `manifest.json` — UTF-8 JSON descriptor. Required fields: `format` (`DIKORA Export`), `formatVersion` (`1`), `module`, `recordType`, stable `recordId`, ISO-8601 `exportedAt`, and `entries` (archive path plus MIME type for every payload entry; the manifest does not list itself).
- `record.json` — UTF-8 JSON for exactly the selected record. `manifest.json` declares it as `application/json`.
- `photos/NNNN.ext` — only photos referenced by the selected record / selected kit. Each archive path and MIME type is listed in the manifest and the record JSON. Generated archive names never include source paths or raw filenames.

Module identifiers are `JOURNAL`, `MAP`, `GEAR`, `PLANNER`, `KNOWLEDGE`, and `SAFETY`. Current record types are `OUTING`, `PLACE`, `KIT`, `PLAN`, and `PERSONAL_RECORD`. Unknown future fields should be ignored by readers; unknown format versions should be treated as unsupported.

## Record scope

- JOURNAL: one outing, its events and photos, plus its historical JOURNAL × GEAR snapshot. Does not export other outings, MAP visit-history links, or current GEAR catalog data.
- MAP: one place with description, private coordinates, and photos. Does not export other places or visit history.
- GEAR: one selected kit, its referenced inventory items and their photos only.
- PLANNER: one plan; linked place / kit / outing identifiers remain references only.
- KNOWLEDGE: one personal record addressed by article ID (note, favorite, offline flag, last-viewed timestamp); no bundled catalogue. Orphaned personal IDs are still independently exportable.
- SAFETY: one plan and its fields, including participant and trusted-contact text. Other plans, contacts, and checklists are excluded.

The archive contains no app-private absolute paths, database filenames, SharedPreferences filenames, or filesystem paths. It is a data export, not an import/restore format; import is intentionally out of scope.

## Privacy confirmation before SAF

Before launching `ACTION_CREATE_DOCUMENT`, DIKORA resolves only the selected record, displays a Russian confirmation, and requires an explicit choice: «Продолжить экспорт» or «Отмена». The warning says the ZIP is unencrypted; may contain personal records, photos, exact coordinates when present in the selected record, and other private data; and after saving, the chosen location/provider is no longer controlled only by DIKORA. Cancel closes the confirmation, releases the single-flight gate, and does not launch SAF or create a file.

The dialog summarizes only the resolved selection: JOURNAL outing/event/photo counts and whether a historical gear snapshot exists; MAP place, whether coordinates/notes are actually present, and photo count; GEAR kit, selected item count and photo count; PLANNER plan, checklist count and counts of linked IDs; KNOWLEDGE note/favorite/offline/viewed state; or SAFETY plan and whether participant/trusted-contact fields are populated. It does not print coordinate values, contact values, photo names, or data from other records. Counts and presence flags are derived from the selected record's export payload and attachment list.

## Photo validation and ZIP consistency

Image acceptance is deliberately narrower than the formats the detector can recognize. JPEG (`.jpg` / `.jpeg`), PNG, static WebP, BMP, HEIC/HEIF, and AVIF are candidates; GIF and TIFF are always rejected (animation / platform-decoder limitations). The MIME and filename extension must match, and the bytes must match a structural signature/container probe. PNG checks chunk bounds and terminal IEND placement; WebP checks RIFF length and chunk bounds; BMP checks the declared file/header sizes; HEIC/HEIF checks a bounded ISO BMFF `ftyp` box and rejects conflicting HEIF/AVIF brands or image sequences; HEIC and HEIF metadata extensions are accepted within that shared container family. AVIF is kept distinct. JPEG signature probing alone is not a completeness check.

Candidates are then decoded by Android `ImageDecoder` with partial-image results disallowed, a maximum decoded edge of 1024 pixels, a source edge limit of 100,000 pixels, a 100-megapixel source cap, and a full streaming source read; source bytes are not buffered as one unbounded array. Image attachments are deliberately rejected on API 26-27: DIKORA does not fall back to `BitmapFactory`, because bounded `BitmapFactory` decoding cannot provide the same strict rejection of partial/truncated data for every admitted format. Records without photos remain exportable there. API 28+ uses `ImageDecoder`; AVIF additionally requires API 31+ and a working device decoder. Unsupported formats/device decoders, malformed or truncated images, empty files, MIME/extension/signature disagreements, or inconsistent record/manifest references fail preflight before the SAF output is opened. The exact source bytes are SHA-256 hashed during validation and checked again while copying into the ZIP. This detects a source changing between preflight and copy; it is not a cryptographic proof that every container field/CRC is valid, nor a guarantee against decoder bugs or malicious input. There is no fallback MIME or `.jpg` rename.

| Format | Probe level | Export decision |
|---|---|---|
| JPEG | SOI marker probe; full Android decode + source hash | Accept if metadata matches and decoder succeeds; header alone is not trusted |
| PNG | Signature, bounded chunk lengths, initial IHDR, IDAT/IEND presence/order and no trailing bytes; Android decode + hash | Accept still PNG; CRCs are not separately recomputed by DIKORA |
| WebP | RIFF declared length and chunk bounds, single image chunk, animation rejection; Android decode + hash | Accept static WebP only |
| BMP | Declared size, DIB header size and pixel offset bounds; Android decode + hash | Accept if system decoder succeeds |
| HEIC / HEIF | Bounded ISO BMFF `ftyp`, recognized compatible brands, ambiguity/sequence rejection; Android decode + hash | Accept compatible HEIF-family metadata on API 28+ |
| AVIF | Bounded ISO BMFF `ftyp`, AVIF brand distinct from HEIF; ambiguity/sequence rejection; Android decode + hash | Accept only API 31+ with device decoder |
| GIF / TIFF | May be identified by signature, but no complete accepted decoder policy | Always reject |

Before writing archive entries, the record and attachment references are checked so that the JSON descriptors and manifest describe the same photo paths and MIME types. The SAF output is written directly (no personal-data staging file); actual entry names are checked against the expected manifest list. A source-read or write error can therefore leave a partial SAF document temporarily. While the app process is alive, the exporter attempts to delete the exact document URI returned for that operation. A failed/unsupported provider deletion is shown to the user and the user is told the partial document may need manual removal.

## SAF request recovery limits

The single-flight gate and SAF `CreateDocument` launcher are owned by one coordinator hosted above the app theme/navigation, not by a screen or button. Buttons submit only a compact locator (`module`, `recordType`, stable `recordId`, suggested name, and the KNOWLEDGE stored-row requirement). Before confirmation, the selected record and its derived summary remain in ordinary in-memory coordinator state; they are not put in Compose saved instance state or the Activity Bundle. Once the picker is launched, only the encoded locator is held in saved instance state; payloads and photo bytes are never saved there. The app-wide gate remains occupied through picker result handling and ZIP writing, so another screen cannot start a competing request. A result is claimed at most once; a duplicate callback for the claimed URI cannot start a second writer or delete that target. Asynchronous completion releases the gate only when its token still matches the active request. The root resolver resolves the selected record before showing the dialog; the same in-memory snapshot is preflighted after consent and its module/type/ID are checked against the locator before writing. Resolver failure, missing/ambiguous record, or mismatched identity fails closed. On normal picker cancellation the gate is released without creating a destination. Errors after a destination is returned trigger a best-effort deletion of that exact URI; deletion failure is reported for manual cleanup.

The saved locator supports matching an ordinary restored picker result, but the approved payload/preflight result is kept only in memory. If Activity recreation loses that confirmation state before a non-null picker result is handled, the app fails closed, attempts to delete the returned document, and asks the user to retry instead of exporting data that is no longer represented by the visible confirmation. This is **not** a guarantee of recovery after arbitrary process death, force-stop, task removal, or a device/OEM that drops saved state/result delivery. If the process dies after SAF has created a destination or during streaming, the app may be unable to resume or remove that document; inspect the chosen destination for an empty/partial file. No process-death recovery guarantee is claimed.

## Version 1 record payloads

All timestamps inside `record.json` are Unix epoch milliseconds; the manifest's `exportedAt` is ISO-8601 UTC. Nullable values are JSON `null`. IDs retain the source record's stable IDs.

- `JOURNAL/OUTING`: `{ outing, events, unassignedPhotos, gearSnapshot }`. `outing` is one Room outing row; each event keeps its stable ID and event fields. Event `photos` entries carry the stable photo ID, archive `path`, `mimeType`, and `addedAt`. `unassignedPhotos` includes outing photos with `eventId == null` and photos whose event ID no longer resolves in the outing. Photos are queried by `outingId`, not only through the event relation. `gearSnapshot` is the historical sidecar selection as stored for this outing (or `null`); it is never reconstructed from current GEAR.
- `MAP/PLACE`: `{ id, name, description, category, latitude, longitude, createdAt, isFavorite, isPrivate, photos }`. Each photo descriptor contains its archive path and MIME type. No MAP↔JOURNAL visit links are included.
- `GEAR/KIT`: `{ id, name, isBuiltIn, itemIds, items }`. `items` contains only the item IDs referenced by the selected kit. Each item contains its stored descriptive fields; `photo` is `null` or `{ path, mimeType }`.
- `PLANNER/PLAN`: the selected plan's fields, checklist entries, and `gearKitIds` / `linkedOutingIds` reference arrays. Referenced records are not copied.
- `KNOWLEDGE/PERSONAL_RECORD`: `{ articleId, isFavorite, note, isSavedOffline, lastViewedAt }`. This payload is read directly from personal storage and can be emitted even if no current catalogue article has that ID.
- `SAFETY/PLAN`: only the selected plan's `{ id, title, type, place, returnAt, participants, trustedContact, notes, status, createdAt, updatedAt }` fields. Contacts, other plans, and global checklists are not included.

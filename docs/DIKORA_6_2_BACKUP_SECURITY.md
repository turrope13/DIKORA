# DIKORA 6.2 — Backup security and privacy (Stage 27)

**Status:** guardrails in source draft; not security-tested. Backups contain highly sensitive personal data and must be treated as unencrypted plaintext unless the selected SAF provider independently encrypts them.

## Collection and exposure

- Collection is local-only through Android app storage and SAF; no server/cloud upload is added.
- Intended allowlists exclude tokens/secrets, cache/temp/system files, arbitrary directory contents, built-in KNOWLEDGE articles and WEATHER forecast cache. The allowlist is key-specific, not a general dump of all preferences.
- Photos are considered only where app metadata names a file and stable owning record; canonical-child checks prevent path escape, readable/size checks reject missing files, image signatures are checked. Unreferenced files are excluded. This does not establish full content safety or remove EXIF/location metadata.
- Offline map files are copied only from catalog entries and hash checked against catalog before and during export. A valid hash proves matching bytes, not a safe/parseable map.
- UI privacy warning must precede archive creation and tell the user to store the archive securely. Do not log payloads, file contents, IDs beyond operational need, or credentials.

## Archive validation

The reader limits expanded entry count and sizes, rejects absolute/traversal/backslash/NUL paths, directories, duplicates, unexpected entries, bad manifest metadata, checksum mismatch, malformed JSON, unsupported schemas, invalid media signatures/MIME and selected missing owners. It streams bytes and checks cancellation. ZIP decompression can still consume CPU; there is no signature/authentication, encryption, malware scanning or complete semantic validation. Hashes do not defend against an attacker who can rewrite both content and manifest.

## Operational limitations

Best-effort reads can race live writes. SAF provider can retain a partial output after write failure/cancellation. There is no shared snapshot, durable operation journal, encryption-at-rest format or recovery transaction. Do not enable restore/merge based on preflight alone. Do not promise secure deletion of a backup; file retention is controlled by the SAF provider/user.

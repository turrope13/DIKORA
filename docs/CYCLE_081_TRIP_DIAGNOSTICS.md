# Cycle 081 — cross-module trip link diagnostics

Report shared SAFETY target IDs as review hints, separately from multiple SAFETY links per expedition. Exclude blank IDs from ambiguity and inactive counts while disclosing invalid identity links independently of source availability. Show partial-source status explicitly. Three regression tests. No automatic deletion or modification of records, no schema changes or APK. Storage already rejects invalid links on read; diagnostics do not bypass that guard. Shared safety references are not necessarily errors. CI and device UI checks pending.

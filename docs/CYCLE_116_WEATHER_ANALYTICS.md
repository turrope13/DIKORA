# Cycle 116 — observation analytics allocation reduction

Replaces per-metric sample, timestamp and value lists with one bounded accumulator per metric. Preserves valid-value filtering, identity conflicts, chronology, signed-zero distinction and scoped endpoint rules. Group labels use a linear selection instead of sorting each group's records. Four additional regression tests. No change to forecast provider, storage schema or interpretation of saved observations. CI and device performance measurement pending; no measured speed or memory claim. No APK, dependencies or paid services.

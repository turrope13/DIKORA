# Cycle 121 — bounded Knowledge search history

Adds ordinary writer admission before the history lock, including explicit clearing. Limits raw query length before whitespace normalization and encoded document size/count before list construction. The encoded limit accommodates worst-case JSON escaping for all eight supported 200-code-unit queries. Corrupt history remains unchanged rather than silently overwritten. Three regression tests. No production restore activation, network change, APK, new dependencies or paid service. CI pending.

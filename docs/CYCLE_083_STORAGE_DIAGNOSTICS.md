# Cycle 083 — local storage diagnostics

Distinguishes inaccessible roots, entry/depth limits and skipped entries. The UI displays unavailable roots explicitly and calls a partial size an observed subtotal rather than a guaranteed lower bound for a changing filesystem. Adds cancellation check during directory iteration and three regression tests; strengthens two existing tests. No deletion, permission, storage format or APK changes. Concurrent filesystem mutation and symlink replacement races are not eliminated; on-device UI and CI pending.

# Cycle 117 — expedition readiness integrity

Rejects blank equipment IDs even when matching corrupt catalog entries exist. The equipment integrity summary and expedition readiness use the same blank-reference rule. Negative or impossible checklist counts report UNKNOWN rather than ready/unconfigured; valid zero and incomplete checklists retain existing semantics. Four regression tests. No migration, deletion, new dependencies, permissions, APK or paid services. CI pending. This is diagnostic validation, not a guarantee of real-world expedition safety.

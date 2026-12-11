# Cycle 113 — operation-specific exclusive admission

Adds a typed exclusive lease with a synchronized isHeld check. Closed leases never regain validity when a different operation acquires admission; writer leases remain separate and idempotent. Three regression tests exercise stale ownership, cross-thread release and exception cleanup. This is only an in-process admission primitive; no proof of full writer coverage, cross-process exclusion, filesystem durability or restore correctness. Production restore remains disabled. No APK, dependencies or paid services. CI pending.

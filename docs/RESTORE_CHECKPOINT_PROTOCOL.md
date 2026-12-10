# Restore checkpoint foundation (cycle 055)

Public restore remains blocked. The new verifier is an internal read-only building block, not a transaction coordinator. It checks a flat isolated checkpoint against caller-supplied trusted metadata: exact file set, safe unique names, bounded aggregate size, regular files without symlinks, exact byte count and SHA-256. Cancellation propagates. It does not create, delete or apply files.

Next stages:
1. Define an explicit inventory of all live stores, media and settings and adapters to produce consistent logical snapshots. Never copy a live Room database without its transaction/checkpoint contract.
2. Enforce an app-wide writer barrier including background workers, repositories and alarm receivers. A backup-only mutex is insufficient.
3. Persist operation-bound baseline and staged manifests in private durable storage, confirm their readback and verify both generations. Keep them through any uncertain outcome.
4. Commit PREPARED then APPLYING before any live mutation; verify staged and baseline under the same exclusive guard. Readback alone cannot substitute for isolation.
5. Apply adapters with deterministic ordering, verify all live stores, commit only after successful verification; on interruption resume rollback from durable evidence. Fail closed if recovery cannot be confirmed.
6. Exercise failures at each boundary, process death, low disk space, cancellation and repeated recovery on a physical Android device.

The verifier does not authenticate manifests, prove atomic durability or prevent concurrent path replacement. Those require the future private-storage and exclusive-operation contracts. No change to the public restore gate.

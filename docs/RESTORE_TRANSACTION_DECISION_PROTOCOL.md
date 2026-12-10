# Restore decision protocol — cycle 062

Internal pure policy only. The public restore entry point remains blocked. The new policy derives one next action from a confirmed journal record, operation-bound baseline/candidate verification, isolation evidence and the result of live-store verification.

- PREPARING -> PREPARED -> APPLYING must be persisted and confirmed before mutation.
- Restart during preparation permits abort; restart during APPLYING requires rollback, never candidate replay.
- Missing baseline or uncertain rollback keeps recovery required.
- COMMITTED and ROLLED_BACK require independently verified live state.
- Terminal records do not authorize any additional write.

A future executor must bind live verification to the operation, phase, role and generation, obtain real exclusive isolation, confirm each journal write before acting, and keep the baseline until recovery or commit is confirmed. Boolean evidence in this prototype is not an authorization capability. No production adapters, snapshot persistence, startup rollback, cleanup or real data writes are connected. Tests exercise decision rules, not cross-store atomicity.

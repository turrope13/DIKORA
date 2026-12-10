# Experimental restore executor — cycle 063

The coordinator uses the existing durable journal and the pure decision protocol. It confirms the operation identity and phase before mutation and before each transition, then requests live verification from the role-specific adapter. An existing APPLYING record never replays candidate data. Uncertain application triggers rollback; failed rollback records RECOVERY_REQUIRED and stops. Cancellation propagates, leaving the durable in-progress record for later recovery.

Only a fake session is provided in tests. No production session exists, and the public restore gate is unchanged. The caller contract is not yet a real exclusion capability: production code must prove full writer/reader isolation, bind a durable manifest to the operation, implement idempotent module adapters and preserve checkpoints across failure. It must keep normal startup blocked after an uncertain result or cancellation. Tests simulate adapter errors and reopening the journal, not actual Android process death or multi-store atomicity.

This change is stacked on cycle 062 to preserve that branch's CI run.

# Cycle 077 — restore fault injection

Extends the existing experimental restore coordinator PR with five regression tests for invalid checkpoint evidence, isolation loss after candidate write, failed live verification without exception, baseline invalidation during application, and restart during preparation. These are fake-session tests; real store adapters, durable on-device isolation and power-loss recovery remain unproven. Public restore stays disabled. This commit also triggers pull-request CI after the earlier retarget to main. No APK, dependencies or production activation.

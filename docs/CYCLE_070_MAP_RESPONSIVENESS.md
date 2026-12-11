# Cycle 070 — local map responsiveness

Nearby saved places now calculate on Dispatchers.Default with keyed cancellation and loading state, and retain only the nearest bounded set while counting all matches. Conflicting IDs stay excluded. Equal polar locations have zero distance and no bearing; tiny longitude differences avoid unnecessary modulo rounding. Five regression tests cover ties, counts, conflicts, cancellation and geodesy. No GPS requests, new map provider, dependencies or APK. Android CI, Compose/device interaction and performance benchmarks are pending.

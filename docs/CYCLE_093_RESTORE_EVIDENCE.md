# Cycle 093 — read-only restore reference evidence

Experimental bridge between cycle 092 independent reference records and the transaction protocol. Reopens the record for the operation, verifies baseline and candidate independently, rereads the reference record, and binds results to the operation and checkpoint role. Missing, corrupt or changed records fail both roles closed; a damaged candidate can still permit the protocol to select rollback if the baseline is verified and isolation is independently proven. Six regression tests cover role identity, candidate/baseline corruption, missing or malformed references, wrong operations and cancellation.

This does not prove exclusive isolation, physical durability or live data integrity. No production wiring, restore activation, APK, new dependencies or paid service. CI required before integration.

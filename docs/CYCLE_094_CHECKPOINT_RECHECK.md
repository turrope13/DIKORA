# Cycle 094 — checkpoint verification consistency

Repeat directory membership checks after hashing all files; recheck previously observed file metadata and directory identity/mtime before returning success. Two deterministic regression tests simulate an earlier file changing while a later file is being checked, and an extra file appearing during hashing. This detects some concurrent mutation, not all races or same-size writes with preserved metadata; exclusive isolation is still required. Experimental only, public restore disabled. No APK or dependencies. CI pending.

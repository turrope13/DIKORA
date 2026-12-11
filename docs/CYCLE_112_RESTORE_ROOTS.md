# Cycle 112 — restore root separation

Checks real paths of existing snapshot, reference and journal roots before preparation begins, rejects equal/nested directories and resolves ancestor aliases. Reference persistence also rejects overlapping snapshot/reference roots independently. Six added tests. This is a conservative layout check, not proof of directory permissions, separate physical devices, directory-entry durability or protection from concurrent hostile writers. No production restore activation. No APK, dependencies or paid services. CI pending.

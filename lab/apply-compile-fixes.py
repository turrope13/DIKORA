from pathlib import Path
import sys

root = Path(sys.argv[1]) / "app/src/main/java/ru/dikora/app/ui/screens"
def replace(path, old, new, count):
    s = path.read_text(encoding="utf-8")
    if s.count(old) != count:
        raise RuntimeError(f"Unexpected source state: {path.name}")
    path.write_text(s.replace(old, new), encoding="utf-8")
    print(f"Patched {path.name}: {count} occurrence(s)")

replace(root / "FieldModeScreen.kt",
    "    // Do not carry consent to show coordinates to a different or edited saved place.\n    var preciseCoordinatesVisible by remember(selectedPlace?.id, selectedPlace?.latitude, selectedPlace?.longitude) { mutableStateOf(false) }\n        ?: planPlaceId?.let { id -> places.singleOrNull { it.id == id } }",
    "        ?: planPlaceId?.let { id -> places.singleOrNull { it.id == id } }\n    // Do not carry consent to show coordinates to a different or edited saved place.\n    var preciseCoordinatesVisible by remember(selectedPlace?.id, selectedPlace?.latitude, selectedPlace?.longitude) { mutableStateOf(false) }", 1)
replace(root / "PlannerScreen.kt",
    "plan.id in favoritePlanIds, scheduleIndex.conflictCount(plan.id),",
    "plan.id in favoritePlanIds, conflictCount = scheduleIndex.conflictCount(plan.id),", 3)

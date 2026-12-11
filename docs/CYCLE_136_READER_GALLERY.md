# Cycle 136 — adaptive Knowledge reader and bounded photo gestures

Reader text controls stack based on actual available width and system font scale. Gallery pan is bounded conservatively by viewport size, including after resize, and invalid gesture values are rejected. Adds an explicit full-width reset zoom action. The bounds are not exact letterboxed bitmap bounds; device gesture behavior still requires physical testing. Three pure regression tests. No new photos or catalog entries, dependencies, APK or paid service. CI pending.

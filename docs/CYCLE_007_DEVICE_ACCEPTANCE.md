# Cycle 007 — device acceptance

Status: pending execution. Record device, Android version, build SHA and evidence for each case.

| ID | Scenario | Expected result |
|---|---|---|
| K01 | Open Knowledge repeatedly, including cold launch and offline | No crash; catalog opens |
| K02 | Open article, rotate, return | Reading state retained; no crash |
| N01 | Switch among five root tabs | Home, Knowledge, Maps, AI, Profile; no duplicate tabs |
| N02 | Open planner then safety or weather; press system Back | Return to planner with draft retained |
| N03 | Open Knowledge then AI; press Back | Return to Knowledge |
| U01 | Inspect all five tabs at normal and large font sizes | No clipped labels or overlapping controls |
| M01 | Enable network maps on clean installation without import | Basemap loads with attribution |
| M02 | Pan, pinch, select marker, rotate screen | Correct camera and marker selection; no crash |
| M03 | Disable network or disconnect; retry | Clear error; no crash; offline data preserved |
| M04 | Import supported offline map | Existing import remains functional |
| A01 | Render headings, bold, lists and ordinary Russian words in AI | Readable formatting; no erroneous redaction |
| D01 | Upgrade existing installation | Journal, plans, places and settings preserved |

| S01 | Create safety plan, enter all fields, rotate and save | Draft retained; exactly one plan saved |
| S02 | Edit existing safety plan or contact, recreate activity | Correct record and unsaved fields restored; no duplicate |
| S03 | Add and edit checklist item, rotate before saving | Correct group, item and text retained |
| G01 | Create or edit gear item and kit, rotate before saving | Fields and membership selections retained |
| G02 | Enter maintenance record, rotate before saving | Date, summary and notes retained |
| G03 | Select photo using system picker, rotate and save | Selected photo copied into private storage |
| G04 | Replace or remove photo, cancel editor | Existing saved photo unchanged; temporary owned grant released |
| G05 | Recreate process after selecting photo; revoke access or remove source | Restore accessible image or report failure without losing saved item |
| G06 | Tap save repeatedly or dismiss while saving | No duplicate record or premature permission release |

For recreation tests use rotation and Android developer option Don't keep activities separately. For process death, background the app and use adb shell am kill ru.dikora.app (verify package ID first); reopen via recents. Do not clear application data. Record permission-provider limitations and any missing error handling as failures, not passes.

Release gate: latest source passes unit tests and lint without errors; debug APK built from recorded SHA; device cases executed and failures documented. Capture Logcat for any crash. No case is marked passed until executed.

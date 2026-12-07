# DIKORA AI 1.0 — architecture and capability boundaries

## Purpose and honest mode label

DIKORA AI is a local deterministic assistant layer over existing DIKORA repositories. It is **not** a large language model. It performs Russian keyword/topic classification, bounded substring ranking, structured counts, and fixed explanations that cite the records used. There is no network client, API key, cloud mode, account, or image-recognition model in this implementation. The UI states those limitations and reports when local evidence is missing.

## Components and data flow

1. `AiAssistantScreen` provides chat, mode selection, history, privacy controls, local insights, cancellation, citations, copying, and local feedback.
2. `AiRepository` is the AI Core coordinator. It applies mode and permissions, asks `AiContextGateway` for only the permitted on-demand context, calls `AiLocalEngine`, and persists bounded conversation state.
3. `AiContextGateway` is the read-only context adapter. It reads existing JOURNAL, MAP, GEAR, PLANNER, KNOWLEDGE, WEATHER, SAFETY, and COMMUNITY repository/model APIs. It does not write to those modules. Related records (for example, JOURNAL links for MAP history or GEAR data for PLANNER readiness) are included only when each corresponding module permission is enabled.
4. `AiLocalEngine` supplies explicit topic rules for each module. It treats missing values as missing, separates outing counts from event/quantity counts, flags small or truncated samples, distinguishes manually entered weather from saved provider forecasts, and labels KNOWLEDGE verification status.
5. `AiStorage` stores AI-specific conversations, ratings, privacy settings, and hidden-insight keys in an isolated namespace.

Flow: user prompt → local sanitization → permission/mode gate → on-demand repository reads on IO → local classification/search/structured analysis → answer with evidence summary and stable-ID sources → local history write with reread verification.

## Context and privacy defaults

- `AiLaunchContext` carries an optional source module, record ID, and display label. The app shell exposes DIKORA AI from HOME and the feature catalog and an app-wide AI action while module screens are open. Module source links route back to real records where the destination screen accepts a stable ID. The Knowledge article and Weather observation/forecast and GEAR item/kit routes have explicit deep-link handling.
- Context is scoped to the selected mode/current module and its permitted related modules. `Анализ моих данных` can read all individually enabled modules. A module-specific mode cannot bypass module permissions. Home-local ambiguous questions do not scan all personal modules.
- The global personal-data switch and every module switch default off. SAFETY phone/name/participant fields and MAP numeric coordinate properties are not added to the analysis context. User notes may be searched locally, then coordinate/phone/email and labeled secret patterns are redacted from stored AI text. Redaction is heuristic, not a complete secrets detector.
- Context reset clears the source record and sets a conversation boundary: prior messages remain visible but are not reused for follow-up matching. Clearing history is a separate explicit action.
- AI has no background worker, persistent analytics cache, telemetry, or external transmission path.

## Implemented deterministic features

- Russian topic routing across KNOWLEDGE, JOURNAL, MAP, GEAR, PLANNER, WEATHER, SAFETY, and local COMMUNITY summary, using aliases and lexical topic rules.
- Bounded text ranking using title/body/field token matches; current dialogue's recent user turns can provide local follow-up terms.
- KNOWLEDGE search across existing article title, category, body, summary, region, season, source, and status. Answers show article title, stored verification status/date, stored source name/URL and an internal stable-ID action to open the original DIKORA article. `NEEDS_VERIFICATION`, `OUTDATED`, `REFERENCE`, and `PARTIALLY_VERIFIED` results are explicitly not presented as established facts. The assistant does not update article status.
- JOURNAL outing/date/type/event search; count of matching outing rows; fish-count sum only where `fishCount` exists; historical GEAR snapshots; explicit note that snapshot frequency is not actual use. Current-year two-season comparison counts outing rows only and flags small samples. Events, quantities, and outings are not conflated.
- MAP saved-place/category/favorite search and optional counts via stable MAP↔JOURNAL links. Exact coordinate fields are not put in context. Without JOURNAL permission, visit analysis is withheld.
- GEAR inventory, kits, direction, condition, quantity, membership, and recorded maintenance events. Missing maintenance history is not evidence that maintenance never occurred. Suggestions do not alter inventory.
- PLANNER plan status, dates, checklist completion, kit names where GEAR access is allowed, and the existence of PLANNER preparation flags. It never changes plans or checklist flags.
- WEATHER explains stored observations and any genuinely persisted `WeatherForecast` metadata only. It labels user observations, source, fetch/validity dates and stale forecasts. If there is no provider result, it says forecast/current weather is unavailable.
- SAFETY reads plan status and checklist checkmarks without importing names, phone numbers, participant details, or changing alert/contact/return state. For immediate danger it directs the user to local emergency services; it does not provide medical diagnosis or contact emergency services.
- Insights are generated on opening/refresh from currently permitted records. Implemented insight cards include JOURNAL history, unfinished PLANNER tasks, GEAR unassigned items, and linked MAP visits; cards provide source links, sample-size notices, and a locally stored hide/restore choice. They are not separately cached.

## Local storage and limits

- Namespace: `dikora_ai`; key: `ai_snapshot_v1`; schema version 1. It is independent of Room and existing module keys. SharedPreferences are app-private sandbox storage, **not encryption-at-rest**; Android backup/device compromise protections are outside this layer.
- Corrupt/unknown JSON is returned as a failure; writes are refused rather than replacing it with empty history. Writes use `commit()` and reread confirmation.
- Defaults: 30 conversations maximum, 60 messages per conversation, 1,500 characters per message, 20 sources per answer, 450,000 total saved text characters. Limits reject new writes; conversation or message history is not silently evicted. User deletion/clear is explicit.
- Preferences and answers/feedback stay local. Hidden insight IDs are bounded to 50.

## Extension points — interfaces, not features

- `AiProvider` / `NotConfiguredAiProvider`: provider seam only. No cloud or local language-model implementation is wired. No Cloud AI mode is offered.
- `AiImageRecognitionProvider` / `NotConfiguredAiImageRecognitionProvider`: no species/track/plant/equipment identification, confidence scores, or image transfer is implemented.
- Future providers require a separate explicit consent and data preview, opt-out, payload limits, error handling, and server-side secret management. No client API secret should be introduced.

## Not implemented / limits

- No free-form reasoning or reliable general natural-language understanding; classifier vocabulary and substring ranking are limited.
- No comprehensive cross-year or arbitrary date-range analytics, statistical modeling, causal/seasonal correlation, or verified fishing/hunting success scoring.
- MAP history counts only saved stable-ID links and cannot prove a visit where no link exists; no route generation or map/network service.
- PLANNER required-item checklist text is not a stable item relationship; readiness flags are not equivalent to verified packing.
- No SAFETY contact lookup details, SMS, alerts, emergency action, medical advice, or automatic safety changes.
- No live forecast if a real provider is absent; no bite/animal-behavior promises.
- No club memberships, Community posts or moderation, image recognition, cloud provider, registration, or external API.
- General source-opening support is limited by destination screens; SAFETY/COMMUNITY sources open their module rather than an individual record.
- The shell's global AI action carries current module and an ID only when the app shell already owns one. Some internally selected rows do not expose their selected stable ID to the shell; in those cases context is module-level. Returning from an overlay reconstructs conditional module screens, so exact transient UI state restoration is not guaranteed by the current navigation structure.

## Verification note

This document describes source-level implementation only. No Gradle/KSP, compilation, tests, Android Lint, CI, or APK build was run. See the final chat report for the audited branch, HEAD, and status.

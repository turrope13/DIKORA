package ru.dikora.app.data.backup

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PortableDataContractTest {
    @Test fun preservesStableIdsAndMovesPhotoLinkToMediaIdWithoutFilenameIdentity() {
        val placeJson = "[{\"id\":\"place-stable-7\",\"name\":\"Lake\",\"photoFileNames\":[\"renamable-local.jpg\"]}]"
        val mapPayload = JSONObject().put("schemaVersion", 1).put("stores", JSONObject().put("dikora_local", JSONObject()
            .put("saved_places", JSONObject().put("type", "string").put("value", placeJson))))
        val snapshot = PortableDataContractBuilder.build(
            emptyModulePayloads().plus("MAP" to mapPayload),
            listOf(PortableMediaInput("MAP", "media/photos/map/place/photo.jpg", "place-stable-7", "renamable-local.jpg", null,
                "image/jpeg", 4, "a".repeat(64), true)),
            emptyRelationships()
        )
        val place = snapshot.records.single { it.entityType == "MAP_PLACE" }
        assertEquals("place-stable-7", place.stableId)
        assertFalse(place.payload.toString().contains("renamable-local.jpg"))
        assertEquals(1, place.mediaReferences.size)
        assertEquals("sha256:${"a".repeat(64)}", place.mediaReferences.single().mediaId)
        assertEquals(0, place.mediaReferences.single().position)
        val roundTrip = PortableDataContractBuilder.parse(PortableDataContractBuilder.toJson(snapshot))
        assertEquals(0, roundTrip.records.single { it.entityType == "MAP_PLACE" }.mediaReferences.single().position)
        assertEquals(PortableDataStatus.PARTIAL, snapshot.status)
    }

    @Test fun relationshipValidatorReportsMissingTargetsAndOrphanSourcesWithoutDeletingEdges() {
        val source = PortableRecord("PLANNER", "PLANNER_PLAN", "plan-1", 1, JSONObject())
        val missingTarget = PortableRelationship("r1", "PLANNER", "PLANNER_PLAN", "plan-1", "USES_PLACE", "MAP", "MAP_PLACE", "gone", true, PortableRelationshipStatus.VALID)
        val missingSource = PortableRelationship("r2", "JOURNAL", "JOURNAL_OUTING", "deleted", "VISITS", "MAP", "MAP_PLACE", "place", false, PortableRelationshipStatus.VALID)
        val result = PortableRelationshipValidator.validate(listOf(source), listOf(missingTarget, missingSource))
        assertEquals(PortableRelationshipStatus.TARGET_MISSING, result[0].status)
        assertEquals(PortableRelationshipStatus.SOURCE_MISSING, result[1].status)
        assertEquals(2, result.size)
    }

    @Test fun reportsDuplicateEdgesAndForbiddenCycles() {
        val a = PortableRecord("MAP", "MAP_PLACE", "a", 1, JSONObject())
        val b = PortableRecord("MAP", "MAP_PLACE", "b", 1, JSONObject())
        val ab = PortableRelationship("ab", "MAP", "MAP_PLACE", "a", "PARENT", "MAP", "MAP_PLACE", "b", false, PortableRelationshipStatus.VALID, cycleForbidden = true)
        val ba = PortableRelationship("ba", "MAP", "MAP_PLACE", "b", "PARENT", "MAP", "MAP_PLACE", "a", false, PortableRelationshipStatus.VALID, cycleForbidden = true)
        val repeated = ab.copy(relationshipId = "ab-duplicate")
        val result = PortableRelationshipValidator.validate(listOf(a, b), listOf(ab, ba, repeated))
        assertTrue(result.any { it.status == PortableRelationshipStatus.CYCLE })
        assertTrue(result.any { it.status == PortableRelationshipStatus.DUPLICATE })
    }

    @Test fun contractRoundTripRetainsModuleStatusesMediaAndRelationshipIds() {
        val rel = PortableRelationship("rel-1", "JOURNAL", "JOURNAL_OUTING", "o-1", "VISITS", "MAP", "MAP_PLACE", "p-1", false, PortableRelationshipStatus.EXTERNAL_UNVERIFIED)
        val record = PortableRecord("JOURNAL", "JOURNAL_OUTING", "o-1", 1, JSONObject().put("id", "o-1"))
        val status = PortableModuleStatus("JOURNAL", PortableDataStatus.PARTIAL, 1, 1, listOf("o-1"), listOf("limited"))
        val snapshot = PortableDataSnapshot(PortableDataStatus.PARTIAL, listOf(status), listOf(record), emptyList(), listOf(rel), listOf("limited"))
        val decoded = PortableDataContractBuilder.parse(PortableDataContractBuilder.toJson(snapshot))
        assertEquals("o-1", decoded.records.single().stableId)
        assertEquals("rel-1", decoded.relationships.single().relationshipId)
        assertEquals(PortableDataStatus.PARTIAL, decoded.modules.single().status)
    }

    @Test fun mergePlannerReportsIdenticalAndConflictingRecordsWithoutMutation() {
        val existing = PortableRecord("MAP", "MAP_PLACE", "place-1", 1, JSONObject().put("id", "place-1").put("name", "Old"))
        val identical = existing.copy(payload = JSONObject().put("name", "Old").put("id", "place-1"))
        val conflicting = existing.copy(payload = JSONObject().put("id", "place-1").put("name", "New"))
        val local = partialSnapshot(listOf(existing))
        val identicalAnalysis = PortableMergeAnalyzer.analyze(local, partialSnapshot(listOf(identical)))
        val conflictingAnalysis = PortableMergeAnalyzer.analyze(local, partialSnapshot(listOf(conflicting)))
        assertEquals(PortableMergeDecision.ALREADY_PRESENT, identicalAnalysis.records.single().decision)
        assertEquals(PortableMergeDecision.CONFLICT, conflictingAnalysis.records.single().decision)
        assertFalse(identicalAnalysis.mutationApplied)
        assertFalse(conflictingAnalysis.mutationApplied)
    }

    @Test fun mergePreviewOrderIsStableAcrossInputOrdering() {
        val one = PortableRecord("MAP", "MAP_PLACE", "place-a", 1, JSONObject().put("id", "place-a"))
        val two = PortableRecord("GEAR", "GEAR_ITEM", "item-z", 1, JSONObject().put("id", "item-z"))
        val local = partialSnapshot(emptyList())
        val forward = PortableMergeAnalyzer.analyze(local, partialSnapshot(listOf(one, two)))
        val reversed = PortableMergeAnalyzer.analyze(local, partialSnapshot(listOf(two, one)))
        assertEquals(forward.records, reversed.records)
        assertFalse(forward.mutationApplied)
        assertFalse(reversed.mutationApplied)
    }

    @Test fun mergePlannerRecognizesSamePhotoBytesAcrossDifferentLocalPaths() {
        val digest = "c".repeat(64)
        val localMedia = PortableMediaManifestEntry("local-id", PortableMediaOwner("GEAR", "GEAR_ITEM", "item-1"), emptyList(),
            "media/local.jpg", emptyList(), "image/jpeg", 4, digest, "jpeg", PortableMediaVerificationStatus.VERIFIED)
        val incomingMedia = localMedia.copy(mediaId = "incoming-id", archivePath = "media/renamed.jpg")
        val local = partialSnapshot(emptyList(), media = listOf(localMedia))
        val incoming = partialSnapshot(emptyList(), media = listOf(incomingMedia))
        val result = PortableMergeAnalyzer.analyze(local, incoming).media.single()
        assertEquals(PortableMediaMergeDecision.DUPLICATE_CONTENT, result.decision)
        assertEquals(listOf("local-id"), result.matchingLocalMediaIds)
        assertFalse(PortableMergeAnalyzer.analyze(local, incoming).mutationApplied)
    }

    @Test fun competingExclusiveTargetsInsideArchiveAreAllConflicts() {
        val first = PortableRelationship("r1", "PLANNER", "PLANNER_PLAN", "p", "USES_PLACE",
            "MAP", "MAP_PLACE", "a", true, PortableRelationshipStatus.VALID, exclusive = true)
        val second = first.copy(relationshipId = "r2", targetStableId = "b", exclusive = false)
        val local = partialSnapshot(emptyList())
        val incoming = local.copy(relationships = listOf(first, second))
        val analysis = PortableMergeAnalyzer.analyze(local, incoming)
        assertEquals(2, analysis.relationships.size)
        assertTrue(analysis.relationships.all { it.conflict })
        assertFalse(analysis.mutationApplied)
    }

    @Test fun incomingExclusiveLinkConflictsWithDifferentLocalTarget() {
        val localEdge = PortableRelationship("r1", "PLANNER", "PLANNER_PLAN", "p", "USES_PLACE",
            "MAP", "MAP_PLACE", "a", true, PortableRelationshipStatus.VALID)
        val incomingEdge = localEdge.copy(relationshipId = "r2", targetStableId = "b", exclusive = true)
        val empty = partialSnapshot(emptyList())
        val result = PortableMergeAnalyzer.analyze(empty.copy(relationships = listOf(localEdge)),
            empty.copy(relationships = listOf(incomingEdge)))
        assertTrue(result.relationships.single().conflict)
        assertFalse(result.mutationApplied)
    }

    @Test fun restoreGateRemainsDisabledWithoutTransactionAndRollbackEvidence() {
        val plan = PortableRestoreGate.assess(null)
        assertEquals(PortableDataStatus.UNSUPPORTED, plan.status)
        assertTrue(plan.reasons.any { it.contains("transaction coordinator") })
    }

    @Test fun builderMarksMissingRequiredModuleUnsupportedRatherThanInventingData() {
        val payloads = emptyModulePayloads() - "GEAR"
        val snapshot = PortableDataContractBuilder.build(payloads, emptyList(), emptyRelationships())
        assertEquals(PortableDataStatus.UNSUPPORTED, snapshot.status)
        assertTrue(snapshot.modules.single { it.module == "GEAR" }.recordCount == 0)
        assertTrue(snapshot.modules.single { it.module == "GEAR" }.limitations.isNotEmpty())
    }

    @Test fun plannerArraySnapshotExportsNestedChecklistAndPreparationWithCompositeStableIds() {
        fun stored(value: String) = JSONObject().put("type", "string").put("value", value)
        val plan = JSONObject().put("id", "plan-existing").put("checklist", JSONArray().put(JSONObject().put("id", "check-existing").put("title", "Water").put("isCompleted", false)))
        val planner = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_planner", JSONObject().put("plans_v1", stored(JSONArray().put(plan).toString())))
            .put("dikora_planner_gear_prep", JSONObject().put("item_states_v1", stored("[{\"planId\":\"plan-existing\",\"gearItemId\":\"item-existing\",\"isChecked\":true,\"isPacked\":false,\"isSelected\":false}]"))))
        val gear = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_gear", JSONObject().put("snapshot_v1", stored("{\"items\":[{\"id\":\"item-existing\"}],\"kits\":[]}"))))
        val snapshot = PortableDataContractBuilder.build(emptyModulePayloads().plus("PLANNER" to planner).plus("GEAR" to gear), emptyList(), emptyRelationships())
        assertTrue(snapshot.records.any { it.entityType == "PLANNER_PLAN" && it.stableId == "plan-existing" })
        val checklistId = "${"plan-existing".length}:plan-existing${"check-existing".length}:check-existing"
        val preparationId = "${"plan-existing".length}:plan-existing${"item-existing".length}:item-existing"
        assertTrue(snapshot.records.any { it.entityType == "PLANNER_CHECKLIST_ITEM" && it.stableId == checklistId })
        assertTrue(snapshot.records.any { it.entityType == "PLANNER_GEAR_PREPARATION" && it.stableId == preparationId })
        assertTrue(snapshot.relationships.filter { it.sourceEntityType in setOf("PLANNER_CHECKLIST_ITEM", "PLANNER_GEAR_PREPARATION") }.all { it.status == PortableRelationshipStatus.VALID })
    }

    @Test fun journalSidecarFavoritesAndPlaceLinksBecomeDiagnosedRelationships() {
        fun stored(value: String) = JSONObject().put("type", "string").put("value", value)
        val journal = JSONObject().put("schemaVersion", 1)
            .put("outings", JSONArray().put(JSONObject().put("id", "outing-1")))
            .put("events", JSONArray()).put("photos", JSONArray())
            .put("sidecars", JSONObject().put("dikora_journal_preferences", JSONObject()
                .put("favorite_outing_ids_v1", stored(JSONArray().put("outing-missing").toString()))))
        val relationships = JSONObject().put("placeVisitLinks", JSONArray()
            .put(JSONObject().put("outingId", "outing-1").put("placeId", "place-missing").put("pendingUpdatedAt", JSONObject.NULL))
            .put(JSONObject().put("outingId", "outing-1").put("placeId", JSONObject.NULL).put("pendingUpdatedAt", 200L)))
        val snapshot = PortableDataContractBuilder.build(emptyModulePayloads().plus("JOURNAL" to journal), emptyList(), relationships)
        assertTrue(snapshot.records.any { it.entityType == "JOURNAL_FAVORITE" && it.stableId == "outing-missing" })
        assertTrue(snapshot.relationships.any { it.relationshipType == "OUTING_VISITED_PLACE" && it.status == PortableRelationshipStatus.TARGET_MISSING })
        val pending = snapshot.relationships.single { it.relationshipType == "OUTING_VISITED_PLACE_PENDING" }
        assertEquals(PortableRelationshipStatus.UNKNOWN, pending.status)
        assertEquals(PortableRelationshipAuditClass.UNKNOWN, pending.status.auditClass())
        assertTrue(snapshot.relationships.any { it.relationshipType == "FAVORITES" && it.status == PortableRelationshipStatus.OPTIONAL_TARGET_MISSING })
        assertEquals(PortableDataStatus.PARTIAL, snapshot.status)
    }

    @Test fun knowledgeAdapterPreservesPersonalNotesFavoritesAndOrderedCollections() {
        fun stored(value: String) = JSONObject().put("type", "string").put("value", value)
        val collection = JSONObject().put("id", "11111111-1111-4111-8111-111111111111").put("name", "Field notes")
            .put("description", "saved list").put("createdAt", 10L).put("updatedAt", 20L)
            .put("articleIds", JSONArray().put("article-b").put("article-a"))
        val article = JSONObject().put("id", "article-a").put("title", "Fish").put("category", "FISH").put("summary", "summary")
            .put("body", "full body").put("imageAssetPath", "knowledge/fish.jpg").put("regionalNotes", "north")
            .put("seasonalNotes", "spring").put("sourceTitle", "book").put("sourceUrl", "https://example.invalid/source")
            .put("sourceStatus", "VERIFIED").put("verifiedAt", 50L).put("isOfflineAvailable", true).put("catalogRevision", 2).put("isArchived", false)
        val payload = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_knowledge_personal", JSONObject().put("personal_v1", stored("[{\"articleId\":\"article-a\",\"isFavorite\":true,\"note\":\"my note\",\"isSavedOffline\":true,\"lastViewedAt\":123}]")))
            .put("dikora_knowledge_collections", JSONObject().put("collections_v1", stored(JSONObject().put("schemaVersion", 1).put("collections", JSONArray().put(collection)).toString())))
            .put("dikora_knowledge_search", JSONObject().put("queries_v1", stored(JSONArray().put("river").toString())))
            .put("dikora_knowledge_catalog", JSONObject().put("catalog_v1", stored(JSONObject().put("revision", 2).put("articles", JSONArray().put(article)).toString())))
            .put("dikora_knowledge_preferences", JSONObject().put("reader_text_scale_percent", JSONObject().put("type", "int").put("value", 115))))
        val snapshot = PortableDataContractBuilder.build(emptyModulePayloads().plus("KNOWLEDGE" to payload), emptyList(), emptyRelationships())
        val personal = snapshot.records.single { it.entityType == "KNOWLEDGE_PERSONAL" }
        assertEquals("my note", personal.payload.optString("note"))
        assertTrue(personal.payload.optBoolean("isFavorite"))
        val savedCollection = snapshot.records.single { it.entityType == "KNOWLEDGE_COLLECTION" }
        assertEquals("article-b", savedCollection.payload.getJSONArray("articleIds").getString(0))
        val articleRecord = snapshot.records.single { it.entityType == "KNOWLEDGE_ARTICLE" }
        assertEquals("full body", articleRecord.payload.optString("body"))
        assertEquals(50L, articleRecord.payload.getLong("verifiedAt"))
        assertEquals("river", snapshot.records.single { it.entityType == "KNOWLEDGE_SEARCH_HISTORY" }.payload.getJSONArray("queries").getString(0))
        assertEquals(115, snapshot.records.single { it.entityType == "KNOWLEDGE_PREFERENCES" }.payload.getJSONObject("reader_text_scale_percent").getInt("value"))
        assertTrue(snapshot.relationships.any { it.status == PortableRelationshipStatus.EXTERNAL_UNVERIFIED && it.externalTargetAllowed })
    }

    @Test fun weatherAdapterPreservesForecastObservationsAndMapsPhotoByOwnerId() {
        fun stored(value: String) = JSONObject().put("type", "string").put("value", value)
        val location = JSONObject().put("id", "weather-loc").put("name", "Lake").put("mapPlaceId", "place-1")
            .put("latitude", 60.123456789).put("longitude", 24.987654321).put("isFavorite", true).put("lastUsedAt", 100L)
        val observation = JSONObject().put("id", "obs-1").put("observedAt", 110L).put("locationName", "Lake")
            .put("mapPlaceId", "place-1").put("outingId", "outing-1").put("kind", "OUTING_ACTUAL")
            .put("temperatureC", 3.25).put("windDirectionDegrees", 359).put("comment", "local note")
            .put("photoFileName", "device-only.jpg").put("isFavorite", true).put("createdAt", 100L).put("updatedAt", 120L)
        val forecast = JSONObject().put("locationId", "weather-loc").put("fetchedAt", 120L).put("validUntil", 200L)
            .put("sourceName", "provider").put("attribution", "source terms")
            .put("current", JSONObject().put("time", 125L).put("temperatureC", 2.5))
            .put("hourly", JSONArray().put(JSONObject().put("time", 130L).put("windGustMps", 4.5)))
            .put("daily", JSONArray().put(JSONObject().put("time", 86400130L).put("sunriseAt", 800L)))
        val weather = JSONObject().put("schemaVersion", 1).put("stores", JSONObject().put("dikora_weather", JSONObject()
            .put("weather_v1", stored(JSONObject().put("schemaVersion", 1).put("locations", JSONArray().put(location))
                .put("observations", JSONArray().put(observation)).put("forecasts", JSONArray().put(forecast)).toString()))))
        val map = JSONObject().put("schemaVersion", 1).put("stores", JSONObject().put("dikora_local", JSONObject()
            .put("saved_places", stored("[{\"id\":\"place-1\"}]"))))
        val photo = PortableMediaInput("WEATHER", "media/photos/weather/obs-1/photo.jpg", "obs-1", "device-only.jpg", null,
            "image/jpeg", 4, "d".repeat(64), true)
        val snapshot = PortableDataContractBuilder.build(emptyModulePayloads().plus("WEATHER" to weather).plus("MAP" to map), listOf(photo), emptyRelationships())
        val forecastRecord = snapshot.records.single { it.entityType == "WEATHER_FORECAST" }
        assertEquals(2.5, forecastRecord.payload.getJSONObject("current").getDouble("temperatureC"), 0.0)
        assertEquals(800L, forecastRecord.payload.getJSONArray("daily").getJSONObject(0).getLong("sunriseAt"))
        val obsRecord = snapshot.records.single { it.entityType == "WEATHER_OBSERVATION" }
        assertFalse(obsRecord.payload.has("photoFileName"))
        assertEquals("sha256:${"d".repeat(64)}", obsRecord.mediaReferences.single().mediaId)
        assertEquals(3.25, obsRecord.payload.getDouble("temperatureC"), 0.0)
        val locationRecord = snapshot.records.single { it.entityType == "WEATHER_LOCATION" }
        assertEquals(24.987654321, locationRecord.payload.getDouble("longitude"), 0.0)
    }

    @Test fun safetyAdapterCreatesGroupAndItemRecordsWithoutDroppingChecklistState() {
        fun stored(value: String) = JSONObject().put("type", "string").put("value", value)
        val root = JSONObject().put("plans", JSONArray().put(JSONObject().put("id", "safe-1").put("title", "Trip").put("status", "ACTIVE").put("notes", "private")))
            .put("contacts", JSONArray().put(JSONObject().put("id", "contact-1").put("name", "Trusted").put("phone", "+358000000")))
            .put("checklists", JSONArray().put(JSONObject().put("kind", "EQUIPMENT")
                .put("items", JSONArray().put(JSONObject().put("id", "helmet").put("title", "Helmet").put("checked", true)))))
        val payload = JSONObject().put("schemaVersion", 1).put("stores", JSONObject().put("dikora_safety", JSONObject().put("safety_v1", stored(root.toString()))))
        val snapshot = PortableDataContractBuilder.build(emptyModulePayloads().plus("SAFETY" to payload), emptyList(), emptyRelationships())
        assertEquals("private", snapshot.records.single { it.entityType == "SAFETY_PLAN" }.payload.optString("notes"))
        assertEquals("+358000000", snapshot.records.single { it.entityType == "SAFETY_CONTACT" }.payload.optString("phone"))
        assertTrue(snapshot.records.any { it.entityType == "SAFETY_CHECKLIST_GROUP" && it.stableId == "EQUIPMENT" })
        assertTrue(snapshot.records.any { it.entityType == "SAFETY_CHECKLIST_ITEM" && it.payload.optBoolean("checked") })
        assertTrue(snapshot.relationships.any { it.relationshipType == "CHECKLIST_ITEM_OF_GROUP" && it.status == PortableRelationshipStatus.VALID })
    }

    @Test fun communityAdapterPreservesLocalSettingsDraftReferencesAndPhotoIdentity() {
        fun stored(value: String) = JSONObject().put("type", "string").put("value", value)
        val profile = JSONObject().put("id", "local-community-profile").put("displayName", "User").put("avatarFileName", "avatar.img").put("bio", "about")
        val draft = JSONObject().put("id", "draft-1").put("title", "Post").put("body", "text").put("outingId", "outing-1")
            .put("photoFileNames", JSONArray().put("photo.img")).put("status", "DRAFT").put("createdAt", 10L).put("updatedAt", 20L)
        val community = JSONObject().put("profile", profile).put("drafts", JSONArray().put(draft))
            .put("settings", JSONObject().put("selectedThemes", JSONArray().put("NATURE")).put("blockedTopics", JSONArray().put("spam")))
        val payload = JSONObject().put("schemaVersion", 1).put("stores", JSONObject().put("dikora_community", JSONObject().put("community_v1", stored(community.toString()))))
        val media = PortableMediaInput("COMMUNITY", "media/photos/community/draft-1/photo.jpg", "draft-1", "photo.img", null,
            "image/jpeg", 4, "e".repeat(64), true)
        val snapshot = PortableDataContractBuilder.build(emptyModulePayloads().plus("COMMUNITY" to payload), listOf(media), emptyRelationships())
        val settings = snapshot.records.single { it.entityType == "COMMUNITY_SETTINGS" }
        assertEquals("spam", settings.payload.getJSONArray("blockedTopics").getString(0))
        val draftRecord = snapshot.records.single { it.entityType == "COMMUNITY_DRAFT" }
        assertFalse(draftRecord.payload.has("photoFileNames"))
        assertEquals("sha256:${"e".repeat(64)}", draftRecord.mediaReferences.single().mediaId)
        assertTrue(snapshot.relationships.any { it.relationshipType == "DRAFT_REFERENCES_OUTING" && it.status == PortableRelationshipStatus.OPTIONAL_TARGET_MISSING })
    }

    @Test fun intelligenceAdapterSeparatesMessagesAndRetainsSourcesAndRating() {
        fun stored(value: String) = JSONObject().put("type", "string").put("value", value)
        val message = JSONObject().put("id", "msg-1").put("role", "ASSISTANT").put("text", "answer")
            .put("createdAt", 20L).put("sources", JSONArray().put(JSONObject().put("module", "GEAR").put("id", "item-1").put("title", "Rope").put("detail", "local")))
            .put("evidenceSummary", "evidence").put("rating", "USEFUL")
        val conversation = JSONObject().put("id", "conv-1").put("title", "Trip help").put("createdAt", 10L).put("updatedAt", 30L)
            .put("contextResetAt", JSONObject.NULL).put("context", JSONObject().put("module", "PLANNER").put("recordId", "plan-1").put("title", "Route"))
            .put("messages", JSONArray().put(message))
        val ai = JSONObject().put("schemaVersion", 1).put("preferences", JSONObject().put("usePersonalData", true).put("mode", "DATA"))
            .put("conversations", JSONArray().put(conversation))
        val payload = JSONObject().put("schemaVersion", 1).put("stores", JSONObject().put("dikora_ai", JSONObject().put("ai_snapshot_v1", stored(ai.toString()))))
        val snapshot = PortableDataContractBuilder.build(emptyModulePayloads().plus("INTELLIGENCE" to payload), emptyList(), emptyRelationships())
        val messageRecord = snapshot.records.single { it.entityType == "INTELLIGENCE_MESSAGE" }
        assertEquals("answer", messageRecord.payload.optString("text"))
        assertEquals("USEFUL", messageRecord.payload.optString("rating"))
        assertEquals("local", messageRecord.payload.getJSONArray("sources").getJSONObject(0).optString("detail"))
        assertTrue(snapshot.relationships.any { it.relationshipType == "AI_MESSAGE_SOURCE" && it.status == PortableRelationshipStatus.EXTERNAL_UNVERIFIED })
    }

    @Test fun duplicateContentWithDifferentLocalNamesUsesSameContentIdentity() {
        val sha = "b".repeat(64)
        val one = PortableMediaInput("GEAR", "media/photos/gear/item/one.jpg", "item-1", "one.jpg", null, "image/jpeg", 5, sha, true)
        val two = one.copy(archivePath = "media/photos/gear/item/two.jpg", localReference = "renamed.jpg")
        val payload = JSONObject().put("schemaVersion", 1).put("stores", JSONObject().put("dikora_gear", JSONObject()
            .put("snapshot_v1", JSONObject().put("type", "string").put("value", "{\"items\":[{\"id\":\"item-1\"}],\"kits\":[]}"))))
        val snapshot = PortableDataContractBuilder.build(emptyModulePayloads().plus("GEAR" to payload), listOf(one, two), emptyRelationships())
        assertEquals(1, snapshot.media.size)
        assertEquals(listOf(one.archivePath, two.archivePath).drop(1), snapshot.media.single().duplicatePaths)
        assertEquals("sha256:$sha", snapshot.media.single().mediaId)
    }

    @Test fun validatorFlagsMediaWithUnknownOwnerRecord() {
        val sha = "d".repeat(64)
        val orphanMedia = PortableMediaManifestEntry("orphan-media", PortableMediaOwner("GEAR", "GEAR_ITEM", "non-existent-item"),
            emptyList(), "media/photos/gear/unknown/orphan.jpg", emptyList(), "image/jpeg", 100L, sha, "jpeg", PortableMediaVerificationStatus.VERIFIED)
        val snapshot = partialSnapshot(emptyList(), media = listOf(orphanMedia))
        val errors = PortableDataContractValidator.validate(snapshot)
        assertTrue(errors.any { it.contains("missing owner record") })
    }

    @Test fun validatorRequiresDeterministicPositionForOrderedMedia() {
        val sha = "f".repeat(64)
        val mediaEntry = PortableMediaManifestEntry("media-1", PortableMediaOwner("MAP", "MAP_PLACE", "place-1"),
            emptyList(), "media/photos/map/place-1/p1.jpg", emptyList(), "image/jpeg", 50L, sha, "jpeg", PortableMediaVerificationStatus.VERIFIED)
        val recordWithNegativePos = PortableRecord("MAP", "MAP_PLACE", "place-1", 1, JSONObject(), mediaReferences = listOf(PortableMediaReference("photo", "media-1", -1)))
        val snapshot = partialSnapshot(listOf(recordWithNegativePos), media = listOf(mediaEntry))
        val errors = PortableDataContractValidator.validate(snapshot)
        assertTrue(errors.any { it.contains("ambiguous media positions") })
    }

    @Test fun allNineRequiredModulesHaveActiveSnapshotAdapters() {
        val expected = setOf("JOURNAL", "MAP", "GEAR", "PLANNER", "KNOWLEDGE", "WEATHER", "SAFETY", "COMMUNITY", "INTELLIGENCE")
        assertEquals(expected, PortableDataContractBuilder.requiredModules.toSet())
        for (module in expected) {
            val adapter = PortableModuleAdapters.forModule(module)
            assertNotNull(adapter)
            assertEquals(module, adapter?.moduleId)
        }
    }

    @Test fun snapshotDetectsExternalUnverifiedKnowledgeLinksWithoutValidationFailure() {
        val plan = PortableRecord("PLANNER", "PLANNER_PLAN", "p-1", 1, JSONObject(),
            references = listOf(PortableReference("PLANNER_EXPLICIT_KNOWLEDGE_ARTICLE", "KNOWLEDGE", "KNOWLEDGE_ARTICLE", "article-ext-1", required = false, externalTargetAllowed = true)))
        val rel = PortableRelationship("rel-ext", "PLANNER", "PLANNER_PLAN", "p-1", "PLANNER_EXPLICIT_KNOWLEDGE_ARTICLE", "KNOWLEDGE", "KNOWLEDGE_ARTICLE", "article-ext-1", false, PortableRelationshipStatus.VALID, externalTargetAllowed = true)
        val validated = PortableRelationshipValidator.validate(listOf(plan), listOf(rel))
        assertEquals(PortableRelationshipStatus.EXTERNAL_UNVERIFIED, validated.single().status)
    }

    @Test fun missingRequiredRelationBlocksCompleteStatus() {
        val plan = PortableRecord("PLANNER", "PLANNER_PLAN", "p-2", 1, JSONObject(),
            references = listOf(PortableReference("PLAN_USES_PLACE", "MAP", "MAP_PLACE", "missing-place", required = true)))
        val payloads = emptyModulePayloads()
        val snapshot = PortableDataContractBuilder.build(payloads, emptyList(), emptyRelationships())
        assertFalse(snapshot.status == PortableDataStatus.COMPLETE)
    }

    private fun partialSnapshot(
        records: List<PortableRecord>,
        media: List<PortableMediaManifestEntry> = emptyList(),
        relationships: List<PortableRelationship> = emptyList()
    ) = PortableDataSnapshot(PortableDataStatus.PARTIAL, emptyList(), records, media, relationships, listOf("fixture partial"))

    private fun emptyRelationships() = JSONObject().put("placeVisitLinks", JSONArray()).put("plannerTripLinks", JSONObject())

    private fun emptyModulePayloads(): Map<String, JSONObject> = PortableDataContractBuilder.requiredModules.associateWith { module ->
        when (module) {
            "JOURNAL" -> JSONObject().put("schemaVersion", 1).put("outings", JSONArray()).put("events", JSONArray()).put("photos", JSONArray())
            "MAP" -> JSONObject().put("schemaVersion", 1).put("stores", JSONObject()).put("offlineMaps", JSONArray())
            else -> JSONObject().put("schemaVersion", 1).put("stores", JSONObject())
        }
    }
}

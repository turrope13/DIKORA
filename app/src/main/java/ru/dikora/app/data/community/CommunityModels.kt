package ru.dikora.app.data.community

import java.util.UUID

enum class CommunityInterest(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота"), HIKING("Походы"), NATURE("Природа"), GEAR("Снаряжение")
}

/** Future access-policy vocabulary only; no local club or membership records exist in v1. */
enum class CommunityClubAccessMode(val label: String) {
    OPEN("Открытый доступ · будущая серверная функция"),
    INVITATION_ONLY("По приглашению · будущая серверная функция")
}

data class CommunityFutureClubPolicy(
    val mode: CommunityClubAccessMode,
    val invitationMustBeServerValidated: Boolean = true,
    val ownerApprovalRequired: Boolean = true
)

enum class CommunityTheme(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота"), HIKING("Походы"), NATURE("Природа и наблюдения"),
    GEAR("Снаряжение"), REGIONAL("Региональные сообщества")
}

enum class CommunityPostType(val label: String) {
    FISHING_REPORT("Отчёт о рыбалке"), HUNTING_REPORT("Отчёт об охоте"), NATURE_OBSERVATION("Наблюдение природы"),
    GEAR_REVIEW("Обзор снаряжения"), TRIP_REPORT("Поход или путешествие"), USEFUL_NOTE("Полезная заметка"),
    PHOTO_STORY("Фотография и история")
}

enum class CommunityDraftStatus(val label: String) {
    DRAFT("Черновик"), READY_FOR_PUBLICATION("Готово к публикации · локально"), PUBLISHED("Опубликовано · только после подтверждения сервера")
}

enum class CommunityVisibility(val label: String) {
    PERSONAL("Личная"), PREPARED("Подготовлена для публикации"), PUBLIC("Публичная · доступна только после подтверждения сервером")
}

enum class CommunityProfileVisibility(val label: String) {
    DEVICE_ONLY("Только на этом устройстве"), PREPARED("Локально подготовлен к будущему показу")
}

enum class CommunityPlaceDisclosure(val label: String) {
    HIDDEN("Не указывать сведения о месте"), GENERAL_REGION("Оставить только общий регион")
}

enum class CommunityReferenceKind(val label: String) {
    OUTING("Выезд JOURNAL"), MAP_PLACE("Место MAP"), GEAR_ITEM("Предмет GEAR"), GEAR_KIT("Комплект GEAR"),
    KNOWLEDGE_ARTICLE("Материал KNOWLEDGE"), WEATHER_OBSERVATION("Наблюдение WEATHER")
}

data class CommunityProfile(
    val id: String = LOCAL_PROFILE_ID,
    val displayName: String = GUEST_NAME,
    val avatarFileName: String? = null,
    val bio: String = "",
    val interests: List<CommunityInterest> = emptyList(),
    val region: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val visibility: CommunityProfileVisibility = CommunityProfileVisibility.DEVICE_ONLY
) {
    val visibleName: String
        get() = if (displayName == LEGACY_GUEST_NAME) GUEST_NAME else displayName

    val hasCustomName: Boolean
        get() = visibleName.isNotBlank() && visibleName != GUEST_NAME

    companion object {
        const val LOCAL_PROFILE_ID = "local-community-profile"
        private const val GUEST_NAME = "Гость DALVETER"
        private const val LEGACY_GUEST_NAME = "Гость DIKORA"
    }
}

data class CommunityDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val type: CommunityPostType = CommunityPostType.USEFUL_NOTE,
    val photoFileNames: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val happenedAt: Long = System.currentTimeMillis(),
    val outingId: String? = null,
    val mapPlaceId: String? = null,
    val gearItemId: String? = null,
    val gearKitId: String? = null,
    val knowledgeArticleId: String? = null,
    val weatherObservationId: String? = null,
    val region: String = "",
    val placeDisclosure: CommunityPlaceDisclosure = CommunityPlaceDisclosure.HIDDEN,
    val visibility: CommunityVisibility = CommunityVisibility.PERSONAL,
    val status: CommunityDraftStatus = CommunityDraftStatus.DRAFT,
    val photoPrivacyConfirmed: Boolean = false,
    val coordinateDisclosureConfirmed: Boolean = false,
    val serverPostId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class CommunitySettings(
    val selectedThemes: List<CommunityTheme> = emptyList(),
    val blockedTopics: List<String> = emptyList()
)

data class CommunitySnapshot(
    val profile: CommunityProfile = CommunityProfile(),
    val drafts: List<CommunityDraft> = emptyList(),
    val settings: CommunitySettings = CommunitySettings()
)

data class CommunityReference(
    val kind: CommunityReferenceKind,
    val id: String,
    val title: String,
    val detail: String = "",
    /** UI-only eligibility; never persisted into CommunityDraft or storage. */
    val canSelect: Boolean = true
)

sealed interface CommunityLoadResult {
    data class Success(val snapshot: CommunitySnapshot) : CommunityLoadResult
    data class Failure(val message: String) : CommunityLoadResult
}

sealed interface CommunityWriteResult {
    data class Saved(val snapshot: CommunitySnapshot) : CommunityWriteResult
    data class Failure(val message: String, val uncertain: Boolean = false) : CommunityWriteResult
}

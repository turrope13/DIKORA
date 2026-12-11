package ru.dikora.app.data.community

import org.junit.Assert.*
import org.junit.Test

class CommunityTextShareTest {
    @Test fun onlyAuthoredTitleAndBodyAreIncluded() {
        val draft = CommunityDraft(title = "Заголовок", body = "Описание", region = "PRIVATE_REGION",
            tags = listOf("PRIVATE_TAG"), outingId = "PRIVATE_OUTING", mapPlaceId = "PRIVATE_PLACE",
            photoFileNames = listOf("PRIVATE_PHOTO"), placeDisclosure = CommunityPlaceDisclosure.GENERAL_REGION)
        assertEquals("Заголовок\n\nОписание", communityTextShare(draft))
    }
    @Test fun emptyDraftCannotProduceShareText() {
        assertNull(communityTextShare(CommunityDraft(title = " ", body = "text")))
        assertNull(communityTextShare(CommunityDraft(title = "title")))
    }
    @Test fun coordinatesAndContactsAreFlagged() {
        val warnings = communityShareWarnings("55.1234, 37.1234; +7 900 123-45-67; person@example.org")
        assertTrue(ShareTextWarning.COORDINATES in warnings)
        assertTrue(ShareTextWarning.CONTACT in warnings)
    }
    @Test fun draftAndShareUseSameCoordinateHeuristic() {
        for (text in listOf("55.12 37.12", "+55.1234; -37.1234", "55,1234 / 37,1234")) {
            assertTrue(text, communityDraftContainsCoordinates(CommunityDraft(body = text)))
            assertTrue(text, ShareTextWarning.COORDINATES in communityShareWarnings(text))
        }
        assertFalse(communityDraftContainsCoordinates(CommunityDraft(body = "Прогулка 12.12.2026")))
    }

    @Test fun draftChecksTagsAndRegionToo() {
        assertTrue(communityDraftContainsCoordinates(CommunityDraft(tags = listOf("55.12 37.12"))))
        assertTrue(communityDraftContainsCoordinates(CommunityDraft(region = "55.12;37.12")))
    }

    @Test fun linksAreFlaggedAndOrdinaryTextIsNot() {
        assertTrue(ShareTextWarning.LINK in communityShareWarnings("https://example.org"))
        assertTrue(communityShareWarnings("Обычная прогулка по лесу").isEmpty())
    }
}

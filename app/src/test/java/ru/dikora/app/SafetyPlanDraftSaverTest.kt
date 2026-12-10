package ru.dikora.app

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.safety.SafetyPlanDraft
import ru.dikora.app.data.safety.SafetyTripType

class SafetyPlanDraftSaverTest {
    private val scope = SaverScope { true }

    @Test fun restoresAllFields() {
        val draft = SafetyPlanDraft("id", "Поездка", SafetyTripType.FISHING,
            "Озеро", 123456L, "Участники", "Контакт", "Заметки")
        val saved = with(SafetyPlanDraftSaver) { scope.save(draft) }
        assertEquals(draft, SafetyPlanDraftSaver.restore(requireNotNull(saved)))
    }

    @Test fun restoresOptionalFields() {
        val draft = SafetyPlanDraft(title = "Поездка", type = SafetyTripType.HIKE)
        val saved = with(SafetyPlanDraftSaver) { scope.save(draft) }
        assertEquals(draft, SafetyPlanDraftSaver.restore(requireNotNull(saved)))
    }

    @Test fun absentDraftIsNotSaved() {
        assertNull(with(SafetyPlanDraftSaver) { scope.save(null) })
    }

    @Test fun rejectsIncompleteState() {
        assertNull(SafetyPlanDraftSaver.restore(arrayListOf("id")))
    }

    @Test fun rejectsUnknownTripType() {
        assertNull(SafetyPlanDraftSaver.restore(arrayListOf("", "Title", "UNKNOWN", "", "", "", "", "")))
    }
}

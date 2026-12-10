package ru.dikora.app

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiModule

class AppLaunchContextSaverTest {
    private val scope = SaverScope { true }

    @Test fun fieldContextRoundTripAndInvalidSavedState() {
        val original = FieldModeReturnContext(FieldModeOrigin.PLANNER, "plan", null, "place")
        val encoded = with(FieldModeContextSaver) { scope.save(original) }
        assertEquals(original, FieldModeContextSaver.restore(requireNotNull(encoded)))
        assertNull(FieldModeContextSaver.restore(arrayListOf("PLANNER")))
        assertNull(FieldModeContextSaver.restore(arrayListOf("REMOVED", "", "", "")))
    }

    @Test fun aiContextRoundTripAndInvalidSavedState() {
        val original = AiLaunchContext(AiModule.JOURNAL, "event", "Title")
        val encoded = with(AiLaunchContextSaver) { scope.save(original) }
        assertEquals(original, AiLaunchContextSaver.restore(requireNotNull(encoded)))
        assertNull(AiLaunchContextSaver.restore(arrayListOf("JOURNAL")))
        assertNull(AiLaunchContextSaver.restore(arrayListOf("REMOVED", "id", "Title")))
        assertEquals(AiLaunchContext(), AiLaunchContextSaver.restore(arrayListOf("", "", "")))
    }
}

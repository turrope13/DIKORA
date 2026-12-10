package ru.dikora.app.data.backup

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupRestoreCommitTest {
    @Test
    fun failedCommitIsReportedAndSuccessfulCommitAddsNoWarning() {
        val warnings = mutableListOf<String>()

        editor(committed = false).commitRestoreSetting(warnings, "связи планов")
        editor(committed = true).commitRestoreSetting(warnings, "коллекции знаний")

        assertEquals(listOf("Не удалось подтвердить восстановление: связи планов."), warnings)
    }

    private fun editor(committed: Boolean): SharedPreferences.Editor {
        val type = SharedPreferences.Editor::class.java
        return type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            check(method.name == "commit")
            committed
        })!!
    }
}

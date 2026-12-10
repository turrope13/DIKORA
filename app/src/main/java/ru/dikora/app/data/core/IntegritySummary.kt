package ru.dikora.app.data.core

enum class IntegrityLevel { CHECKING, CLEAR, ATTENTION, URGENT, UNAVAILABLE, PARTIAL }

fun integrityLevel(loaded: Boolean, failed: Boolean, incomplete: Boolean, attention: Boolean, urgent: Boolean = false): IntegrityLevel = when {
    failed -> IntegrityLevel.UNAVAILABLE
    !loaded -> IntegrityLevel.CHECKING
    urgent -> IntegrityLevel.URGENT
    attention -> IntegrityLevel.ATTENTION
    incomplete -> IntegrityLevel.PARTIAL
    else -> IntegrityLevel.CLEAR
}

data class IntegritySummary(val levels: List<IntegrityLevel>) {
    val clearCount get() = levels.count { it == IntegrityLevel.CLEAR }
    val attentionCount get() = levels.count { it == IntegrityLevel.ATTENTION || it == IntegrityLevel.URGENT }
    val unknownCount get() = levels.count { it == IntegrityLevel.UNAVAILABLE || it == IntegrityLevel.PARTIAL || it == IntegrityLevel.CHECKING }
}

package ru.dikora.app.data.core

/** Reject lossy numeric conversions in persisted documents. */
object StoredNumbers {
    fun exactLong(value: Any?): Long? = when (value) {
        is Byte -> value.toLong()
        is Short -> value.toLong()
        is Int -> value.toLong()
        is Long -> value
        is Float -> exactFloating(value.toDouble())
        is Double -> exactFloating(value)
        else -> null
    }

    private fun exactFloating(value: Double): Long? {
        if (!value.isFinite() || value < -9223372036854775808.0 || value >= 9223372036854775808.0) return null
        val integer = value.toLong()
        return integer.takeIf { it.toDouble() == value }
    }

    fun exactInt(value: Any?): Int? = exactLong(value)
        ?.takeIf { it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() }?.toInt()
}

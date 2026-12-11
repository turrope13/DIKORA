package ru.dikora.app.data.search

/** Reject every occurrence of ambiguous identities, even if the duplicate would not match the query. */
internal fun <T> uniqueSearchRecords(rows: List<T>, id: (T) -> String,
    checkCancellation: () -> Unit = {}): Map<String, T> {
    val result = linkedMapOf<String, T>()
    val ambiguous = hashSetOf<String>()
    for (row in rows) {
        checkCancellation()
        val key = id(row)
        if (key.isBlank() || key in ambiguous) continue
        if (result.containsKey(key)) {
            result.remove(key)
            ambiguous.add(key)
        } else result[key] = row
    }
    return result
}

package ru.dikora.app.data.export

/** Small, restorable locator only; payloads and photo bytes are never saved in Bundle/state. */
data class LocalExportRequest(
    val module: String,
    val recordType: String,
    val recordId: String,
    val suggestedFileName: String,
    /** Used for KNOWLEDGE orphan rows, which must still exist when SAF returns. */
    val requiresStoredPersonalRow: Boolean = false
) {
    fun encode(): String = org.json.JSONObject()
        .put("module", module)
        .put("recordType", recordType)
        .put("recordId", recordId)
        .put("suggestedFileName", suggestedFileName)
        .put("requiresStoredPersonalRow", requiresStoredPersonalRow)
        .toString()

    companion object {
        fun decode(value: String): LocalExportRequest? = runCatching {
            require(value.length <= 8_192)
            val json = org.json.JSONObject(value)
            fun requiredString(key: String) = json.opt(key) as? String ?: error("Некорректный тип поля $key")
            LocalExportRequest(
                module = requiredString("module"),
                recordType = requiredString("recordType"),
                recordId = requiredString("recordId"),
                suggestedFileName = requiredString("suggestedFileName"),
                requiresStoredPersonalRow = if (!json.has("requiresStoredPersonalRow")) false else
                    json.opt("requiresStoredPersonalRow") as? Boolean ?: error("Некорректный флаг личной записи")
            ).also { request ->
                require(request.module.matches(Regex("[A-Z][A-Z0-9_]{0,31}")))
                require(request.recordType.matches(Regex("[A-Z][A-Z0-9_]{0,31}")))
                require(request.recordId.isNotBlank() && request.recordId.length <= 256)
                require(request.suggestedFileName.isNotBlank() && request.suggestedFileName.length <= 160)
            }
        }.getOrNull()
    }
}

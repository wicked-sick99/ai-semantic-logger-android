package com.practice.aisemanticlogger.core.domain.model

enum class LogTag(val raw: String) {
    NETWORK("network"),
    SYNC("sync"),
    CACHE("cache"),
    UI("ui"),
    DB("db"),
    NEURAL_ENGINE("neural_engine"),
    AUTH("auth"),
    UNKNOWN("unknown");

    companion object {
        fun fromRaw(value: String): LogTag =
            entries.firstOrNull { it.raw == value } ?: UNKNOWN
    }
}

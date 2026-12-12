package com.wavedroid.app.domain.model

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    TR("tr"),
    EN("en");

    companion object {
        fun fromString(value: String?): AppLanguage =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) || it.code.equals(value, ignoreCase = true)
            } ?: SYSTEM
    }
}

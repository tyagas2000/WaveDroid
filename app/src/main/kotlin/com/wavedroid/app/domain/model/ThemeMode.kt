package com.wavedroid.app.domain.model

enum class ThemeMode(val label: String) {
    LIGHT("Açık"),
    DARK("Koyu"),
    SYSTEM("Sistem");

    companion object {
        fun fromString(value: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DARK
    }
}

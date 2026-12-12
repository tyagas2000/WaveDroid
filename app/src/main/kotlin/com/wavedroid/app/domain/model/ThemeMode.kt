package com.wavedroid.app.domain.model

enum class ThemeMode(val label: String) {
    LIGHT("Açık"),
    DARK("Koyu"),
    SYSTEM("Sistem");

    fun localizedLabel(isEnglish: Boolean): String = if (!isEnglish) {
        label
    } else {
        when (this) {
            LIGHT -> "Light"
            DARK -> "Dark"
            SYSTEM -> "System"
        }
    }

    companion object {
        fun fromString(value: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DARK
    }
}

package com.example.i18n

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val shortBadge: String,
) {
    TURKISH("tr", "Türkçe", "TR"),
    ENGLISH("en", "English", "EN"),
    RUSSIAN("ru", "Русский", "RU");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TURKISH
    }
}

package com.example.domain

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
) {
    JAPANESE("ja", "日本語"),
    KOREAN("ko", "한국어");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: JAPANESE
        }
    }
}

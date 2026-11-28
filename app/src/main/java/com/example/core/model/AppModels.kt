package com.example.core.model

import androidx.compose.runtime.Immutable

enum class CurrencyCode(val symbol: String, val label: String) {
    RUB("₽", "RUB"),
    USD("$", "USD")
}

enum class WishlistType(val label: String, val labelEn: String = label) {
    TRAVEL("Путешествия", "Travel"),
    PURCHASE("Покупки", "Purchases"),
    EVENT("События", "Events"),
    PLACE("Места", "Places"),
    ACHIEVEMENT("Достижения", "Achievements");

    fun displayLabel(lang: String): String = if (lang == "en") labelEn else label
}

enum class ArchiveItemType(val label: String, val labelEn: String = label) {
    FOCUS("Фокус", "Focus"),
    PROJECT("Проект", "Project"),
    IDEA("Хронология", "My Timeline"),
    NOTE("База знаний", "Knowledge Base"),
    CHALLENGE("Вызов", "Challenge"),
    BOOK("Книга", "Book"),
    ACHIEVEMENT("Достижение", "Achievement");

    fun displayLabel(lang: String): String = if (lang == "en") labelEn else label
}

enum class RepeatMode {
    OFF, ONE, ALL
}

@Immutable
data class UserProfile(
    val name: String = "",
    val weightKg: String = "",
    val targetWeightKg: String = "",
    val heightCm: String = "",
    val age: String = "",
    val gender: String = "",
    val telegramChannel: String = ""
)

@Immutable
data class NotificationSettings(
    val enabled: Boolean = false,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 23,
    val quietStartMinute: Int = 0,
    val quietEndHour: Int = 7,
    val quietEndMinute: Int = 0,
    val vibrateEnabled: Boolean = true,
    val highPriorityEnabled: Boolean = true,
    val taskRemindersEnabled: Boolean = true,
    val soundUri: String? = null
)

@Immutable
data class FocusSettings(
    val dailyGoalMinutes: Int = 90,
    val stopOnMinimize: Boolean = true,
    val gradientBrightness: Float = 0.15f,
    val focusFlashBoostPercent: Int = 50,
    val doNotDisturbInFocus: Boolean = false
)

enum class AiProviderMode(val id: String, val label: String) {
    GEMINI("GEMINI", "Gemini"),
    CHATGPT("CHATGPT", "ChatGPT")
}

@Immutable
data class ArchiveTimelineItem(
    val id: String,
    val type: ArchiveItemType,
    val title: String,
    val subtitle: String,
    val timestampMillis: Long
)

object DefaultExpenseCategories {
    val defaults = listOf("Еда", "Жильё", "Карманные", "Связь", "Транспорт", "Проекты")
}

object DefaultIncomeCategories {
    val defaults = listOf("Зарплата", "Проекты", "Фриланс", "Инвестиции", "Подарки", "Прочее")
}

object DefaultHabitCategories {
    val defaults = listOf("Здоровье", "Интеллект", "Дисциплина", "Энергия", "Порядок")
}

object DefaultTimelineCategories {
    val builtIn = listOf(
        "Знакомства",
        "Переезды",
        "Достижения",
        "Важные события",
        "Личные заметки"
    )
}

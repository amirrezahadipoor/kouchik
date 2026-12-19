package ir.kuchik.core.model

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    PERSIAN("fa"),
    ENGLISH("en"),
}

data class AppSettings(
    /** Persian is the product's language; SYSTEM is an opt-in, not the default. */
    val language: AppLanguage = AppLanguage.PERSIAN,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val proMode: Boolean = false,
    val persianDigits: Boolean = true,
    val defaultPreset: String = "balanced",
    val dynamicColor: Boolean = false,
    val onboarded: Boolean = false,
    val watchEnabled: Boolean = false,
    val watchSince: Long = 0L,
)

object PresetId {
    const val HIGH = "high"
    const val BALANCED = "balanced"
    const val SMALLEST = "smallest"
    const val MESSENGER = "messenger"
    const val EMAIL = "email"
    const val WEB = "web"
}

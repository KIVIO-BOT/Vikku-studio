package com.example.core.model

enum class ProjectType(val label: String) {
    APK_MOD("APK Project"),
    KOTLIN("Kotlin"),
    JAVA("Java"),
    ANDROID_XML("Android XML"),
    WEB_BUNDLE("HTML / CSS / JS"),
    SMALI("Smali"),
    DATA_DOCS("JSON / Markdown")
}

enum class CodeLanguage(
    val displayName: String,
    val extensions: List<String>
) {
    KOTLIN("Kotlin", listOf("kt", "kts")),
    JAVA("Java", listOf("java")),
    XML("XML", listOf("xml")),
    HTML("HTML", listOf("html", "htm")),
    CSS("CSS", listOf("css")),
    JAVASCRIPT("JavaScript", listOf("js", "mjs")),
    JSON("JSON", listOf("json")),
    MARKDOWN("Markdown", listOf("md", "markdown")),
    SMALI("Smali", listOf("smali")),
    PLAIN("Text", listOf("txt", "pro", "properties", "gradle"));

    companion object {
        fun fromFileName(name: String): CodeLanguage {
            val ext = name.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { ext in it.extensions } ?: PLAIN
        }
    }
}

enum class ThemePreference(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Studio Light"),
    SYSTEM("System Default")
}

enum class AccentPreset(val label: String) {
    VIOLET_BLUE("Violet & Cobalt"),
    CYBER_CYAN("Cyber Cyan"),
    ROYAL_INDIGO("Royal Indigo")
}

enum class PetType(val displayName: String, val role: String) {
    CAT("Viki", "Cyber Cat"),
    FOX("Kitsune", "Pixel Fox"),
    BUNNY("Lumi", "Studio Bunny"),
    NONE("Hidden", "Disabled")
}

enum class PetMood(val label: String) {
    IDLE("Relaxed"),
    WALKING("Exploring"),
    SLEEPING("Napping"),
    JUMPING("Hyped"),
    HAPPY("Inspired")
}

data class StudioSettings(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val accentPreset: AccentPreset = AccentPreset.VIOLET_BLUE,
    val petType: PetType = PetType.CAT,
    val animationsEnabled: Boolean = true,
    val particlesEnabled: Boolean = true,
    val autosaveEnabled: Boolean = true,
    val showLineNumbers: Boolean = true,
    val editorFontSizeSp: Int = 13,
    val keystoreAlias: String = "vikku_dev",
    val keystoreCn: String = "VIKKU Studio Local"
)

data class StorageStats(
    val totalDeviceBytes: Long,
    val freeDeviceBytes: Long,
    val workspacesBytes: Long,
    val exportsBytes: Long,
    val cacheBytes: Long,
    val projectCount: Int
)

enum class DiagnosticSeverity {
    INFO,
    WARNING,
    ERROR,
    SUCCESS
}

data class DiagnosticMessage(
    val file: String,
    val line: Int? = null,
    val column: Int? = null,
    val severity: DiagnosticSeverity,
    val message: String
)

data class BuildReport(
    val timestamp: Long = System.currentTimeMillis(),
    val projectName: String,
    val succeeded: Boolean,
    val canProduceApk: Boolean,
    val outputPath: String? = null,
    val summary: String,
    val diagnostics: List<DiagnosticMessage> = emptyList(),
    val logs: List<String> = emptyList()
)

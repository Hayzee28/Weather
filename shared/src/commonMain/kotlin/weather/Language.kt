package weather

enum class Language(val code: String) { EN("en"), FR("fr") }

internal val Language.other get() = if (this == Language.EN) Language.FR else Language.EN

data class Bilingual(val en: String, val fr: String) {
    operator fun get(language: Language): String = when (language) {
        Language.EN -> en
        Language.FR -> fr
    }
}

package weather

import androidx.compose.runtime.*

/** Per-window only. Replacing the draft also retires callbacks from the previous picker. */
internal class PickerState {
    var draft by mutableStateOf(PickerDraft(Language.EN))
        private set

    fun reset(language: Language = Language.EN) {
        draft = PickerDraft(language)
    }
}

internal class PickerDraft(language: Language) {
    var language by mutableStateOf(language)
    var query by mutableStateOf("")
        private set
    var limit by mutableIntStateOf(PAGE)
        private set

    fun edit(text: String) {
        if (query == text) return
        query = text
        limit = PAGE
    }

    fun showMore() {
        limit += PAGE
    }

    private companion object { const val PAGE = 12 }
}

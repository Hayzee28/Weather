package weather

import androidx.compose.runtime.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** Per-window only. Replacing the draft also retires callbacks from the previous picker. */
internal class PickerState {
    var draft by mutableStateOf(PickerDraft(Language.EN))
        private set

    fun reset(language: Language = Language.EN) {
        draft = PickerDraft(language)
    }

    fun dismiss() = reset(draft.language)
}

internal class PickerDraft(language: Language) {
    var language by mutableStateOf(language)
    var field by mutableStateOf(TextFieldValue())
        private set
    val query get() = field.text
    var limit by mutableIntStateOf(PAGE)
        private set

    // Keep position and focus intent only. A new composition owns its own UI objects.
    var firstVisible = 0
    var offset = 0
    var focused = false

    fun edit(text: String) = edit(TextFieldValue(text, TextRange(text.length)))

    fun edit(value: TextFieldValue) {
        if (query != value.text) {
            limit = PAGE
            firstVisible = 0
            offset = 0
        }
        field = value
    }

    fun showMore() {
        limit += PAGE
    }

    private companion object { const val PAGE = 12 }
}

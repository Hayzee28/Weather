package weather

import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class PickerDraftTest {
    @Test fun sameWindowRetainsAnEditButANewWindowStartsEmpty() {
        val local = localWeather(null)
        val window = WeatherSession(local)
        val draft = window.picker.draft
        val initial = draft.limit
        draft.language = Language.FR
        draft.edit("saint")
        draft.showMore()
        draft.edit("saint")
        assertSame(draft, window.picker.draft)
        assertEquals(Language.FR, window.picker.draft.language)
        assertEquals("saint", window.picker.draft.query)
        assertTrue(draft.limit > initial)
        val other = WeatherSession(local).picker.draft
        assertEquals("", other.query)
        assertEquals(initial, other.limit)
        assertEquals(Language.EN, other.language)
        draft.edit("saint-jean")
        assertEquals(initial, draft.limit)
    }

    @Test fun editingInAnotherLanguageNeverRewritesTheSavedArea() = runTest {
        var record: String? = null
        var writes = 0
        val file = object : LocalFile {
            override suspend fun read() = record
            override suspend fun replace(contents: String) { writes++; record = contents }
            override suspend fun erase() = error("Unexpected erase")
        }
        val local = LocalWeather(file)
        val saved = SavedArea(Selection(SiteId("ECCC", "s0000430"), Language.EN))
        local.remember(saved)
        val original = assertNotNull(record)
        val window = WeatherSession(local)
        window.picker.reset(saved.selection.language)
        window.picker.draft.apply {
            language = Language.FR
            edit("saint")
            showMore()
        }
        assertEquals(1, writes)
        assertEquals(original, record)
        val reopened = WeatherSession(LocalWeather(file))
        assertEquals(saved, reopened.local.restore())
        assertEquals("", reopened.picker.draft.query)
        assertEquals(Language.FR, window.picker.draft.language)
    }

    @Test fun dismissalAndClearCannotResurrectDetachedCallbacks() {
        val window = WeatherSession(localWeather(null))
        val old = window.picker.draft
        old.language = Language.FR
        old.edit("saint")
        old.showMore()
        old.firstVisible = 17
        old.offset = 24
        old.focused = true
        val limit = old.limit
        old.edit(old.field.copy(selection = TextRange(2)))
        assertEquals(17, old.firstVisible)
        assertEquals(limit, old.limit)
        assertTrue(window.hasUnfinishedSearch)
        window.dismissSearch()
        old.edit("late update")
        old.firstVisible = 19
        assertFalse(window.hasUnfinishedSearch)
        val fresh = window.picker.draft
        assertEquals(Language.FR, fresh.language)
        assertFalse(fresh.focused)
        assertEquals(0, fresh.firstVisible)
        assertEquals(0, fresh.offset)
        assertTrue(fresh.limit < limit)
        fresh.edit("ottawa")
        window.picker.reset()
        fresh.focused = true
        assertFalse(window.hasUnfinishedSearch)
        assertEquals(Language.EN, window.picker.draft.language)
        assertFalse(window.picker.draft.focused)
    }
}

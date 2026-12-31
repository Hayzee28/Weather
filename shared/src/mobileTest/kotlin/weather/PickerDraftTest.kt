package weather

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
}

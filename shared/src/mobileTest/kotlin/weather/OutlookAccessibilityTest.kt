package weather

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlin.test.*

class OutlookAccessibilityTest {
    @Test fun bothLanguagesAnnounceTheStateAndExposeOnlyTheApplicableAction() {
        for (language in Language.entries) {
            var expanded = false
            fun semantics() = SemanticsConfiguration().apply {
                outlookActions(language, expanded) { expanded = !expanded }
            }
            val closed = semantics()
            assertEquals(if (language == Language.EN) "Collapsed" else "Réduit",
                closed[SemanticsProperties.StateDescription])
            assertNull(closed.getOrNull(SemanticsActions.Collapse))
            val show = closed[SemanticsActions.Expand]
            assertEquals(showOutlook[language], show.label)
            assertTrue(assertNotNull(show.action).invoke())
            assertTrue(expanded)
            val open = semantics()
            assertEquals(if (language == Language.EN) "Expanded" else "Développé",
                open[SemanticsProperties.StateDescription])
            assertNull(open.getOrNull(SemanticsActions.Expand))
            val hide = open[SemanticsActions.Collapse]
            assertEquals(hideOutlook[language], hide.label)
            assertTrue(assertNotNull(hide.action).invoke())
            assertFalse(expanded)
        }
    }
}

package weather

import kotlin.test.*

class PickerLabelsTest {
    @Test fun countFollowsExpansionAndUsesSingularForOneMatch() {
        assertEquals(Bilingual("12 of 32 areas", "12 secteurs sur 32"), Labels.areaCount(12, 32))
        assertEquals(Bilingual("32 areas", "32 secteurs"), Labels.areaCount(32, 32))
        assertEquals(Bilingual("1 area", "1 secteur"), Labels.areaCount(1, 1))
        for (language in Language.entries) {
            assertNotEquals(Labels.clearSearch[language], LocalLabels.clear[language])
        }
    }
}

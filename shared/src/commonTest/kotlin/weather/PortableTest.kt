package weather

import kotlin.test.Test
import kotlin.test.assertEquals

class PortableTest {
    @Test
    fun preservesBothLanguages() {
        val name = Bilingual("Québec City", "Québec")
        assertEquals("Québec City", name[Language.EN])
        assertEquals("Québec", name[Language.FR])
    }
}

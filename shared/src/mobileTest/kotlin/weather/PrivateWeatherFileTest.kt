package weather

import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.*

class PrivateWeatherFileTest {
    @Test fun reopenRealFileAfterReplacementAndDeletion() = runTest {
        val fs = FileSystem.SYSTEM
        val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "weather-test-${Random.nextLong()}"
        fs.createDirectory(path, mustCreate = true)
        try {
            val slot = PrivateWeatherFile(path.toString())
            assertNull(slot.read())
            slot.replace("first")
            slot.replace("Montréal · 0 °C")
            assertEquals("Montréal · 0 °C", PrivateWeatherFile(path.toString()).read())
            assertEquals(1, fs.list(path).size)
            slot.erase()
            assertTrue(fs.list(path).isEmpty())
            assertNull(PrivateWeatherFile(path.toString()).read())
        } finally {
            fs.deleteRecursively(path)
        }
    }
}

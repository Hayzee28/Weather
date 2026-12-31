package weather

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*

class AlertGeometryTest {
    private val montreal = Json.parseToJsonElement(ecccSamples.getValue("montreal-alerts.json")).jsonObject
    private val crossing = "[[-74,45],[-73,46],[-74,46],[-72.5,45],[-74,45]]"

    // Replace only the geometry. Keep the original query, feature counts, bulletin and service clock.
    private fun area(coordinates: String, type: String = "Polygon"): JsonObject {
        val notice = montreal.getValue("features").jsonArray.single().jsonObject
        val geometry = buildJsonObject {
            put("type", type)
            put("coordinates", Json.parseToJsonElement(coordinates))
        }
        return montreal.with("features", JsonArray(listOf(notice.with("geometry", geometry))))
    }

    private suspend fun read(data: JsonObject) =
        EcccReader({ data.toString() }, { captureTime }).fetchWarnings(montrealFr)

    @Test fun crossingShellCannotTurnAnOutsideRayResultIntoAnAllClear() = runTest {
        // Twice the signed area is -0.5, yet edges 1 and 3 cross. The old ray test excluded Montréal.
        assertIs<WarningStatus.Active>(read(montreal))
        assertEquals(WarningStatus.Unavailable, read(area("[$crossing]")))
    }
}

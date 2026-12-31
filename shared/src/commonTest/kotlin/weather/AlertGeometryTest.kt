package weather

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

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

    @Test fun aCrossingHoleOrLaterPolygonInvalidatesTheWholeAnswer() = runTest {
        val shell = "[[-75,44],[-72,44],[-72,47],[-75,47],[-75,44]]"
        val distantCrossing = "[[-78,45],[-77,46],[-78,46],[-76.5,45],[-78,45]]"
        assertIs<WarningStatus.Active>(read(area("[$shell]")))
        assertEquals(WarningStatus.Unavailable, read(area("[$shell,$crossing]")))
        assertEquals(WarningStatus.Unavailable, read(area("[[$shell],[$distantCrossing]]", "MultiPolygon")))
    }

    @Test fun selfTouchesAndRetracedEdgesCannotStandInForClosure() = runTest {
        for (invalid in listOf(
            "[[-74,45],[-73,45],[-73,46],[-73.5,45],[-74,46],[-74,45]]",
            "[[-74,45],[-73,45],[-73.5,45],[-73.5,46],[-74,46],[-74,45]]",
            "[[-74,45],[-73,45],[-73,46],[-74,46],[-73.5,45],[-74,45]]",
            "[[-74,45],[-73,45],[-73,45],[-73,46],[-74,46],[-74,45]]",
        )) assertEquals(WarningStatus.Unavailable, read(area("[$invalid]")), invalid)
    }

    @Test fun simpleConcaveRingsPreserveHoleAndBoundarySemantics() = runTest {
        // The first two edges share a vertex on a straight side. The ring closes normally.
        val concave = "[[-75,44],[-74,44],[-72,44],[-72,46],[-73,46],[-73,45.8],[-75,45.8],[-75,44]]"
        val hole = "[[-74,45],[-74,45.7],[-73.2,45.7],[-73.2,45],[-74,45]]"
        val edge = "[[-73.55,45],[-73.55,45.7],[-73.2,45.7],[-73.2,45],[-73.55,45]]"
        val neighbour = "[[-75,44],[-72,44],[-72,46],[-73,46],[-73,45.1],[-75,45.1],[-75,44]]"
        assertIs<WarningStatus.Active>(read(area("[$concave]")))
        assertIs<WarningStatus.NoneReported>(read(area("[$concave,$hole]")))
        assertIs<WarningStatus.Active>(read(area("[$concave,$edge]")))
        assertIs<WarningStatus.Active>(read(area("[$edge]")))
        assertIs<WarningStatus.NoneReported>(read(area("[$neighbour]")))
    }

    @Test fun invalidGeometryFailsOnlyTheWarningCheckAndCannotEraseAFreshNotice() = runTest {
        val invalid = area("[$crossing]")
        var payload = invalid
        var time = captureTime
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) payload.toString() else ecccSamples.getValue("qc-147.json")
        }, { time })
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        app.select(montrealFr)
        app.refresh()
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        assertEquals(2.0, app.states.value.latest?.forecast?.conditions?.temperatureCelsius)

        payload = montreal
        app.refresh()
        val active = assertIs<WarningStatus.Active>(app.states.value.warnings)
        time += 1.minutes
        payload = invalid
        app.refresh()
        val state = app.states.value
        assertEquals(active.copy(checkFailed = true), state.warnings)
        assertEquals(time, state.latest?.downloadedAt)
        assertFalse(state.cached)
        assertNull(state.error)

        app.ageWarnings(active.checkedAt + 10.minutes)
        assertEquals(WarningStatus.Outdated(active.checkedAt), app.states.value.warnings)
    }
}

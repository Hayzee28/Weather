package weather

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class EcccWarningsTest {
    private val montreal = sample("montreal-alerts")
    private val notice = montreal.getValue("features").jsonArray.single().jsonObject
    private val fields = notice.getValue("properties").jsonObject
    private val checked = Instant.parse("2026-12-27T15:37:49.511535Z")
    private val nextCheck = Instant.parse("2026-12-27T16:12:12Z")
    private val ottawa = Selection(SiteId("ECCC", "s0000430"), Language.EN)

    private fun sample(name: String) = Json.parseToJsonElement(ecccSamples.getValue("$name.json")).jsonObject
    private fun JsonObject.property(key: String, value: String) =
        with("properties", getValue("properties").jsonObject.with(key, JsonPrimitive(value)))

    private fun reply(vararg rows: JsonObject) = montreal.with("features", JsonArray(rows.toList()))
        .with("numberMatched", JsonPrimitive(rows.size)).with("numberReturned", JsonPrimitive(rows.size))

    private suspend fun read(data: JsonObject, selection: Selection = montrealFr, now: Instant = captureTime) =
        EcccReader({ data.toString() }, { now }).fetchWarnings(selection)

    private fun event(city: String, lang: String) = sample(city).getValue("properties").jsonObject
        .getValue("warnings").jsonArray.single().jsonObject.localized("url", lang).substringAfter('#')

    @Test
    fun originalStatementPreservesFrenchTextAndBulletinTimes() = runTest {
        val status = assertIs<WarningStatus.Active>(read(montreal))
        assertEquals(montrealFr, status.selection)
        assertEquals(checked, status.checkedAt)
        val warning = status.notices.single()
        assertEquals(event("qc-147", "fr") + "_fea1-953", warning.id)
        assertEquals("Environment and Climate Change Canada", warning.authority)
        assertEquals("secteur de l'île de Montréal", warning.affectedArea)
        assertEquals(fields.text("alert_name_fr"), warning.headline)
        assertEquals(fields.text("alert_text_fr"), warning.text)
        assertEquals(Instant.parse("2026-12-27T07:50:25.764Z"), warning.issuedAt)
        assertEquals(Instant.parse("2026-12-27T23:50:25.764Z"), warning.expiresAt)
    }

    @Test
    fun coastalWarningHasItsOwnAreaAndMatchesTheCityEvent() = runTest {
        val vancouver = Selection(SiteId("ECCC", "s0000141"), Language.EN)
        val active = assertIs<WarningStatus.Active>(read(sample("vancouver-alerts"), vancouver, nextCheck))
        val warning = active.notices.single()
        assertEquals(event("bc-74", "en") + "_fea1-3560", warning.id)
        assertEquals("coastal flooding warning", warning.headline)
        assertEquals("Coastline of Metro Vancouver incl. Vancouver and Musqueam FN", warning.affectedArea)
        assertTrue(warning.text.startsWith("This warning is in effect"))
    }

    @Test
    fun verifiedZeroIsScopedToOneFreshQuery() = runTest {
        val zero = sample("ottawa-alerts")
        val status = assertIs<WarningStatus.NoneReported>(read(zero, ottawa, nextCheck))
        assertEquals(ottawa, status.selection)
        assertEquals(WarningStatus.Unavailable, read(zero, montrealFr, nextCheck))
        assertEquals(WarningStatus.Unavailable, read(zero, ottawa, captureTime))
        assertEquals(WarningStatus.Outdated(status.checkedAt), read(zero, ottawa, nextCheck + 10.minutes))
        assertEquals(WarningStatus.Outdated(status.checkedAt), status.currentAt(status.checkedAt + 10.minutes))
        assertEquals(WarningStatus.Outdated(checked), read(montreal, now = nextCheck))
    }

    @Test
    fun missingPartialAndUnknownResultsCannotProveAbsence() = runTest {
        val next = buildJsonObject { put("rel", "next") }
        for (bad in listOf(
            JsonObject(emptyMap()), JsonObject(montreal - "features"), JsonObject(montreal - "timeStamp"),
            JsonObject(montreal - "numberMatched"), montreal.with("features", JsonArray(emptyList())),
            montreal.with("numberMatched", JsonPrimitive(7)), montreal.with("numberReturned", JsonPrimitive(0)),
            montreal.with("links", JsonArray(montreal.getValue("links").jsonArray + next)),
            reply(notice.property("status_en", "unknown")), reply(notice.property("alert_text_fr", "")),
            reply(notice.with("id", JsonPrimitive("123_fea1-999"))),
            reply(notice.property("expiration_datetime", "bad")), reply(JsonObject(notice - "geometry")),
        )) assertEquals(WarningStatus.Unavailable, read(bad))
        assertEquals(WarningStatus.Unavailable, EcccReader({ "" }, { captureTime }).fetchWarnings(montrealFr))
    }

    private val second = notice.with("id", JsonPrimitive("123_fea1-953")).property("status_en", "issued")

    @Test fun equalCheckComparesBothCompleteNoticeSetsInEitherOrder() = runTest {
        val both = reply(notice, second)
        val one = reply(notice)
        val ids = setOf(notice.text("id"), second.text("id"))
        for ((first, next) in listOf(both to one, one to both, both to reply(second, notice), both to both)) {
            var payload = first
            val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { captureTime })
            val app = WeatherController(reader.fetchForecast, reader.now, { read(payload) })
            app.select(montrealFr)
            app.refresh()
            payload = next
            app.refresh()
            val active = assertIs<WarningStatus.Active>(app.states.value.warnings)
            assertEquals(checked, active.checkedAt)
            assertEquals(2, active.notices.size)
            assertEquals(ids, active.notices.map { it.id }.toSet())
            assertEquals(first == one || next == one, active.checkFailed)
        }
    }

    @Test fun changingLanguageKeepsEqualTimeDisputesAndEveryUnexpiredNotice() = runTest {
        var payload = montreal
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) payload.toString() else ecccSamples.getValue("qc-147.json")
        }, { captureTime })
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        val english = montrealFr.copy(language = Language.EN)
        app.select(montrealFr)
        app.refresh()
        app.select(english)
        app.refresh()
        val repeated = assertIs<WarningStatus.Active>(app.states.value.warnings)
        assertFalse(repeated.checkFailed)
        assertEquals(english, repeated.selection)
        payload = reply(notice, second.property("alert_name_fr", "Deuxième avis"))
        app.refresh()
        app.select(montrealFr)
        val both = assertIs<WarningStatus.Active>(app.states.value.warnings)
        assertTrue(both.checkFailed)
        assertEquals(RequestProgress.FAILED, app.states.value.warningProgress)
        assertEquals(listOf(fields.text("alert_name_fr"), "Deuxième avis"), both.notices.map { it.headline })
        app.select(english)
        payload = reply()
        app.refresh()
        assertEquals(2, assertIs<WarningStatus.Active>(app.states.value.warnings).notices.size)
        app.ageWarnings(checked + 10.minutes)
        app.select(montrealFr)
        assertIs<WarningStatus.Outdated>(app.states.value.warnings)
    }

    @Test fun anIdenticalRefreshCanSupplyMissingWordingWithoutRenewingTheCheck() = runTest {
        val english = montrealFr.copy(language = Language.EN)
        var payload = reply(notice.property("alert_text_fr", ""))
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) payload.toString() else ecccSamples.getValue("qc-147.json")
        }, { captureTime })
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        app.select(english)
        app.refresh()
        app.select(montrealFr)
        assertEquals(english, assertIs<WarningStatus.Active>(app.states.value.warnings).selection)
        payload = montreal
        app.refresh()
        val active = assertIs<WarningStatus.Active>(app.states.value.warnings)
        assertEquals(montrealFr, active.selection)
        assertEquals(fields.text("alert_text_fr"), active.notices.single().text)
        assertFalse(active.checkFailed)
        assertEquals(checked, active.checkedAt)
        app.ageWarnings(checked + 10.minutes)
        assertIs<WarningStatus.Outdated>(app.states.value.warnings)
    }

    @Test fun equalEmptyCheckCannotExtendACancellationInEitherOrder() = runTest {
        val expiry = captureTime + 1.minutes
        val ended = reply(notice.property("status_en", "cancelled").property("expiration_datetime", expiry.toString()))
        val empty = reply()
        val limited = assertIs<WarningStatus.NoneReported>(read(ended))
        assertEquals(expiry, limited.validUntil)
        assertEquals(WarningStatus.Outdated(checked), limited.currentAt(expiry))
        assertNull(assertIs<WarningStatus.NoneReported>(read(empty)).validUntil)
        for ((first, next) in listOf(ended to empty, empty to ended)) {
            var payload = first
            val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { captureTime })
            val app = WeatherController(reader.fetchForecast, reader.now, { read(payload) })
            app.select(montrealFr)
            app.refresh()
            assertEquals(read(first), app.states.value.warnings)
            payload = next
            app.refresh()
            assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
            app.ageWarnings(expiry)
            assertFalse(app.states.value.warnings is WarningStatus.NoneReported)
        }
    }

    @Test fun conflictSurvivesAnInterveningFailureAndAClockRollbackUntilANewerCheck() = runTest {
        var time = captureTime
        val expiry = time + 1.minutes
        val short = second.property("expiration_datetime", expiry.toString())
        val both = reply(notice, short)
        var payload = both
        var online = true
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) payload.toString()
            else if (online) ecccSamples.getValue("qc-147.json") else error("Offline")
        }, { time })
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        app.select(montrealFr)
        app.refresh()
        val original = assertIs<WarningStatus.Active>(app.states.value.warnings)
        online = false
        payload = JsonObject(emptyMap())
        app.refresh()
        assertEquals(original.copy(checkFailed = true), app.states.value.warnings)
        assertTrue(app.states.value.cached)
        payload = reply(notice)
        app.refresh()
        assertEquals(original.copy(checkFailed = true), app.states.value.warnings)
        online = true
        time = expiry
        app.ageWarnings(time)
        val remaining = original.copy(notices = listOf(original.notices.first()), checkFailed = true,
            alternate = listOf(original.alternate.first()))
        assertEquals(remaining, app.states.value.warnings)
        time = captureTime
        payload = both
        app.refresh()
        assertEquals(remaining, app.states.value.warnings)
        assertFalse(app.states.value.cached)

        payload = reply(notice.property("status_en", "cancelled"), short.property("status_en", "ended"))
            .with("timeStamp", JsonPrimitive(time.toString()))
        app.refresh()
        val clear = assertIs<WarningStatus.NoneReported>(app.states.value.warnings)
        assertEquals(time, clear.checkedAt)
        assertEquals(expiry, clear.validUntil)
        payload = both
        app.refresh()
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
    }

    @Test fun aHiddenCancellationStillLimitsRepeatsAfterForecastOrWarningFailure() = runTest {
        val expiry = captureTime + 1.minutes
        val ended = reply(notice.property("status_en", "ended").property("expiration_datetime", expiry.toString()))
        var payload = ended
        var online = false
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) payload.toString()
            else if (online) ecccSamples.getValue("qc-147.json") else error("Offline")
        }, { captureTime })
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        app.select(montrealFr)
        app.refresh()
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        online = true
        for (next in listOf(JsonObject(emptyMap()), reply(), ended, reply())) {
            payload = next
            app.refresh()
            assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        }
        payload = reply().with("timeStamp", JsonPrimitive(captureTime.toString()))
        app.refresh()
        assertIs<WarningStatus.NoneReported>(app.states.value.warnings)
    }

    @Test fun sameEventInAnotherAreaAndChangesToOneBulletinAreDetected() = runTest {
        val otherArea = notice.with("id", JsonPrimitive(notice.text("id").substringBefore('_') + "_fea1-954"))
            .property("feature_id", "fea1-954")
        val original = assertIs<WarningStatus.Active>(read(montreal)).notices.single()
        for (next in listOf(otherArea, notice.property("risk_colour_fr", "rouge"), notice.property("status_en", "ended"))) {
            var payload = montreal
            val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { captureTime })
            val app = WeatherController(reader.fetchForecast, reader.now, { read(payload) })
            app.select(montrealFr)
            app.refresh()
            payload = reply(next)
            app.refresh()
            val active = assertIs<WarningStatus.Active>(app.states.value.warnings)
            assertTrue(active.checkFailed)
            assertEquals(original, active.notices.first())
            assertEquals(setOf(original.id, next.text("id")), active.notices.map { it.id }.toSet())
        }
    }

    @Test fun equalCancellationDeadlinesStillRequireMatchingEventsAndAreas() = runTest {
        val a = notice.property("status_en", "ended")
        val b = second.property("status_en", "cancelled")
        var payload = reply(a, b)
        val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { captureTime })
        val app = WeatherController(reader.fetchForecast, reader.now, { read(payload) })
        app.select(montrealFr)
        app.refresh()
        val clear = assertIs<WarningStatus.NoneReported>(app.states.value.warnings)
        payload = reply(b, a)
        app.refresh()
        assertEquals(clear, app.states.value.warnings)
        payload = reply(a)
        app.refresh()
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
    }

    @Test fun aFailureAtExpiryCannotRestoreOneNoticeAfterClockRollback() = runTest {
        var time = captureTime
        val expiry = time + 1.minutes
        val both = reply(notice, second.property("expiration_datetime", expiry.toString()))
        var fail = false
        val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { time })
        val app = WeatherController(reader.fetchForecast, reader.now, {
            if (fail) {
                time = expiry
                WarningStatus.Unavailable
            } else read(both, now = time)
        })
        app.select(montrealFr)
        app.refresh()
        assertEquals(2, assertIs<WarningStatus.Active>(app.states.value.warnings).notices.size)
        fail = true
        app.refresh()
        val remaining = assertIs<WarningStatus.Active>(app.states.value.warnings)
        assertEquals(notice.text("id"), remaining.notices.single().id)
        assertTrue(remaining.checkFailed)
        time = captureTime
        fail = false
        app.refresh()
        assertEquals(remaining.copy(checkFailed = false), app.states.value.warnings)
    }

    @Test fun futureCheckWithExpiredCancellationCannotBlockValidWarnings() = runTest {
        var payload = reply(notice.property("status_en", "ended")
            .property("expiration_datetime", (captureTime - 1.minutes).toString()))
            .with("timeStamp", JsonPrimitive(nextCheck.toString()))
        val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { captureTime })
        val app = WeatherController(reader.fetchForecast, reader.now, { read(payload) })
        app.select(montrealFr)
        app.refresh()
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        payload = montreal
        app.refresh()
        assertEquals(read(montreal), app.states.value.warnings)
    }

    @Test fun conflictEvidenceIsSessionOnlyAndClearedWithTheSelection() = runTest {
        val file = MemoryFile()
        var payload = reply(notice, second)
        val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { captureTime })
        fun controller() = WeatherController(reader.fetchForecast, reader.now, { read(payload) },
            local = LocalWeather(file))

        val app = controller()
        app.select(montrealFr)
        app.refresh()
        payload = montreal
        app.refresh()
        assertTrue(assertIs<WarningStatus.Active>(app.states.value.warnings).checkFailed)
        app.remember()
        val stored = assertNotNull(file.contents)
        for (value in listOf(notice.text("id"), second.text("id"), checked.toString(), "checkFailed", "cancellations")) {
            assertFalse(value in stored)
        }
        val cold = controller()
        cold.restore()
        assertTrue(cold.states.value.cached)
        assertEquals(WarningStatus.Unavailable, cold.states.value.warnings)
        cold.refresh()
        assertEquals(read(montreal), cold.states.value.warnings)

        app.clear()
        assertNull(file.contents)
        assertEquals(WeatherState(), app.states.value)
        app.select(montrealFr)
        app.refresh()
        assertEquals(read(montreal), app.states.value.warnings)
        payload = reply(notice, second)
        app.refresh()
        assertTrue(assertIs<WarningStatus.Active>(app.states.value.warnings).checkFailed)
        app.select(null)
        app.select(montrealFr)
        app.refresh()
        assertEquals(read(payload), app.states.value.warnings)
    }

    @Test
    fun overlappingEventsSurviveReorderingAndTargetedCancellation() = runTest {
        val ended = notice.property("publication_datetime", "2026-12-27T15:00:00Z").property("status_en", "ended")
        assertEquals(2, assertIs<WarningStatus.Active>(read(reply(notice, second))).notices.size)
        for (rows in listOf(reply(ended, second, notice), reply(notice, second, ended))) {
            assertEquals("123_fea1-953", assertIs<WarningStatus.Active>(read(rows)).notices.single().id)
        }
        assertIs<WarningStatus.NoneReported>(read(reply(ended)))
        assertIs<WarningStatus.NoneReported>(read(reply(notice, ended.property("status_en", "cancelled"))))
    }

    @Test
    fun expiredBulletinsCannotBecomeAnAllClear() = runTest {
        val expiry = "2026-12-27T15:38:00Z"
        val short = notice.property("expiration_datetime", expiry)
        val active = assertIs<WarningStatus.Active>(read(reply(short)))
        assertEquals(WarningStatus.Outdated(checked), active.currentAt(Instant.parse(expiry)))
        assertEquals(WarningStatus.Outdated(checked), read(reply(short), now = Instant.parse(expiry)))
        assertEquals(WarningStatus.Outdated(checked), read(reply(short.property("status_en", "ended")), now = Instant.parse(expiry)))
        val long = notice.with("id", JsonPrimitive("123_fea1-953"))
        val mixed = assertIs<WarningStatus.Active>(read(reply(short, long), now = Instant.parse(expiry)))
        assertEquals("123_fea1-953", mixed.notices.single().id)
    }

    @Test
    fun geometryExcludesNeighboursAndHolesAndChecksEveryPolygon() = runTest {
        val outside = "[[-74,45],[-73,45],[-73,45.3],[-74,45]]"
        val around = "[[-74,45],[-73,45],[-73,46],[-74,46],[-74,45]]"
        val hole = "[[-73.6,45.5],[-73.6,45.6],[-73.5,45.6],[-73.5,45.5],[-73.6,45.5]]"
        val crossing = "[[-73.3,45.4],[-76,45.4],[-76,45.8],[-73.3,45.8],[-73.3,45.4]]"
        val detached = "[[-76,45],[-75,45],[-76,46],[-76,45]]"
        fun area(coords: String, kind: String = "Polygon") = notice.with("geometry", buildJsonObject {
            put("type", kind)
            put("coordinates", Json.parseToJsonElement(coords))
        })
        assertIs<WarningStatus.NoneReported>(read(reply(area("[$outside]"))))
        assertIs<WarningStatus.NoneReported>(read(reply(area("[$around,$hole]"))))
        for (invalid in listOf(crossing, detached)) {
            assertEquals(WarningStatus.Unavailable, read(reply(area("[$around,$invalid]"))))
            assertEquals(WarningStatus.Unavailable, read(reply(area("[[$around],[$around,$invalid]]", "MultiPolygon"))))
        }
        assertEquals(WarningStatus.Unavailable, read(reply(notice.property("province", "ON"))))
        assertIs<WarningStatus.Active>(read(reply(area("[[$outside],[$around]]", "MultiPolygon"))))
        assertIs<WarningStatus.Active>(read(reply(area("[[[-73.55,45],[-73,46],[-73.55,46],[-73.55,45]]]"))))
        for (bad in listOf("[]", "[[]]", "[[[0,0],[1,0],[1,1],[1,2]]]", "[[[0,0],[1,0],[1,1],[0,0],[181,0],[0,0]]]")) {
            assertEquals(WarningStatus.Unavailable, read(reply(area(bad))))
        }
    }

    @Test
    fun warningFailureLeavesForecastUsable() = runTest {
        val requests = mutableListOf<RequestDetails>()
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) throw WeatherRequestException(WeatherError.TIMEOUT)
            ecccSamples.getValue("qc-147.json")
        }, { captureTime }, { requests.add(it) })
        val report = reader.fetchForecast(montrealFr).getOrThrow()
        val state = WeatherState(montrealFr, Download(report, captureTime), warnings = reader.fetchWarnings(montrealFr))
        assertEquals(WarningStatus.Unavailable, state.warnings)
        assertEquals(2.0, state.latest?.forecast?.conditions?.temperatureCelsius)
        assertEquals(listOf(Purpose.FORECAST, Purpose.WARNINGS), requests.map { it.purpose })
    }

    @Test fun newerWarningAndCancellationWinInEitherCompletionOrder() = runTest {
        for (alertsFirst in listOf(false, true)) {
            var response = montreal
            val reader = EcccReader({ url ->
                if ("weather-alerts" in url) response.toString() else ecccSamples.getValue("qc-147.json")
            }, { captureTime })
            val app = WeatherController({
                if (alertsFirst) kotlinx.coroutines.yield()
                reader.fetchForecast(it)
            }, reader.now, reader.fetchWarnings)
            app.select(montrealFr)
            app.refresh()
            val original = assertIs<WarningStatus.Active>(app.states.value.warnings)
            response = reply().with("timeStamp", JsonPrimitive((captureTime - 8.minutes).toString()))
            app.refresh()
            assertEquals(original.copy(checkFailed = true), app.states.value.warnings)
            response = reply(notice.property("status_en", "cancelled"))
                .with("timeStamp", JsonPrimitive(captureTime.toString()))
            app.refresh()
            assertIs<WarningStatus.NoneReported>(app.states.value.warnings)
            response = montreal
            app.refresh()
            assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        }
    }

    @Test fun newerCityEventBlocksAnOlderEmptyResultEvenOnFirstRefresh() = runTest {
        val city = sample("qc-147")
        val newer = city.with("properties", city.getValue("properties").jsonObject
            .with("lastUpdated", JsonPrimitive(captureTime.toString())))
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) reply().toString() else newer.toString()
        }, { captureTime })
        val file = MemoryFile()
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings, local = LocalWeather(file))
        app.select(montrealFr)
        app.refresh()
        val report = reader.fetchForecast(montrealFr).getOrThrow()
        assertTrue(assertNotNull(app.states.value.latest).forecast.warningHints.isEmpty())
        assertEquals(notice.text("id").substringBefore('_'), report.warningHints.single().event)
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        app.remember()
        assertFalse(file.contents!!.contains(event("qc-147", "fr")))
    }

    @Test fun aNewerHintInOnlyOneLanguageBlocksAnEmptyClaimInBoth() = runTest {
        val city = sample("qc-147")
        val data = city.getValue("properties").jsonObject
        val row = data.getValue("warnings").jsonArray.single().jsonObject
        val url = JsonObject(row.getValue("url").jsonObject - "fr")
        val newer = city.with("properties", data.with("lastUpdated", JsonPrimitive(captureTime.toString()))
            .with("warnings", JsonArray(listOf(row.with("url", url)))))
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) reply().toString() else newer.toString()
        }, { captureTime })
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        app.select(montrealFr)
        app.refresh()
        assertNotNull(app.states.value.otherLanguage)
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        app.select(montrealFr.copy(language = Language.EN))
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
    }

    @Test fun negativeEvidenceExpiresOnScreenAndCannotReviveOnRollback() = runTest {
        val expiry = captureTime + 1.minutes
        for (status in listOf("ended", "cancelled")) {
            val response = reply(notice.property("status_en", status)
                .property("expiration_datetime", expiry.toString()))
            val reader = EcccReader({ ecccSamples.getValue("qc-147.json") }, { captureTime })
            val app = WeatherController(reader.fetchForecast, reader.now, { read(response) })
            app.select(montrealFr)
            app.refresh()
            for (time in listOf(Instant.fromEpochMilliseconds(expiry.toEpochMilliseconds() - 1),
                expiry, expiry + 1.minutes)) {
                app.ageWarnings(time)
                assertEquals(read(response, now = time), app.states.value.warnings)
            }
            app.ageWarnings(captureTime)
            assertEquals(WarningStatus.Outdated(checked), app.states.value.warnings)
            app.refresh()
            assertFalse(app.states.value.warnings is WarningStatus.NoneReported)
        }
        val empty = read(reply())
        assertIs<WarningStatus.NoneReported>(empty.currentAt(checked + 9.minutes))
        assertIs<WarningStatus.Outdated>(empty.currentAt(checked + 10.minutes))
    }

    @Test fun riskComesOnlyFromTheLocalizedProviderField() = runTest {
        for ((language, expected) in listOf(Language.EN to "yellow", Language.FR to "jaune")) {
            val choice = Selection(SiteId("ECCC", "s0000141"), language)
            val coastal = read(sample("vancouver-alerts"), choice, nextCheck)
            assertEquals(expected, assertIs<WarningStatus.Active>(coastal).notices.single().riskLevel)
        }
        val unknown = reply(notice.property("risk_colour_fr", "future"))
        val statement = assertIs<WarningStatus.Active>(read(montreal)).notices.single()
        assertNull(statement.riskLevel)
        assertEquals(statement, assertIs<WarningStatus.Active>(read(unknown)).notices.single())
    }

    @Test fun newerCancellationRetiresTheAlertEvenWhenForecastFails() = runTest {
        var payload = montreal
        var available = true
        val reader = EcccReader({ url ->
            if ("weather-alerts" in url) payload.toString()
            else if (available) ecccSamples.getValue("qc-147.json") else error("Offline")
        }, { captureTime })
        val app = WeatherController(reader.fetchForecast, reader.now, reader.fetchWarnings)
        app.select(montrealFr)
        app.refresh()
        assertIs<WarningStatus.Active>(app.states.value.warnings)
        available = false
        payload = reply(notice.property("status_en", "cancelled"))
            .with("timeStamp", JsonPrimitive(captureTime.toString()))
        app.refresh()
        assertTrue(app.states.value.cached)
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
        payload = montreal
        available = true
        app.refresh()
        assertEquals(WarningStatus.Unavailable, app.states.value.warnings)
    }

    @Test fun simultaneousNoticesKeepSeparateRiskLevelsAndCancelIndependently() = runTest {
        val warning = notice.property("risk_colour_fr", "orange")
        val other = notice.with("id", JsonPrimitive("321_fea1-953")).property("risk_colour_fr", "rouge")
        val active = assertIs<WarningStatus.Active>(read(reply(warning, other)))
        assertEquals(setOf("orange", "rouge"), active.notices.map { it.riskLevel }.toSet())
        val cancelled = other.property("status_en", "cancelled").property("publication_datetime", "2026-12-27T15:01:00Z")
        val left = assertIs<WarningStatus.Active>(read(reply(cancelled, other, warning)))
        assertEquals("orange", left.notices.single().riskLevel)
    }
}

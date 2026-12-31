package weather

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes

class RecoveryTest {
    private val file = MemoryFile()
    private val device = TestDevice()
    private val on = Samples.ontarioForecast
    private fun controller(fetch: FetchForecast = device.reader(on)) =
        WeatherController(fetch, device.clock, local = LocalWeather(file))

    @Test fun failuresLeaveTheLastGoodDownloadAndRetryCanReplaceIt() = runTest {
        var reply = Result.success(on)
        val app = controller { reply }
        app.select(on.selection)
        app.remember()
        app.refresh()
        val original = file.contents
        for (error in listOf(WeatherError.OFFLINE, WeatherError.TIMEOUT, WeatherError.PROVIDER,
            WeatherError.INVALID_RESPONSE)) {
            device.now += 1.minutes
            reply = Result.failure(WeatherRequestException(error))
            app.refresh()
            val failed = app.states.value
            assertEquals(error, failed.error)
            assertFalse(failed.loading)
            assertEquals(Download(on, Samples.downloaded), failed.latest)
            assertEquals(original, file.contents)
            assertNotEquals(error.message()[Language.EN], error.message()[Language.FR])
        }
        device.now += 1.minutes
        reply = Result.success(on.copy(conditions = Conditions(null, null, null)))
        app.refresh()
        assertNull(app.states.value.error)
        assertFalse(app.states.value.cached)
        val cold = controller().apply { restore() }.states.value
        assertEquals(Download(reply.getOrThrow(), device.now), cold.latest)
        assertNull(cold.latest?.forecast?.conditions?.reading(Language.EN))
    }

    @Test fun incompleteReaderReplyCannotOverwriteRecordedEcccForecast() = runTest {
        var body = ecccSamples.getValue("qc-147.json")
        val reader = EcccReader({ body }, device.clock)
        val app = controller(reader.fetchForecast)
        app.select(montrealFr)
        app.refresh()
        app.remember()
        val latest = assertNotNull(app.states.value.latest)
        body = body.take(body.length / 2)
        device.now += 5.minutes
        app.refresh()
        assertEquals(WeatherError.INVALID_RESPONSE, app.states.value.error)
        assertEquals(latest, controller().apply { restore() }.states.value.latest)
    }

    @Test fun corruptFilesCannotRedirectARequestOrBecomeInventedWeather() = runTest {
        controller().apply { select(on.selection); refresh(); remember() }
        val original = file.contents!!
        for (broken in listOf("{", "null", "[]", original.replace("\"version\":1", "\"version\":7"),
            original.replace(on.selection.site.code, "sBAD"))) {
            file.contents = broken
            val app = controller()
            app.restore()
            assertEquals(StorageProblem.CORRUPT, app.local!!.state.value.problem)
            assertNull(app.states.value.selection)
            assertNull(app.states.value.latest)
            app.select(on.selection)
            app.refresh()
            app.remember()
            assertNull(app.local!!.state.value.problem)
            assertEquals(original, file.contents)
        }
    }

    @Test fun damagedReportPreservesOnlyTheVerifiedSavedChoice() = runTest {
        controller().apply { select(on.selection); refresh(); remember() }
        val original = file.contents!!
        for (bad in listOf(original.replace("Tonight", ""), original.replace(Samples.downloaded.toString(), "invalid"),
            original.replaceRange(original.lastIndexOf(on.selection.site.code), original.lastIndexOf(on.selection.site.code) + on.selection.site.code.length, "sBAD"))) {
            file.contents = bad
            val app = controller()
            app.restore()
            assertEquals(StorageProblem.CORRUPT, app.local!!.state.value.problem)
            assertEquals(on.selection, app.states.value.selection)
            assertNull(app.states.value.latest)
            app.refresh()
            assertNull(app.local!!.state.value.problem)
            assertEquals(original, file.contents)
        }
    }

    @Test fun retryAReadFailureAndKeepANewerChoice() = runTest {
        controller().apply { select(on.selection); remember() }
        file.failRead = true
        val app = controller()
        app.restore()
        assertEquals(StorageProblem.READ, app.local!!.state.value.problem)
        app.select(Samples.novaScotiaForecast.selection)
        file.failRead = false
        app.restore()
        assertEquals(Samples.novaScotiaForecast.selection, app.states.value.selection)
        assertEquals(on.selection, app.local!!.state.value.area?.selection)
    }

    @Test fun readRetryRestoresMatchingAreaWithoutOverwritingALiveDownload() = runTest {
        controller().apply { select(on.selection); refresh(); remember() }
        val writes = file.writes
        for (live in listOf(false, true)) {
            val app = controller()
            file.failRead = true
            app.restore()
            app.select(on.selection)
            if (live) {
                device.now += 1.minutes
                app.refresh()
            }
            file.failRead = false
            val requests = device.requests.size
            app.restore()
            assertEquals(if (live) device.now else Samples.downloaded, app.states.value.latest?.downloadedAt)
            assertEquals(!live, app.states.value.cached)
            assertEquals(requests, device.requests.size)
            assertEquals(writes, file.writes)
            assertNull(app.local!!.state.value.problem)
        }
    }

    @Test fun twoValidSiteIdsCannotChooseACityForTheUser() = runTest {
        controller().apply { select(on.selection); refresh(); remember() }
        file.contents = file.contents!!.replaceFirst(on.selection.site.code, montrealFr.site.code)
        val requests = device.requests.size
        val app = controller()
        app.restore()
        assertEquals(StorageProblem.CORRUPT, app.local!!.state.value.problem)
        assertNull(app.states.value.selection)
        assertNull(app.states.value.latest)
        assertEquals(requests, device.requests.size)
        app.select(on.selection)
        app.remember()
        assertEquals(on.selection, controller().apply { restore() }.states.value.selection)
    }

    @Test fun invalidAtReceiptDropsOnlyReportWhileAnAgedValidCacheSurvives() = runTest {
        val issued = assertNotNull(on.issuedAt)
        for (forecast in listOf(on.copy(issuedAt = null), on.copy(issuedAt = issued - 1440.minutes),
            on.copy(periods = listOf(ForecastPeriod("Tuesday", "Future"))))) {
            LocalWeather(file).remember(SavedArea(on.selection, Download(forecast, Samples.downloaded)))
            val app = controller()
            app.restore()
            assertEquals(StorageProblem.CORRUPT, app.local!!.state.value.problem)
            assertEquals(on.selection, app.states.value.selection)
            assertNull(app.states.value.latest)
        }
        val valid = Download(on.copy(issuedAt = Samples.downloaded + 29.minutes), Samples.downloaded)
        LocalWeather(file).remember(SavedArea(on.selection, valid))
        device.now += (8 * 1440).minutes
        val cold = controller().apply { restore() }
        assertTrue(cold.states.value.cached)
        assertEquals(valid, cold.states.value.latest)
        assertNull(cold.local!!.state.value.problem)
        assertTrue(device.requests.isEmpty())
    }

    @Test fun failedReadAndFailedEraseProtectUnknownRecordUntilExplicitRecovery() = runTest {
        controller().apply { select(on.selection); remember() }
        val original = file.contents
        val other = Samples.novaScotiaForecast
        val app = controller(device.reader(other))
        file.failRead = true
        app.restore()
        app.select(other.selection)
        app.refresh()
        assertEquals(other, app.states.value.latest?.forecast)
        app.remember()
        app.local!!.remember(SavedArea(other.selection))
        assertEquals(original, file.contents)
        assertFalse(app.local.state.value.canSave)
        file.failRead = false
        app.restore()
        assertEquals(on.selection, app.local.state.value.area?.selection)
        assertEquals(original, file.contents)
        app.remember()
        assertEquals(other.selection, app.local.state.value.area?.selection)
        file.failErase = true
        app.clear()
        app.select(on.selection)
        app.remember()
        assertEquals(2, file.writes)
        file.failErase = false
        app.clear()
        app.select(on.selection)
        app.remember()
        assertEquals(3, file.writes)
    }

    @Test fun retryInFlightCannotReinterpretASaveOrReviveAnOldChoice() = runTest {
        for (change in listOf("city", "language", "save", "erase", "download")) {
            val disk = MemoryFile()
            val original = SavedArea(on.selection, Download(on, Samples.downloaded))
            LocalWeather(disk).remember(original)
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            var fail = true
            val delayed = object : LocalFile by disk {
                override suspend fun read(): String? {
                    check(!fail)
                    started.complete(Unit)
                    release.await()
                    return disk.read()
                }
            }
            val local = LocalWeather(delayed)
            val app = WeatherController(device.reader(on), device.clock, local = local)
            app.restore()
            app.select(on.selection)
            fail = false
            val retry = launch { app.restore() }
            started.await()
            val action = launch {
                when (change) {
                    "city" -> app.select(montrealFr)
                    "language" -> app.select(on.selection.copy(language = Language.FR))
                    "save" -> {
                        app.select(montrealFr)
                        app.remember()
                    }
                    "erase" -> app.clear()
                    "download" -> {
                        device.now += 1.minutes
                        app.refresh()
                    }
                }
            }
            kotlinx.coroutines.yield()
            release.complete(Unit)
            retry.join()
            action.join()
            when (change) {
                "erase" -> {
                    assertNull(disk.contents)
                    assertEquals(WeatherState(), app.states.value)
                }
                "download" -> {
                    assertEquals(device.now, app.states.value.latest?.downloadedAt)
                    assertFalse(app.states.value.cached)
                    assertEquals(original, LocalWeather(disk).restore())
                    assertEquals(1, disk.writes)
                    assertNotNull(local.state.value.saveOffer(app.states.value))
                }
                else -> {
                    assertNull(app.states.value.latest)
                    assertEquals(original, LocalWeather(disk).restore())
                    assertEquals(1, disk.writes)
                }
            }
        }
    }

    @Test fun ambiguousIdentityRequiresPickingAgainInBothLanguages() = runTest {
        for (language in Language.entries) {
            val choice = on.selection.copy(language = language)
            val valid = if (language == Language.EN) on else on.copy(selection = choice,
                periods = listOf(ForecastPeriod("Ce soir et cette nuit", "Prévisions")))
            LocalWeather(file).remember(SavedArea(choice, Download(valid, Samples.downloaded)))
            val raw = file.contents!!
            file.contents = raw.replaceFirst(on.selection.site.code, montrealFr.site.code)
            val ambiguous = controller().apply { restore() }
            assertNull(ambiguous.states.value.selection)
            assertTrue(StorageProblem.CORRUPT.message()[language].isNotEmpty())
            file.contents = raw.replaceFirst("\"language\":\"$language\"",
                "\"language\":\"${if (language == Language.EN) Language.FR else Language.EN}\"")
            val mismatch = controller().apply { restore() }
            assertNotEquals(choice.language, mismatch.states.value.selection?.language)
            assertEquals(choice.site, mismatch.states.value.selection?.site)
            assertNull(mismatch.states.value.latest)
            assertEquals(StorageProblem.CORRUPT, mismatch.local!!.state.value.problem)
        }
        assertTrue(device.requests.isEmpty())
    }
}

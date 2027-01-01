package weather

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Keep the same screen mounted through changes. Detached text cannot satisfy a later assertion. */
internal class WarningMeasurements : WarningLayoutCheck {
    private class Control(val request: FocusRequester, val toggle: () -> Unit)
    private val buttons = mutableMapOf<String, Control>()
    private var focused: String? = null
    private val rows = mutableMapOf<LayoutCoordinates, String>()
    private val forecast = BringIntoViewRequester()

    override fun reading(value: String): Modifier {
        val anchor = if (value == Labels.forecast.en || value == Labels.forecast.fr)
            Modifier.bringIntoViewRequester(forecast) else Modifier
        return anchor.onGloballyPositioned { rows[it] = value }
    }

    @Composable
    override fun disclosure(id: String, toggle: () -> Unit): Modifier {
        val request = remember { FocusRequester() }
        SideEffect { buttons[id] = Control(request, toggle) }
        DisposableEffect(id) { onDispose { buttons.remove(id) } }
        return Modifier.focusRequester(request).onFocusChanged {
            if (it.isFocused) focused = id else if (focused == id) focused = null
        }
    }

    private fun matches(value: String) = rows.filter { (row, text) -> row.isAttached && value == text }.keys
    private fun top(value: String) = checkNotNull(matches(value).minOfOrNull { it.positionInRoot().y }) {
        "Missing warning layout text: ${value.take(48)}"
    }

    suspend fun settle() {
        repeat(3) { withFrameNanos { } }
    }

    suspend fun openOriginal(state: WeatherState) {
        val active = state.warnings as? WarningStatus.Active ?: return
        val notice = active.notices.single()
        check(matches(notice.text).isEmpty() && matches(Labels.showText[active.selection.language]).isNotEmpty())
        buttons.getValue(notice.id).toggle()
        settle()
        check(matches(notice.text).isNotEmpty())
    }

    suspend fun toggle(notice: Warning) {
        val button = buttons.getValue(notice.id)
        button.request.requestFocus()
        settle()
        check(focused == notice.id) { "Cannot focus ${notice.id}" }
        button.toggle()
        settle()
        check(focused == notice.id) { "Disclosure lost focus on toggle" }
    }

    fun bodies(vararg expected: Pair<Warning, Boolean>) {
        for ((notice, visible) in expected) {
            check(matches(notice.text).isNotEmpty() == visible) { "Incorrect disclosure for ${notice.id}" }
        }
    }

    fun summaries(place: Place, lang: Language, licence: String, notices: List<Warning>) {
        check(buttons.keys == notices.map { it.id }.toSet())
        val limit = minOf(top(licence), top(Labels.forecast[lang]),
            notices.filter { matches(it.text).isNotEmpty() }.minOfOrNull { top(it.text) } ?: Float.MAX_VALUE)
        var prior = top(place.label(lang))
        for (item in notices) {
            val expiry = "${Labels.expires[lang]}  ${place.localStamp(checkNotNull(item.expiresAt))}"
            val risk = "${Labels.risk[lang]} · ${item.riskLevel}"
            for (value in listOf(item.headline, risk, item.affectedArea, expiry)) {
                val y = top(value)
                check(y > prior && y < limit) { "Warning summary out of order at $value" }
                prior = y
            }
        }
    }

    suspend fun reachForecast(language: Language) {
        forecast.bringIntoView()
        settle()
        check(matches(Labels.forecast[language]).any { it.boundsInWindow().height > 0f }) {
            "Forecast is unreachable"
        }
    }

    fun areaVisible(place: Place, language: Language) {
        check(matches(place.label(language)).any { it.boundsInWindow().height > 0f }) {
            "New alert did not return the reader to the area summary"
        }
    }

    fun expired(language: Language) {
        check(buttons.isEmpty() && matches(Labels.oldAlerts[language]).isNotEmpty())
    }
}

internal suspend fun exerciseBulletins(sample: WeatherState, render: suspend (WeatherController) -> WarningMeasurements) {
    val report = checkNotNull(sample.latest)
    val active = sample.warnings as WarningStatus.Active
    val lang = active.selection.language
    val place = checkNotNull(canadianCatalogue.select(active.selection.site))
    val licence = checkNotNull(report.forecast.credit.licenceFor(lang))
    var time = report.downloadedAt
    val first = active.notices.single()
    val second = first.copy(
        id = "123_fea1-3560", headline = Bilingual("Test warning", "Alerte de test")[lang],
        affectedArea = Bilingual("North shore", "Rive nord")[lang],
        riskLevel = "orange", expiresAt = time + 4.minutes,
        text = Bilingual("Second test bulletin.", "Deuxième bulletin de test.")[lang],
    )
    var reply = active
    val app = WeatherController({ Result.success(report.forecast) }, { time }, { reply },
        local = LocalWeather(DisplayFile()))
    app.select(active.selection)
    app.refresh()
    val ui = render(app)
    suspend fun refresh(vararg notices: Warning) {
        time += 1.seconds
        reply = active.copy(checkedAt = time, notices = notices.toList())
        app.refresh()
        ui.settle()
        ui.summaries(place, lang, licence, notices.toList())
    }

    ui.toggle(first)
    ui.bodies(first to true)
    ui.reachForecast(lang)
    refresh(first, second)
    ui.areaVisible(place, lang)
    ui.bodies(first to true, second to false)
    ui.toggle(second)
    ui.bodies(first to true, second to true)
    ui.toggle(first)
    ui.bodies(first to false, second to true)
    refresh(second, first)
    ui.bodies(first to false, second to true)
    ui.toggle(first)
    ui.bodies(first to true, second to true)
    val reissued = first.copy(issuedAt = time)
    refresh(second, reissued)
    ui.bodies(reissued to false, second to true)
    refresh(second)
    ui.bodies(first to false, second to true)
    time = checkNotNull(second.expiresAt)
    app.ageWarnings(time)
    ui.settle()
    ui.expired(lang)
    ui.bodies(first to false, second to false)
    ui.reachForecast(lang)
}

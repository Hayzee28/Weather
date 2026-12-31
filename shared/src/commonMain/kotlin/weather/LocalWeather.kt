package weather

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import kotlin.time.Instant

/** One application-private slot. Null means nothing has been saved. */
internal interface LocalFile {
    suspend fun read(): String?
    suspend fun replace(contents: String)
    suspend fun erase()
}

@Serializable
private data class StoredWeather(val version: Int, val area: SavedArea)

internal enum class StorageProblem { READ, CORRUPT, SAVE, ERASE }
internal data class StorageState(
    val area: SavedArea? = null,
    val problem: StorageProblem? = null,
    val failedSave: Selection? = null,
    val writing: Boolean = false,
) {
    val canSave get() = problem != StorageProblem.READ && problem != StorageProblem.ERASE
}

/** Holds just the opted-in record. The controller owns selection and request acceptance. */
class LocalWeather internal constructor(private val file: LocalFile) {
    private val changes = Mutex()
    private val current = MutableStateFlow(StorageState())
    internal val state = current.asStateFlow()
    private var initialized = false

    internal suspend fun restore(): SavedArea? = changes.withLock {
        if (initialized) return@withLock current.value.area
        val raw = try {
            file.read()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            current.value = StorageState(problem = StorageProblem.READ)
            return@withLock null
        }
        initialized = true
        current.value = if (raw == null) StorageState() else readRecord(raw)
        current.value.area
    }

    internal suspend fun remember(area: SavedArea) {
        // A tap while Retry is suspended cannot become consent to replace the recovered record.
        val before = current.value
        if (!before.canSave || before.writing) return
        changes.withLock {
            if (current.value != before) return@withLock
            require(canadianCatalogue.select(area.selection.site) != null)
            persist(area)
        }
    }

    internal suspend fun cache(report: Download) {
        // A download accepted during read recovery stays live. The recovered slot is still unknown.
        if (!current.value.canSave) return
        changes.withLock {
            val saved = current.value.area ?: return@withLock
            if (saved.selection == report.forecast.selection) persist(saved.copy(latest = report))
        }
    }

    // Wait for any earlier replacement. A cancelled screen cannot abandon an explicit erase.
    internal suspend fun erase() = withContext(NonCancellable) {
        changes.withLock {
            initialized = true
            try {
                file.erase()
                current.value = StorageState()
            } catch (_: Exception) {
                current.value = StorageState(problem = StorageProblem.ERASE)
            }
        }
    }

    // Finish an atomic replacement and update its in-memory mirror together, even on rotation.
    private suspend fun persist(area: SavedArea) = withContext(NonCancellable) {
        val before = current.value
        current.value = before.copy(writing = true)
        try {
            file.replace(Json.encodeToString(StoredWeather(1, area)))
            initialized = true
            current.value = StorageState(area)
        } catch (e: CancellationException) {
            current.value = before
            throw e
        } catch (_: Exception) {
            current.value = before.copy(problem = StorageProblem.SAVE, failedSave = area.selection)
        }
    }
}

private val clockChanged = Bilingual(
    "Age unknown. The device clock is earlier than the download.",
    "Âge inconnu. L’horloge de l’appareil indique une heure antérieure au téléchargement.",
)

/** Receipt age is independent of the source issue time and the most recent attempt. */
internal fun Download.ageText(now: Instant, language: Language): String {
    if (now < downloadedAt) return clockChanged[language]
    return elapsedMinutes((now - downloadedAt).inWholeMinutes)
}

private val unknownAge = Bilingual("Unknown", "Inconnu")
private val futureTime = Bilingual("Unknown (future time)", "Inconnu (heure future)")

/** A new receipt can contain an old observation. Only the observation clock dates the reading. */
internal fun Conditions?.observationAge(now: Instant, language: Language): String {
    val observed = this?.observedAt ?: return unknownAge[language]
    if (observed > now) return futureTime[language]
    val age = now - observed
    if (age.inWholeDays == 0L) return elapsedMinutes(age.inWholeMinutes)
    val day = if (language == Language.FR) "j" else "d"
    return "${age.inWholeDays} $day ${age.inWholeHours % 24} h"
}

private fun elapsedMinutes(minutes: Long): String {
    return when {
        minutes == 0L -> "< 1 min"
        minutes < 60 -> "$minutes min"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

private fun readRecord(raw: String): StorageState {
    // Only recover an independently valid choice in a known format. Never infer an area from a report.
    var choice: Selection? = null
    return try {
        val root = Json.parseToJsonElement(raw).jsonObject
        require(root.getValue("version").jsonPrimitive.int == 1)
        val area = root.getValue("area").jsonObject
        val selected = Json.decodeFromJsonElement<Selection>(area.getValue("selection"))
        require(canadianCatalogue.select(selected.site) != null)
        // Read identity independently, even when other forecast fields cannot be decoded.
        val nested = (area["latest"] as? JsonObject)?.get("forecast") as? JsonObject
        val nestedSite = (nested?.get("selection") as? JsonObject)?.get("site") as? JsonObject
        val inner = nestedSite?.let { runCatching { Json.decodeFromJsonElement<SiteId>(it) }.getOrNull() }
        require(inner == null || inner == selected.site || canadianCatalogue.select(inner) == null)
        choice = selected
        val record = Json.decodeFromJsonElement<StoredWeather>(root)
        record.area.latest?.let { require(it.forecast.acceptableAt(selected, it.downloadedAt)) }
        StorageState(record.area)
    } catch (_: Exception) {
        StorageState(choice?.let { SavedArea(it) }, StorageProblem.CORRUPT)
    }
}

internal fun Forecast.usableFor(choice: Selection) =
    selection == choice && periods.isNotEmpty() && periods.all { it.label.isNotBlank() && it.text.isNotBlank() } &&
        conditions?.temperatureCelsius?.isFinite() != false &&
        credit.originator.isNotBlank() && credit.licenceUrl.isNotBlank()

internal fun WeatherError.message() = when (this) {
    WeatherError.OFFLINE -> Bilingual("No connection. Reconnect and try again.",
        "Aucune connexion. Reconnectez-vous et réessayez.")
    WeatherError.TIMEOUT -> Bilingual("The request timed out.", "Le délai de la demande est dépassé.")
    WeatherError.PROVIDER -> Bilingual("The weather service is unavailable.",
        "Le service météo est indisponible.")
    WeatherError.INVALID_RESPONSE -> Bilingual("The reply was incomplete or invalid.",
        "La réponse était incomplète ou invalide.")
    WeatherError.CORRUPT_STORAGE -> Bilingual("Saved data is damaged. Request a forecast or choose an area again.",
        "Données enregistrées endommagées. Demandez une prévision ou choisissez de nouveau une région.")
}

internal fun StorageProblem.message() = when (this) {
    StorageProblem.READ -> Bilingual("Saved data could not be read. Retry or clear it before saving.",
        "Lecture impossible. Réessayez ou effacez les données avant d’enregistrer.")
    StorageProblem.CORRUPT -> WeatherError.CORRUPT_STORAGE.message()
    StorageProblem.SAVE -> Bilingual("Could not save on this device. The previous record is unchanged.",
        "Enregistrement impossible. Les données précédentes sont inchangées.")
    StorageProblem.ERASE -> Bilingual(
        "The saved area or forecast may still be on this device. Retry clearing before saving again.",
        "La région ou les prévisions enregistrées peuvent rester sur cet appareil. Réessayez l’effacement avant d’enregistrer.",
    )
}

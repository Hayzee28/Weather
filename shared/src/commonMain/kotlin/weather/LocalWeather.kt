package weather

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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
internal data class StorageState(val area: SavedArea? = null, val problem: StorageProblem? = null)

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
        current.value = if (raw == null) StorageState() else try {
            val record = Json.decodeFromString<StoredWeather>(raw)
            require(record.version == 1 && canadianCatalogue.select(record.area.selection.site) != null)
            StorageState(record.area)
        } catch (_: IllegalArgumentException) {
            StorageState(problem = StorageProblem.CORRUPT)
        }
        current.value.area
    }

    internal suspend fun remember(area: SavedArea) = changes.withLock {
        require(canadianCatalogue.select(area.selection.site) != null)
        persist(area)
    }

    internal suspend fun cache(report: Download) = changes.withLock {
        val saved = current.value.area ?: return@withLock
        if (saved.selection == report.forecast.selection) persist(saved.copy(latest = report))
    }

    // Finish an atomic replacement and update its in-memory mirror together, even on rotation.
    private suspend fun persist(area: SavedArea) = withContext(NonCancellable) {
        try {
            file.replace(Json.encodeToString(StoredWeather(1, area)))
            initialized = true
            current.value = StorageState(area)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            current.value = current.value.copy(problem = StorageProblem.SAVE)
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
    val minutes = (now - downloadedAt).inWholeMinutes
    return when {
        minutes == 0L -> "< 1 min"
        minutes < 60 -> "$minutes min"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

package weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath

/** Android passes noBackupFilesDir. Apple passes an excluded Application Support directory. */
internal class PrivateWeatherFile(private val directory: String?) : LocalFile {
    private val fs = FileSystem.SYSTEM
    private val path get() = checkNotNull(directory).toPath() / "weather-v1.json"
    private val pending get() = checkNotNull(directory).toPath() / "weather-v1.pending"

    override suspend fun read(): String? = withContext(Dispatchers.IO) {
        fs.delete(pending)
        val size = fs.metadataOrNull(path)?.size ?: return@withContext null
        if (size > MAX_BYTES) return@withContext ""
        fs.read(path) { readUtf8() }
    }

    override suspend fun replace(contents: String) = withContext(Dispatchers.IO) {
        require(contents.encodeToByteArray().size <= MAX_BYTES)
        try {
            fs.write(pending) { writeUtf8(contents) }
            fs.atomicMove(pending, path)
        } finally {
            fs.delete(pending)
        }
    }

    override suspend fun erase() = withContext(Dispatchers.IO) {
        try { fs.delete(path) } finally { fs.delete(pending) }
    }

    private companion object { const val MAX_BYTES = 512 * 1024 }
}

/** Retry setup on the next explicit operation. A failed initializer is never cached. */
internal class RetryingWeatherFile(resolve: () -> String?) : LocalFile {
    private val file by lazy {
        val directory = checkNotNull(resolve()).also { check(it.isNotBlank()) }
        PrivateWeatherFile(directory)
    }

    override suspend fun read() = file.read()
    override suspend fun replace(contents: String) = file.replace(contents)
    override suspend fun erase() = file.erase()
}

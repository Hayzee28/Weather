package weather

import kotlinx.cinterop.ExperimentalForeignApi

@OptIn(ExperimentalForeignApi::class)
internal actual fun platformWeatherClient() = appleWeatherClient()

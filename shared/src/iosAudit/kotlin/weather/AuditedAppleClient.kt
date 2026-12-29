package weather

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSClassFromString

/** Only the audited simulator target links the Swift protocol. Fail closed if it is absent. */
@OptIn(ExperimentalForeignApi::class)
internal actual fun platformWeatherClient() = appleWeatherClient {
    check(URLCache == null && URLCredentialStorage == null && HTTPCookieStorage == null)
    setProtocolClasses(listOf(checkNotNull(NSClassFromString("WeatherAuditProtocol"))))
}

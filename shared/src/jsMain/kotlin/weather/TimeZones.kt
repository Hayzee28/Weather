package weather

// Load IANA rules in the same JS runtime as kotlinx-datetime, including under dead code elimination.
@JsModule("@js-joda/timezone")
@JsNonModule
external object TimeZoneDatabase

@OptIn(ExperimentalJsExport::class)
@JsExport
val installedTimeZones = TimeZoneDatabase

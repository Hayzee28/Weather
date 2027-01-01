# Weather foundation

[Phase 1](https://github.com/Hayzee28/Weather/issues/1) · [Batch B](https://github.com/Hayzee28/Weather/issues/3)

The Android and iOS simulator launchers display one bilingual Compose screen. On a fresh install the picker starts empty. Launch can restore a saved record and never requests weather or device location. The Android APK requests internet permission for the [selected-area reader](reader.md). JavaScript and desktop are test targets.

## Run the checks

Use JDK 17, Android SDK platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` or use `local.properties`. The wrapper pins Gradle 8.13 and its distribution checksum. The root build pins Kotlin 2.2.21, Compose Multiplatform 1.9.3 and Android Gradle Plugin 8.11.1. The build downloads dependencies on first use.

| Target | Command |
| --- | --- |
| Android local shared tests | `./gradlew :shared:testDebugUnitTest` |
| Android debug APK | `./gradlew :androidApp:assembleDebug` |
| Android launch on one booted, disposable emulator | `androidApp/launch-check.sh` |
| Desktop JVM | `./gradlew :shared:jvmTest` |
| Kotlin/JS with Node.js | `./gradlew :shared:jsNodeTest` |
| Apple simulator shared tests on an Apple silicon Mac | `./gradlew :shared:iosSimulatorArm64Test` |
| Apple silicon Mac with Xcode and an installed iOS 16+ simulator | `apple/simulator.sh --both` for iPhone and iPad, or `apple/simulator.sh <simulator-udid>` for one device |

The APK is at `androidApp/build/outputs/apk/debug/androidApp-debug.apk`. The launch check reads its permissions, installs it and checks the two labels in Android's UI hierarchy. The Apple script builds the simulator framework and uses a small Swift host to launch the same screen. It uses local ad hoc signing. Test XML is under `shared/build/test-results/<task>/`. The [workflow](../.github/workflows/foundation.yml) archives the standard debug APK, SHA-256 and build record. Run `WEATHER_DISPLAY_CHECK=true apple/simulator.sh --both` to replay the sample scenarios on both Apple devices. See [acceptance steps](acceptance.md) for live checks and physical device coverage.

## Opening a saved area offline

The opening screen follows the system theme and uses the device language for English or French while the saved language is unknown. It has no timer. The first completed read exposes the picker, saved area, cached forecast or recovery actions. The window owns that read across view replacement. A read error leaves the existing file protected until an explicit retry or Clear.

- [Startup tests](../shared/src/mobileTest/kotlin/weather/StartupTest.kt) control when the read returns. They cover an empty slot, immediate and delayed French forecasts, damaged data, a failed read and successful retry, recreation and closing a window.
- On the disposable Android emulator, the display build holds the private read through portrait, landscape and portrait again. It checks the opening label before release, the empty picker afterwards, one read and zero weather requests.
- The Android and Apple display builds exercise the same opening composable with a delayed error. They replace its view mid-read, check focus on the recovered screen and retry into a French area. The checks use a local fixture and count requests and writes. A simulated view replacement on Apple does not measure physical rotation or VoiceOver speech.

## Where the other batches connect

- **A · Catalogue** returns `Place` records through `SearchPlaces`. Keep the source and site code stable. Confirm the zone for each site. Keep unsupported index rows separate until verified. Display names and province abbreviations are labels.
- **C · Reader** maps a `Selection` to a verified provider route. Return the original wording in that language from `FetchForecast` and obtain `WarningStatus` independently through `FetchWarnings`. A failed warning check defaults to unavailable. Keep raw response fields out of the screen.
- **D · Screen** owns `WeatherScreen` and drives `WeatherState`. Match both site and language, and discard superseded replies before creating a `Download`. Use the site's `localTime` for display. The device supplies `Now`. Store the observation, issue, successful download and last attempt as separate instants.
- **E · Local data** connects [private device storage](local-data.md) to the shared controller. Only an explicit save creates a `SavedArea`. The saved payload excludes warning status and request details. A failed attempt can change the error and attempt time while retaining the earlier download. Treat a missing reading as unknown. A zero is a reading.

See [weather records](../shared/src/commonMain/kotlin/weather/Weather.kt), [state and operations](../shared/src/commonMain/kotlin/weather/WeatherState.kt) and [test samples](../shared/src/commonTest/kotlin/weather/Samples.kt). `TestDevice` provides a controllable clock, selection-keyed reader and in-memory storage for tests. The app does not ship sample weather.

## Two Windsor records

Data source — [Environment and Climate Change Canada](https://eccc-msc.github.io/open-data/en/licence/). The [site index](https://dd.weather.gc.ca/today/citypage_weather/docs/site_list_en.csv) and [GeoMet collection](https://api.weather.gc.ca/collections/citypageweather-realtime) were compared on 27 December 2026. The samples retain the observation, a single forecast period, and the original forecast issue time. The sample download time uses the collection response timestamp rounded down to the second.

| Place | Site code | GeoMet record | IANA zone | 15:00 UTC observation | Forecast issued UTC |
| --- | --- | --- | --- | --- | --- |
| Windsor, ON | s0000646 | [on-94](https://api.weather.gc.ca/collections/citypageweather-realtime/items/on-94?f=json) | America/Toronto | 10:00 · 2.8 °C | 10:00 |
| Windsor, NS | s0000438 | [ns-15](https://api.weather.gc.ca/collections/citypageweather-realtime/items/ns-15?f=json) | America/Halifax | 11:00 · 6.1 °C | 15:00 |

The site coordinates were checked with timezonefinder 8.2.0. The [ECCC dated files](https://eccc-msc.github.io/open-data/en/msc-data/citypage-weather/readme_citypageweather-datamart/) independently confirmed the site codes, readings and winter offsets. The Ontario file was `20261227T150101.378Z_MSC_CitypageWeather_s0000646_en.xml` (UTC−5). The Nova Scotia file was `20261227T152043.373Z_MSC_CitypageWeather_s0000438_fr.xml` (UTC−4). Live responses change. The shared tests use the saved values and never call ECCC.

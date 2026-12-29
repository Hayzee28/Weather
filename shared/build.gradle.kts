import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
    kotlin("multiplatform")
    id("com.android.library")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
}

// Compose belongs to mobile. JVM and JS compile the weather code without a UI runtime.
composeCompiler {
    targetKotlinPlatforms.set(setOf(KotlinPlatformType.androidJvm, KotlinPlatformType.native))
}

// One set of original replies for all four test targets. No fixture enters commonMain.
val checkDisplay = providers.gradleProperty("weatherDisplayCheck").orNull == "true"
val appleAudit = providers.gradleProperty("weatherAppleAudit").orNull == "true"
if (appleAudit) {
    require(!checkDisplay) { "Run the display checks and Apple audit separately" }
    layout.buildDirectory.set(rootProject.layout.projectDirectory.dir("apple/build/kotlin-audit"))
}
val samples = rootProject.file("data/eccc/samples")
val referenceData = tasks.register("generateEcccTestData") {
    val sources = fileTree(samples) { include("cases.tsv", "*.json") }
    val generated = layout.buildDirectory.dir("generated/ecccTest")
    inputs.files(sources)
    outputs.dir(generated)
    doLast {
        val target = generated.get().file("EcccTestData.kt").asFile
        target.parentFile.mkdirs()
        target.bufferedWriter().use { writer ->
            writer.appendLine("package weather")
            writer.appendLine("internal val ecccSamples = mapOf(")
            sources.files.sortedBy { it.name }.forEach { file ->
                require(file.name.matches(Regex("[a-z0-9.-]+")))
                // Bound individual literals for the JVM and escape Kotlin interpolation.
                val parts = file.readText().chunked(12000).joinToString { part ->
                    "\"" + part.replace("\\", "\\\\").replace("\"", "\\\"")
                        .replace("$", "\\$").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""
                }
                writer.appendLine("    \"${file.name}\" to listOf($parts).joinToString(\"\"),")
            }
            writer.appendLine(")")
        }
    }
}

kotlin {
    compilerOptions { optIn.add("kotlin.time.ExperimentalTime") }
    androidTarget()
    jvm()
    js(IR) {
        nodejs {
            // The first catalogue lookup also loads the IANA rules on a cold Node worker.
            testTask { useMocha { timeout = "15s" } }
        }
    }
    listOf(iosSimulatorArm64(), iosArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "WeatherShared"
            isStatic = false
        }
    }
    jvmToolchain(17)
    applyDefaultHierarchyTemplate()
    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
        }
        commonTest.get().kotlin.srcDir(referenceData)
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
        }
        jsMain.dependencies { implementation(npm("@js-joda/timezone", "2.23.0")) }
        val ktor = "3.3.2"
        val mobileMain by creating {
            dependsOn(commonMain.get())
            dependencies {
                implementation("io.ktor:ktor-client-core:$ktor")
                implementation(compose.runtime)
                implementation("com.squareup.okio:okio:3.16.0")
                implementation(compose.foundation)
                implementation(compose.material3)
            }
        }
        // Only the separate, offline layout exercise uses the sample launcher.
        if (checkDisplay) {
            mobileMain.kotlin.exclude("**/WeatherApp.kt")
            mobileMain.kotlin.srcDir("src/displayCheck/kotlin")
            mobileMain.kotlin.srcDir(referenceData)
            androidMain.get().kotlin.srcDir("src/displayCheck/android")
            iosMain.get().kotlin.srcDir("src/displayCheck/ios")
        }
        if (appleAudit) {
            iosMain.get().kotlin.exclude("**/AppleWeather.kt")
            iosMain.get().kotlin.srcDir("src/iosAudit/kotlin")
            getByName("iosSimulatorArm64Main").kotlin.srcDir("src/iosFixture/kotlin")
        }
        if (providers.gradleProperty("weatherTrafficCheck").orNull == "true") {
            androidMain.get().kotlin.exclude("**/AndroidWeather.kt")
            androidMain.get().kotlin.srcDir("src/trafficCheck/android")
            androidMain.get().kotlin.srcDir("src/trafficCheck/policy")
        }
        // Test the policy on all targets. Only the audit APK uses it in the app.
        commonTest.get().kotlin.srcDir("src/trafficCheck/policy")
        androidMain.dependencies { implementation("io.ktor:ktor-client-okhttp:$ktor") }
        iosMain.dependencies { implementation("io.ktor:ktor-client-darwin:$ktor") }
        androidMain.get().dependsOn(mobileMain)
        iosMain.get().dependsOn(mobileMain)
        val mobileTest by creating { dependsOn(commonTest.get()) }
        getByName("androidUnitTest").dependsOn(mobileTest)
        getByName("iosTest").dependsOn(mobileTest)
    }
}
android {
    namespace = "weather.shared"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

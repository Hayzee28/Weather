import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
    kotlin("multiplatform")
    id("com.android.library")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
}

// Compose belongs to mobile. JVM and JS compile the weather code without a UI runtime.
composeCompiler {
    targetKotlinPlatforms.set(setOf(KotlinPlatformType.androidJvm, KotlinPlatformType.native))
}

kotlin {
    compilerOptions { optIn.add("kotlin.time.ExperimentalTime") }
    androidTarget()
    jvm()
    js(IR) { nodejs() }
    iosSimulatorArm64().binaries.framework {
        baseName = "WeatherShared"
        isStatic = false
    }
    jvmToolchain(17)
    applyDefaultHierarchyTemplate()
    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        jsMain.dependencies { implementation(npm("@js-joda/timezone", "2.23.0")) }
        val mobileMain by creating {
            dependsOn(commonMain.get())
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
            }
        }
        androidMain.get().dependsOn(mobileMain)
        iosMain.get().dependsOn(mobileMain)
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

// The simulator launcher and the shared tests can use the same booted device.
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    providers.gradleProperty("simulatorId").orNull?.let { device.set(it) }
}

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The adapters, multiplatform: the parsers, the Quran text/timings/meanings readers, the Room
// history and the DataStore settings run wherever Qira'at does (commonMain); ExoPlayer, Media3
// downloads and the watch link stay Android's (androidMain); AVPlayer, URLSession and the iOS
// paths live in iosMain. The schema and file names stay the same, so migrations hold everywhere.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.kover)
}

kotlin {
    android {
        namespace = "dev.sadakat.qiraat.core.data"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = 26

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }

        // The module's own resources (the download notification's icon and strings).
        androidResources {
            enable = true
        }

        // The adapters' tests are Robolectric tests that read the bundled assets.
        withHostTest {
            isIncludeAndroidResources = true
        }
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":core:domain"))

            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)

            // The listening history (Room KMP: the bundled SQLite driver on iOS)
            implementation(libs.room.runtime)

            // The settings (Preferences DataStore's common core)
            implementation(libs.datastore.preferences.core)

            // Files: the downloaded translations, everywhere; DataStore and the downloads on iOS.
            implementation(libs.okio)
        }

        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.kotlinx.coroutines.android)

            // Quran audio: playback data sources, downloads (DownloadManager/DownloadService), cache
            api(libs.media3.exoplayer)
            implementation(libs.datastore.preferences)
        }

        iosMain.dependencies {
            // The bundled SQLite driver for the listening history's database.
            implementation(libs.sqlite.bundled)
        }

        // The iPhone's player with the real AVPlayer, in the simulator (scripts/local-ci/ios-player-tests.sh).
        iosTest {
            // :core:testing is a JVM module: its fakes are plain Kotlin and compile here, its JUnit helpers don't.
            kotlin.srcDir("../testing/src/main/kotlin")
            kotlin.exclude("**/AwaitWhere.kt", "**/MainDispatcherRule.kt")
            dependencies { implementation(kotlin("test")) }
        }

        // Created by `withHostTest` above, so it has no generated accessor here.
        val androidHostTest by getting
        androidHostTest.dependencies {
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core.ktx)
            implementation(libs.androidx.test.ext.junit)
            implementation(libs.media3.test.utils)
            implementation(libs.media3.test.utils.robolectric)
            implementation(project(":core:testing"))
        }
    }
}

// The listening history's schema, exported for migrations (see QuranDatabase).
room {
    schemaDirectory("$projectDir/schemas")
}

// Room's generated implementations, one per target that links the database.
dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
}

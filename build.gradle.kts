// Top-level build file where you can add configuration options common to all sub-projects/modules.
import com.diffplug.gradle.spotless.SpotlessExtension
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import kotlinx.kover.gradle.plugin.dsl.KoverReportFiltersConfig
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import java.util.Properties

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.baselineprofile) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.spotless) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover)
    alias(libs.plugins.roborazzi) apply false
}

/**
 * The Play upload key both apps sign their release builds with: keystore.properties at the root
 * (gitignored, see keystore.properties.example), else the QIRAAT_UPLOAD_* environment variables (CI;
 * the QIT_UPLOAD_* names from before the rename still work).
 * With neither, release builds come out unsigned.
 */
val uploadSigning: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use(::load) }
    val keys = mapOf(
        "storeFile" to "STORE_FILE",
        "storePassword" to "STORE_PASSWORD",
        "keyAlias" to "KEY_ALIAS",
        "keyPassword" to "KEY_PASSWORD",
    ).mapValues { (name, env) ->
        props.getProperty(name) ?: System.getenv("QIRAAT_UPLOAD_$env") ?: System.getenv("QIT_UPLOAD_$env")
    }
    keys.takeIf { it.values.none { value -> value.isNullOrBlank() } }?.mapValues { it.value!! }
}
extra["uploadSigning"] = uploadSigning

/**
 * The Android runtime of the Robolectric tests. Left alone, Robolectric downloads it while they run, and a
 * network blip fails every one of them; Gradle resolves and caches it instead, before they start.
 */
val robolectricAndroid: Configuration by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
dependencies {
    robolectricAndroid(libs.robolectric.android)
}

/** Tells Robolectric to look for its runtime where Gradle put it, and nowhere else. */
class RobolectricOffline(@get:Classpath val runtime: FileCollection) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> = listOf(
        "-Drobolectric.offline=true",
        "-Drobolectric.dependency.dir=${runtime.singleFile.parent}",
    )
}

/** The modules whose tests run on Robolectric. */
val robolectricModules = setOf(":app", ":wear", ":core:data", ":core:designsystem")

subprojects {
    apply(plugin = "com.diffplug.spotless")
    apply(plugin = "io.gitlab.arturbosch.detekt")

    configure<SpotlessExtension> {
        kotlin {
            target("src/**/*.kt")
            targetExclude("**/build/**")
            ktlint(libs.versions.ktlint.get())
                .customRuleSets(listOf("io.nlopez.compose.rules:ktlint:${libs.versions.composeKtlintRules.get()}"))
                // What a whole tree shares: the theme, and the language the ayahs' meaning is read in.
                .editorConfigOverride(
                    mapOf(
                        "compose_allowed_composition_locals" to
                            "LocalCelestialTokens,LocalCelestialClock,LocalOnGlass,LocalTranslation",
                    ),
                )
        }
        kotlinGradle {
            target("*.gradle.kts")
            ktlint(libs.versions.ktlint.get())
        }
    }

    configure<DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        parallel = true
        // The Android/JVM modules' source sets, then the multiplatform ones.
        source.setFrom(
            "src/main/java",
            "src/main/kotlin",
            "src/test/java",
            "src/test/kotlin",
            "src/commonMain/kotlin",
            "src/commonTest/kotlin",
            "src/androidMain/kotlin",
            "src/androidHostTest/kotlin",
            "src/jvmMain/kotlin",
            "src/jvmTest/kotlin",
            "src/iosMain/kotlin",
        )
    }

    // detekt 1.23.8 is compiled against Kotlin 2.0.21 and refuses to run on the build's newer
    // Kotlin ("detekt was compiled with Kotlin 2.0.21 but is currently running with ...",
    // https://detekt.dev/docs/introduction/compatibility). It only parses sources (no type
    // resolution), so its own compiler version is safe to pin.
    configurations.matching { it.name == "detekt" }.all {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin") useVersion("2.0.21")
        }
    }

    // Spotless rewrites its scratch copies under build/spotless-clean while it runs; lint's scan of
    // the module must not race it (a vanishing file fails the lint run).
    tasks.matching { it.name.startsWith("lintAnalyze") }.configureEach {
        mustRunAfter(tasks.matching { it.name.startsWith("spotless") })
    }

    // Robolectric's SDK 36 runtime (ApplicationSharedMemory) reaches into FileDescriptor internals
    // through jdk.internal.access, which java.base doesn't export to the classpath by default.
    tasks.withType<Test>().configureEach {
        jvmArgs("--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
        // A failure says in the log what was wrong: on GitHub the log is all there is at first.
        testLogging.exceptionFormat = TestExceptionFormat.FULL
        if (project.path in robolectricModules) {
            jvmArgumentProviders.add(RobolectricOffline(robolectricAndroid))
        }
    }

    // One coverage setup for every module that measures coverage: the same exclusions everywhere
    // (so a module's own report and the aggregate agree), debug variant only, and the module's floors.
    plugins.withId("org.jetbrains.kotlinx.kover") {
        configure<KoverProjectExtension> {
            currentProject {
                instrumentation {
                    // Release unit tests stay uninstrumented, so no report ever needs them.
                    disabledForTestTasks.add("testReleaseUnitTest")
                }
            }
            reports {
                filters { excludeGeneratedAndGlue() }
                verify {
                    coverageFloors[path]?.let { floor ->
                        rule("$path line coverage") { minBound(floor.lines, CoverageUnit.LINE) }
                        rule("$path branch coverage") { minBound(floor.branches, CoverageUnit.BRANCH) }
                    }
                }
            }
        }
    }
}

/**
 * Minimum coverage (%) a module must keep; checked by `qualityGate`. Floors sit a little under the
 * measured values so a change can't quietly drop coverage; raise them as tests grow. The UI modules'
 * branch numbers include the Compose compiler's generated recomposition branches, hence lower floors.
 */
data class CoverageFloor(val lines: Int, val branches: Int)

val coverageFloors = mapOf(
    ":core:domain" to CoverageFloor(lines = 96, branches = 92),
    ":shared" to CoverageFloor(lines = 90, branches = 45),
    ":core:data" to CoverageFloor(lines = 91, branches = 76),
    ":core:designsystem" to CoverageFloor(lines = 94, branches = 45),
    // The phone app is a shell now; what its tests can't reach is the Wear Data Layer's success
    // path (a reachable watch, a real data item), which needs a paired watch.
    ":app" to CoverageFloor(lines = 75, branches = 35),
    ":wear" to CoverageFloor(lines = 80, branches = 50),
)

/** Generated code, DI wiring and Android entry points: nothing of ours to unit-test. */
fun KoverReportFiltersConfig.excludeGeneratedAndGlue() {
    excludes {
        androidGeneratedClasses()
        classes(
            "*_Factory*",
            "*_MembersInjector",
            "*.Hilt_*",
            "Hilt_*",
            "*.Dagger*",
            "*_HiltModules*",
            "*_ComponentTreeDeps*",
            "*_GeneratedInjector",
            "*_HiltComponents*",
            "*.di.*",
            "*.BuildConfig",
            "*.R",
            "*.R$*",
            "*ComposableSingletons*",
            // Room's generated database and DAO implementations
            "*_Impl",
            "*_Impl$*",
        )
        // Compose Multiplatform's generated resource accessors (Res).
        packages("hilt_aggregated_deps", "dagger", "dev.sadakat.qiraat.shared.resources")
        annotatedBy("androidx.compose.ui.tooling.preview.Preview")
        // Android entry points (activities, services, the application) are thin system glue,
        // exercised on devices rather than by unit tests. Matched by their Hilt annotation: Hilt
        // rewrites their superclass at build time, so an inheritance filter misses them.
        annotatedBy("dagger.hilt.android.AndroidEntryPoint", "dagger.hilt.android.HiltAndroidApp")
        inheritedFrom(
            "android.app.Activity",
            "android.app.Service",
            "android.app.Application",
        )
    }
}

// Aggregated coverage across the code-carrying modules. The Android modules disable Kover
// instrumentation for their release unit tests (see their build files), so the aggregate
// below never triggers `testReleaseUnitTest`.
dependencies {
    kover(project(":core:domain"))
    kover(project(":shared"))
    kover(project(":core:data"))
    kover(project(":core:designsystem"))
    kover(project(":app"))
    kover(project(":wear"))
}

kover {
    reports {
        // The aggregated report doesn't inherit the modules' filters.
        filters { excludeGeneratedAndGlue() }
        total {
            verify {
                rule("aggregate line coverage") { minBound(87, CoverageUnit.LINE) }
                rule("aggregate branch coverage") { minBound(64, CoverageUnit.BRANCH) }
            }
        }
    }
}

/** The app's look matches design/tokens.json, and the script that carries it over works (design/README.md). */
val checkDesignTokens = tasks.register<Exec>("checkDesignTokens") {
    group = "verification"
    description = "Fails if the generated design token values are out of date with design/tokens.json."
    // The tests include the check that every generated file matches.
    commandLine("python3", "-m", "unittest", "scripts/test_build_tokens.py")
}

/**
 * One command that proves the codebase is formatted, statically clean, lint-clean, tested,
 * covered and architecturally sound. See docs/QUALITY.md for what each gate checks.
 */
tasks.register("qualityGate") {
    group = "verification"
    description = "Runs spotless, detekt, Android lint, all unit tests, architecture tests and coverage verification."
    dependsOn(
        checkDesignTokens,
        // Formatting + static analysis everywhere.
        subprojects.map { "${it.path}:spotlessCheck" },
        subprojects.map { "${it.path}:detekt" },
        // Android lint on the Android-library modules (the KMP ones have no lint tasks; their
        // sources are still checked by spotless and detekt).
        ":app:lintDebug",
        ":wear:lintDebug",
        ":core:designsystem:lintDebug",
        // Unit tests, including screenshot verification (debug variant only for the Android modules).
        ":core:domain:jvmTest",
        ":shared:jvmTest",
        ":core:data:testAndroidHostTest",
        ":core:designsystem:testDebugUnitTest",
        ":app:testDebugUnitTest",
        ":wear:testDebugUnitTest",
        ":architecture-test:test",
        // The iOS sources compile (klibs cross-compile on any host; linking the framework needs macOS).
        ":core:domain:compileKotlinIosSimulatorArm64",
        ":core:data:compileKotlinIosSimulatorArm64",
        ":shared:compileKotlinIosSimulatorArm64",
        // Coverage: every module's own floors, then the aggregate.
        ":core:domain:koverVerify",
        ":shared:koverVerify",
        ":core:data:koverVerify",
        ":core:designsystem:koverVerifyDebug",
        ":app:koverVerifyDebug",
        ":wear:koverVerifyDebug",
        ":koverVerify",
    )
}

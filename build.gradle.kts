plugins {
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidKmpLibrary) apply false
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kover)
}

// Kotlin/Native links run inside the Gradle daemon and share its heap: only one at a time.
abstract class KotlinNativeLinkLimit : BuildService<BuildServiceParameters.None>

val kotlinNativeLinkLimit =
    gradle.sharedServices.registerIfAbsent("kotlinNativeLinkLimit", KotlinNativeLinkLimit::class) {
        maxParallelUsages.set(1)
    }

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")

    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink>().configureEach {
        usesService(kotlinNativeLinkLimit)
    }
}

// Coverage aggregates the shared logic: domain and use cases, data layer and view models.
dependencies {
    kover(projects.core)
    kover(projects.data)
    kover(projects.ui)
}

kover {
    reports {
        filters {
            excludes {
                // Compose screens and platform glue are checked on device, not by unit tests.
                annotatedBy("androidx.compose.runtime.Composable")
                packages("com.jesuslcorominas.aim.ui.theme", "com.jesuslcorominas.aim.ui.resources")
                classes("*ComposableSingletons*", "*MainViewControllerKt", "*IosNotifier*", "*AndroidNotifier*")
            }
        }
    }
}

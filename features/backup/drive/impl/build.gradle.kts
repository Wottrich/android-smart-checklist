plugins {
    id("wottrich.github.io.smartchecklist.feature.impl")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "wottrich.github.io.smartchecklist.backup.drive"
}

dependencies {
    api(project(path = ":features:backup:drive:public"))
    // Implements the Android-typed consent contract (same pattern as features
    // implementing SmartChecklistNavigation from :infrastructure:components:android).
    implementation(project(path = ":features:backup:drive:contracts"))
    implementation(project(path = ":features:backup:public"))
    implementation(libs.kotlin.stdlib.jdk8)
    implementation(libs.bundles.koin.default)
    implementation(project(path = ":domain:coroutines"))

    // Google Drive provider (issue #94) — the only networked code of the app.
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coroutines.play.services)
    implementation(libs.play.services.auth) {
        exclude(group = "com.google.guava", module = "listenablefuture")
    }
    implementation(libs.bundles.ktor.default)

    testImplementation(project(path = ":test-tools"))
    testImplementation(libs.bundles.test.default)
    testImplementation(libs.ktor.client.mock)
}

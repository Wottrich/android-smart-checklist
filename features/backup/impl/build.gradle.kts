plugins {
    id("wottrich.github.io.smartchecklist.feature.impl")
    id("wottrich.github.io.smartchecklist.compose")
}

android {
    namespace = "wottrich.github.io.smartchecklist.backup"
}

dependencies {
    api(project(path = ":features:backup:public"))
    // Google Drive consent seam (issue #94) — the provider's Android-typed
    // contract module; the feature never depends on the provider's impl.
    implementation(project(path = ":features:backup:drive:contracts"))
    implementation(libs.kotlin.stdlib.jdk8)
    implementation(libs.bundles.koin.default)
    implementation(libs.bundles.compose.default)
    implementation(libs.bundles.compose.navigation.default)
    implementation(libs.android.activity.compose)
    implementation(libs.android.core.ktx)
    implementation(project(path = ":domain:coroutines"))
    implementation(project(path = ":datasource:public"))
    implementation(project(path = ":infrastructure:components:android"))
    implementation(project(path = ":infrastructure:components:kotlin"))
    implementation(project(path = ":baseui"))

    // Backup file JSON encoding (the versioned schema lives in :features:backup:public).
    implementation(libs.kotlinx.serialization.json)
    // WorkManager — auto-backup scheduling (Drive backup issue #94, Phase 2).
    implementation(libs.android.work.runtime.ktx)

    testImplementation(project(path = ":test-tools"))
    testImplementation(libs.bundles.test.default)
}

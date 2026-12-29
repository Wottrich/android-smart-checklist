plugins {
    // Android contracts module — same convention as
    // :infrastructure:components:android (which hosts the Android-typed
    // SmartChecklistNavigation contract): contracts that must carry SDK types
    // cannot live in a pure Kotlin `public` module.
    id("wottrich.github.io.smartchecklist.android.lib")
}

android {
    namespace = "wottrich.github.io.smartchecklist.backup.drive.contracts"
}

dependencies {
    implementation(project(path = ":domain:coroutines"))
}

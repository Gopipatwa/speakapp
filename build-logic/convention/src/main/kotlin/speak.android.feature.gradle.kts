plugins {
    id("speak.android.library")
    id("speak.android.compose")
    id("speak.hilt")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    "implementation"(project(":core:model"))
    "implementation"(project(":core:design"))
    "implementation"(catalog.lib("androidx-lifecycle-runtime-compose"))
    "implementation"(catalog.lib("androidx-lifecycle-viewmodel-compose"))
    "implementation"(catalog.lib("androidx-hilt-lifecycle-viewmodel-compose"))
    "implementation"(catalog.lib("androidx-navigation-compose"))
    "implementation"(catalog.lib("kotlinx-serialization-json"))
}

plugins {
    id("speak.android.library")
    id("speak.hilt")
    id("speak.kotlin.serialization")
}

android {
    namespace = "com.speakpractice.data.settings"
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
}

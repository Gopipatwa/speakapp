plugins {
    id("speak.android.library")
    id("speak.hilt")
    id("speak.kotlin.serialization")
}

android {
    namespace = "com.speakpractice.data.models"
}

dependencies {
    api(project(":core:model"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.commons.compress)
}

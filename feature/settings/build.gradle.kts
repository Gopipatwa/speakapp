plugins {
    id("speak.android.feature")
}

android {
    namespace = "com.speakpractice.feature.settings"
}

dependencies {
    implementation(project(":core:permissions"))
    implementation(project(":core:tts"))
    implementation(project(":data:settings"))
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.core.ktx)
}

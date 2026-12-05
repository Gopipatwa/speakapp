plugins {
    id("speak.android.library")
    id("speak.android.compose")
}

android {
    namespace = "com.speakpractice.core.permissions"
}

dependencies {
    implementation(project(":core:design"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.ktx)
}

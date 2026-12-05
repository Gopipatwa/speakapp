plugins {
    id("speak.android.library")
    id("speak.android.compose")
}

android {
    namespace = "com.speakpractice.core.design"
}

dependencies {
    api(libs.androidx.graphics.shapes)
    api(libs.compose.material3.window.size)
}
